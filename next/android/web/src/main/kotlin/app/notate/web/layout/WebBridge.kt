package app.notate.web.layout

import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlin.math.roundToInt

/**
 * Glue between a document's WebView and `assets/notate-web/bridge.js`: fixes the layout width and reports how far the page's
 * real scroller has moved and how big the content is. What the page can call takes numbers and short strings only, because
 * the page controls the caller. `addJavascriptInterface` exposes the object to every frame of the page (an iframe from
 * another origin too, when the document may use the network), so nothing here reads or writes data: the calls only move
 * the ink layer. Calls are coalesced: however fast a page calls, at most one of each kind waits on the main thread.
 */
class WebBridge(private val webView: WebView, private val listener: Listener) {
    interface Listener {
        /** Main thread. Scroll of an inner scroller and content size, CSS px. */
        fun onScrolled()
        fun onLayoutReported(widthCss: Float, fixed: Boolean)
        fun onHashChanged(hash: String)

        /** Main thread. The page changed its DOM (it is still building itself); at most a few times a second. */
        fun onPageActivity() {}
    }

    @Volatile var innerX = 0f
        private set
    @Volatile var innerY = 0f
        private set
    @Volatile var contentWidthCss = 0f
        private set
    @Volatile var contentHeightCss = 0f
        private set

    @Volatile var features = 0
        private set
    private val scrollPending = java.util.concurrent.atomic.AtomicBoolean(false)
    private val layoutPending = java.util.concurrent.atomic.AtomicBoolean(false)
    private val hashPending = java.util.concurrent.atomic.AtomicBoolean(false)
    private val activityPending = java.util.concurrent.atomic.AtomicBoolean(false)
    @Volatile private var layoutReport: Pair<Float, Boolean>? = null
    @Volatile private var hashReport: String? = null

    inner class JsApi {
        @JavascriptInterface
        fun onScroll(x: Float, y: Float, contentWidth: Float, contentHeight: Float) {
            if (!x.isFinite() || !y.isFinite() || !contentWidth.isFinite() || !contentHeight.isFinite()) return
            val w = contentWidth.coerceIn(0f, MAX_CSS)
            val h = contentHeight.coerceIn(0f, MAX_CSS)
            // The page reports after every DOM mutation, resize and scroll event; most reports change nothing. Each report
            // makes the pane resync (and a real move pauses the pen driver), so pass on only actual changes.
            if (x == innerX && y == innerY && w == contentWidthCss && h == contentHeightCss) return
            innerX = x
            innerY = y
            contentWidthCss = w
            contentHeightCss = h
            if (scrollPending.compareAndSet(false, true)) webView.post { scrollPending.set(false); listener.onScrolled() }
        }

        @JavascriptInterface
        fun onLayout(innerWidth: Float, fixed: Boolean) {
            if (!innerWidth.isFinite() || innerWidth <= 0f) return
            layoutReport = innerWidth.coerceAtMost(MAX_CSS) to fixed
            if (layoutPending.compareAndSet(false, true)) webView.post {
                layoutPending.set(false)
                layoutReport?.let { listener.onLayoutReported(it.first, it.second) }
            }
        }

        /** Bit set of features the page used: 1 service worker, 2 WebGL, 4 WebAssembly, 8 ES modules. */
        @JavascriptInterface
        fun onFeatures(bits: Int) {
            features = features or (bits and ALL_FEATURES)
        }

        @JavascriptInterface
        fun onActivity() {
            if (activityPending.compareAndSet(false, true)) webView.post { activityPending.set(false); listener.onPageActivity() }
        }

        @JavascriptInterface
        fun onNavigate(hash: String?) {
            hashReport = (hash ?: "").take(512)
            if (hashPending.compareAndSet(false, true)) webView.post {
                hashPending.set(false)
                listener.onHashChanged(hashReport ?: "")
            }
        }
    }

