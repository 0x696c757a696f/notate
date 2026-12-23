package app.notate.editor.popup

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import app.notate.editor.ui.Ink
import app.notate.editor.ui.dp
import app.notate.editor.ui.invertingBackground

/** Small view builders shared by the popups (code-built views: no layout XML, no theme dependence). */
object PopupUi {
    fun text(context: Context, text: CharSequence, sp: Float = 16f, color: Int = Color.BLACK): TextView =
        TextView(context).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            setTextColor(color)
        }

    fun column(context: Context): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(context.dp(12), context.dp(10), context.dp(12), context.dp(10))
    }

    /** A flat text button: inverts while pressed. */
    fun button(context: Context, label: CharSequence, onClick: () -> Unit): TextView =
        text(context, label).apply {
            gravity = Gravity.CENTER
            minHeight = context.dp(44)
            minWidth = context.dp(88)
            setPadding(context.dp(12), 0, context.dp(12), 0)
            background = invertingBackground()
            setTextColor(android.content.res.ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_pressed), intArrayOf()), intArrayOf(Color.WHITE, Color.BLACK),
            ))
            setOnClickListener { onClick() }
        }
}

/**
 * Horizontal slider drawn by hand (no theme, no animation). [onLive] fires while dragging, [onCommit] once when the finger or
 * pen lifts. Values run from [min] to [max]. With [power] above 1 the low end of the range gets more of the track (a pen
 * width: most of the useful values are thin); [snap] rounds every value the knob produces.
 */
class SliderView(
    context: Context,
    private val min: Float,
    private val max: Float,
    value: Float,
    private val onLive: (Float) -> Unit,
    private val onCommit: (Float) -> Unit,
    private val power: Float = 1f,
    private val snap: (Float) -> Float = { it },
) : View(context) {
    var value: Float = value.coerceIn(min, max)
        private set
    private val track = Paint().apply { color = Ink.BLACK; strokeWidth = dp(2).toFloat(); style = Paint.Style.STROKE }
    private val knob = Paint().apply { color = Ink.BLACK; style = Paint.Style.FILL; isAntiAlias = true }
    private val knobHole = Paint().apply { color = Ink.WHITE; style = Paint.Style.FILL; isAntiAlias = true }

    init {
        minimumHeight = dp(44)
        isFocusable = true
    }

    // Screen readers and switch access: the slider is a seek bar that steps a twentieth of its track per action.
    override fun getAccessibilityClassName(): CharSequence = android.widget.SeekBar::class.java.name

    override fun onInitializeAccessibilityNodeInfo(info: android.view.accessibility.AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.rangeInfo = android.view.accessibility.AccessibilityNodeInfo.RangeInfo.obtain(
            android.view.accessibility.AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_FLOAT, min, max, value,
        )
        if (value < max) info.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
        if (value > min) info.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD)
    }

    override fun performAccessibilityAction(action: Int, arguments: android.os.Bundle?): Boolean {
        val dir = when (action) {
            android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> 1
            android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> -1
            else -> return super.performAccessibilityAction(action, arguments)
        }
        val f = SliderScale.fraction(value, min, max, power) + dir * A11Y_STEP
        value = snap(SliderScale.value(f, min, max, power)).coerceIn(min, max)
        invalidate()
        onLive(value)
        onCommit(value)
        return true
    }

    /** Moves the knob without reporting (the value was changed by a button next to the slider). */
    fun show(v: Float) {
        value = v.coerceIn(min, max)
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(resolveSize(dp(240), widthMeasureSpec), resolveSize(dp(44), heightMeasureSpec))
    }

    private fun knobX(): Float {
        val l = dp(KNOB_R).toFloat()
        return l + SliderScale.fraction(value, min, max, power) * (width - 2 * l)
    }

    override fun onDraw(canvas: Canvas) {
        val cy = height / 2f
        val l = dp(KNOB_R).toFloat()
        canvas.drawLine(l, cy, width - l, cy, track)
        val x = knobX()
        canvas.drawCircle(x, cy, dp(KNOB_R).toFloat(), knob)
        canvas.drawCircle(x, cy, dp(KNOB_R - 4).toFloat(), knobHole)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                set(ev.x)
                onLive(value)
            }
            MotionEvent.ACTION_UP -> {
                set(ev.x)
                onLive(value)
                onCommit(value)
            }
        }
        return true
    }

    private fun set(x: Float) {
        val l = dp(KNOB_R).toFloat()
        val span = (width - 2 * l).coerceAtLeast(1f)
        value = snap(SliderScale.value((x - l) / span, min, max, power)).coerceIn(min, max)
        invalidate()
    }

    private companion object {
        const val KNOB_R = 14
        const val A11Y_STEP = 0.05f
    }
}

/** Track position ↔ value of a [SliderView]: `value = min + fraction^power × (max − min)`. Pure. */
object SliderScale {
    fun value(fraction: Float, min: Float, max: Float, power: Float): Float =
        min + Math.pow(fraction.coerceIn(0f, 1f).toDouble(), power.toDouble()).toFloat() * (max - min)

    fun fraction(value: Float, min: Float, max: Float, power: Float): Float =
        if (max > min) Math.pow(((value - min) / (max - min)).coerceIn(0f, 1f).toDouble(), 1.0 / power).toFloat() else 0f
}
