package app.notate.core.doc.layout

import app.notate.core.geometry.Rect
import app.notate.core.model.PageId
import app.notate.core.model.PageInfo
import app.notate.core.model.PageLayoutMode

/**
 * Arrangement of pages on the "document plane" (pt). Pure computation; any thread.
 *
 * CONTINUOUS: pages stacked vertically, centered horizontally, [gapPt] apart.
 * SINGLE: pages laid out left to right in one strip (top aligned, [gapPt] apart) so neighbours can be pre-rendered;
 * the viewport shows one of them at a time.
 *
 * Pages with `height == null` (whiteboard / web) take their height from [contentHeight].
 */
class DocumentLayout(
    pages: List<PageInfo>,
    val mode: PageLayoutMode,
    val gapPt: Float = 16f,
    contentHeight: (PageInfo) -> Float = { DEFAULT_OPEN_HEIGHT_PT },
) {
    private val ids: List<PageId> = pages.map { it.id }
    private val frames: List<Rect>
    private val index: Map<PageId, Int>

    /** True when any page has no fixed height (whiteboard); such documents are panned freely. */
    val hasUnboundedPage: Boolean = pages.any { it.height == null }

    val totalHeight: Float
    val maxWidth: Float

    init {
        val out = ArrayList<Rect>(pages.size)
        val widest = pages.maxOfOrNull { it.width } ?: 0f
        val tallest = pages.maxOfOrNull { it.height ?: contentHeight(it) } ?: 0f
        var cursor = 0f
        for (p in pages) {
            val h = p.height ?: contentHeight(p)
            if (mode == PageLayoutMode.CONTINUOUS) {
                val x = (widest - p.width) / 2f
                out.add(Rect(x, cursor, x + p.width, cursor + h))
                cursor += h + gapPt
            } else {
                out.add(Rect(cursor, 0f, cursor + p.width, h))
                cursor += p.width + gapPt
            }
        }
        frames = out
        index = ids.withIndex().associate { (i, id) -> id to i }
        if (mode == PageLayoutMode.CONTINUOUS) {
            totalHeight = if (pages.isEmpty()) 0f else cursor - gapPt
            maxWidth = widest
        } else {
            totalHeight = tallest
            maxWidth = if (pages.isEmpty()) 0f else cursor - gapPt
        }
    }

    val pageCount: Int get() = ids.size

    /** Frame of [page] on the document plane; [Rect.EMPTY] for an unknown page. */
    fun frameOf(page: PageId): Rect = index[page]?.let { frames[it] } ?: Rect.EMPTY

    fun frameAt(i: Int): Rect = frames[i]

    fun pageIdAt(i: Int): PageId = ids[i]

    /** Index of [page], or -1 when it is not part of the layout. */
    fun indexOf(page: PageId): Int = index[page] ?: -1

    // Pages follow each other along one axis (down in CONTINUOUS, right in SINGLE) without overlapping, so the frames are
    // sorted by their start and by their end on it: lookups are a binary search plus the few pages around the hit, not a
    // walk over every page (these run for every finger move while scrolling; a long PDF has hundreds of pages).
    private val vertical: Boolean get() = mode == PageLayoutMode.CONTINUOUS
    private fun start(i: Int): Float = if (vertical) frames[i].t else frames[i].l
    private fun end(i: Int): Float = if (vertical) frames[i].b else frames[i].r

    /** Index of the first frame that ends at or after [v] on the main axis; [pageCount] when there is none. */
    private fun firstEndingAt(v: Float): Int {
        var lo = 0
        var hi = frames.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (end(mid) < v) lo = mid + 1 else hi = mid
        }
        return lo
    }

    /** Page whose frame contains the point (gaps belong to no page). */
    fun pageAt(x: Float, y: Float): PageId? {
        val v = if (vertical) y else x
        var i = firstEndingAt(v)
        while (i < frames.size && start(i) <= v) {
            if (frames[i].contains(x, y)) return ids[i]
            i++
        }
        return null
    }

    /** Pages whose frame intersects [viewport], in page order. */
    fun visiblePages(viewport: Rect): List<PageId> {
        val out = ArrayList<PageId>()
        val from = if (vertical) viewport.t else viewport.l
        val to = if (vertical) viewport.b else viewport.r
        var i = firstEndingAt(from)
        while (i < frames.size && start(i) <= to) {
            if (frames[i].intersects(viewport)) out.add(ids[i])
            i++
        }
        return out
    }

    /** Index of the page whose frame is nearest to ([x], [y]) (the first of equally near ones); -1 for an empty layout. */
    fun nearestIndex(x: Float, y: Float): Int {
        if (frames.isEmpty()) return -1
        val v = if (vertical) y else x
        var best = -1
        var bestD = Float.MAX_VALUE
        fun consider(i: Int) {
            val f = frames[i]
            val dx = if (x < f.l) f.l - x else if (x > f.r) x - f.r else 0f
            val dy = if (y < f.t) f.t - y else if (y > f.b) y - f.b else 0f
            val d = dx * dx + dy * dy
            if (d < bestD || (d == bestD && i < best)) { bestD = d; best = i }
        }
        // Walk outwards from the hit; a page whose distance along the main axis alone is already larger cannot win.
        val hit = firstEndingAt(v).coerceAtMost(frames.size - 1)
        var i = hit
        while (i < frames.size) {
            val gap = (start(i) - v).coerceAtLeast(0f)
            if (gap * gap > bestD) break
            consider(i)
            i++
        }
        i = hit - 1
        while (i >= 0) {
            val gap = (v - end(i)).coerceAtLeast(0f)
            if (gap * gap > bestD) break
            consider(i)
            i--
        }
        return best
    }

    companion object {
        const val DEFAULT_OPEN_HEIGHT_PT = 1000f
    }
}