    init {
        webView.addJavascriptInterface(JsApi(), NAME)
    }

    private var fingerScroll = false
    private var touchInstalled = false
    private var startScript: ScriptHandler? = null

    /**
     * Whether a finger scrolls the page wherever it lands (Write mode) or the page's own touch handlers decide (Interact
     * mode); see `touch.js`. The script runs before the page's scripts in every frame where the WebView supports document
     * start scripts; on an older WebView it is injected with the bridge and only catches listeners added after that.
     */
    fun setFingerScroll(on: Boolean) {
        if (touchInstalled && fingerScroll == on) return
        fingerScroll = on
        touchInstalled = true
        runCatching { startScript?.remove() }
        startScript = null
        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                startScript = WebViewCompat.addDocumentStartJavaScript(webView, touchScript(webView.context) + "\n__notateTouch.set($on);", setOf("*"))
            }
        }
        if (webView.settings.javaScriptEnabled) webView.evaluateJavascript("window.__notateTouch&&__notateTouch.set($on)", null)
    }

    /** Injects the script, then locks the layout to [widthCss] and applies reduce motion. Safe to call twice per page. */
    fun inject(widthCss: Float, reduceMotion: Boolean) {
        if (!webView.settings.javaScriptEnabled) return
        val js = touchScript(webView.context) + "\n__notateTouch.set($fingerScroll);\n" + script(webView.context) +
            "\nwindow.__notate&&(__notate.setLayout(${widthCss.roundToInt()}),__notate.setReduceMotion($reduceMotion));"
        webView.evaluateJavascript(js, null)
    }

    fun setReduceMotion(on: Boolean) {
        if (webView.settings.javaScriptEnabled) webView.evaluateJavascript("window.__notate&&__notate.setReduceMotion($on)", null)
    }

    /** Pauses (or resumes) the page's running animations and animation frames: the per-pane part of freezing a page. */
    fun setFrozen(on: Boolean) {
        if (webView.settings.javaScriptEnabled) webView.evaluateJavascript("window.__notate&&__notate.setFrozen($on)", null)
    }

        /** Page content scroll in device px: the WebView's own plus an inner scroller's. */
    fun scrollXPx(scale: Float): Float = webView.scrollX + innerX * scale

    fun scrollYPx(scale: Float): Float = webView.scrollY + innerY * scale

    /** Scrolls to [yCss]: the inner scroller if there is one, else the window. */
    fun scrollToCss(yCss: Float, scale: Float) {
        webView.scrollTo(webView.scrollX, (yCss * scale).roundToInt())
        if (webView.settings.javaScriptEnabled) webView.evaluateJavascript("window.__notate&&__notate.scrollTo(${yCss.roundToInt()})", null)
    }

    /** A new page is loading: forget the old page's scroller and size. */
    fun reset() {
        innerX = 0f
        innerY = 0f
        contentWidthCss = 0f
        contentHeightCss = 0f
        features = 0
    }

    fun release() {
        webView.removeJavascriptInterface(NAME)
    }

    companion object {
        const val NAME = "NotateBridge"
        const val FEATURE_SERVICE_WORKER = 1
        const val FEATURE_WEBGL = 2
        const val FEATURE_WASM = 4
        const val FEATURE_MODULES = 8
        private const val ALL_FEATURES = 15
        private const val ASSET = "notate-web/bridge.js"
        private const val TOUCH_ASSET = "notate-web/touch.js"
        private const val MAX_CSS = 1_000_000f

        @Volatile private var cached: String? = null

        @Volatile private var cachedTouch: String? = null

        private fun touchScript(context: Context): String =
            cachedTouch ?: context.assets.open(TOUCH_ASSET).bufferedReader().use { it.readText() }.also { cachedTouch = it }

        private fun script(context: Context): String =
            cached ?: context.assets.open(ASSET).bufferedReader().use { it.readText() }.also { cached = it }
    }
}
