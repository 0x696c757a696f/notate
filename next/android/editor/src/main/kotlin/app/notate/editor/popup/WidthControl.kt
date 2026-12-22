package app.notate.editor.popup

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import app.notate.editor.R
import app.notate.editor.ui.dp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Stroke thickness, the way GoodNotes and Notability set it: the value in mm between a "thinner" and a "thicker" button
 * (one step each: exact, and easy to hit on e-ink), a slider for big changes, and a row of common widths to pick with one
 * tap. The slider gives the thin end of the range most of its track: on a straight 0.1 to 3 mm scale the widths people
 * write with (0.2 to 0.7 mm) shared a sixth of it and could not be set. Values are whole steps ([WidthSteps]).
 * [onLive] follows the knob; [onChange] fires for every committed value.
 */
internal class WidthControl(
    context: Context,
    private val highlighter: Boolean,
    mm: Float,
    private val onLive: (Float) -> Unit = {},
    private val onChange: (Float) -> Unit,
) : LinearLayout(context) {
    private val lo = WidthSteps.min(highlighter)
    private val hi = WidthSteps.max(highlighter)
    var value: Float = WidthSteps.snap(mm, highlighter)
        private set
    private val label = PopupUi.text(context, "", 18f).apply { gravity = Gravity.CENTER }
    private val slider = SliderView(
        context, lo, hi, value, onLive = { show(it); onLive(it) }, onCommit = { set(it) },
        power = if (highlighter) 1f else 2f, snap = { WidthSteps.snap(it, highlighter) },
    ).apply { contentDescription = context.getString(R.string.pen_thickness) }
    private val chips = ArrayList<Pair<Float, TextView>>()

    init {
        orientation = VERTICAL
        val row = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(stepButton("\u2212", R.string.width_thinner) { set(WidthSteps.step(value, -1, highlighter)) })
        row.addView(label, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        row.addView(stepButton("+", R.string.width_thicker) { set(WidthSteps.step(value, 1, highlighter)) })
        addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(slider, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        val presets = LinearLayout(context).apply { orientation = HORIZONTAL }
        for (p in WidthSteps.presets(highlighter)) {
            val chip = PopupUi.button(context, WidthSteps.short(p)) { set(p) }.apply {
                minWidth = 0
                minimumWidth = 0
                setPadding(0, 0, 0, 0)
                contentDescription = WidthSteps.text(p)
            }
            chips.add(p to chip)
            presets.addView(chip, LayoutParams(0, context.dp(44), 1f))
        }
        addView(presets, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        show(value)
    }

    private fun stepButton(text: String, description: Int, onClick: () -> Unit): TextView =
        PopupUi.button(context, text, onClick).apply {
            minWidth = context.dp(56)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 22f)
            contentDescription = context.getString(description)
        }

    private fun set(v: Float) {
        value = WidthSteps.snap(v, highlighter)
        slider.show(value)
        show(value)
        onChange(value)
    }

    private fun show(v: Float) {
        label.text = WidthSteps.text(v)
        for ((p, chip) in chips) {
            val on = abs(p - v) < 0.005f
            chip.typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            chip.paintFlags = if (on) chip.paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG else chip.paintFlags and android.graphics.Paint.UNDERLINE_TEXT_FLAG.inv()
        }
    }
}

/** The widths a pen or highlighter can have, in mm: 0.05 mm steps below 1 mm, 0.1 mm above; 0.5 mm for the highlighter. Pure. */
object WidthSteps {
    fun min(highlighter: Boolean): Float = if (highlighter) 1f else 0.1f

    fun max(highlighter: Boolean): Float = if (highlighter) 12f else 3f

    fun presets(highlighter: Boolean): List<Float> =
        if (highlighter) listOf(2f, 3f, 4f, 5f, 6f, 8f, 10f, 12f) else listOf(0.2f, 0.3f, 0.4f, 0.5f, 0.7f, 1f, 1.5f, 2f)

    private fun stepAt(mm: Float, highlighter: Boolean): Float = if (highlighter) 0.5f else if (mm < 0.999f) 0.05f else 0.1f

    /** [mm] rounded to a whole step and kept in range. */
    fun snap(mm: Float, highlighter: Boolean): Float {
        val s = stepAt(mm, highlighter)
        val v = (mm / s).roundToInt() * s
        return ((v * 100f).roundToInt() / 100f).coerceIn(min(highlighter), max(highlighter))
    }

    /** One step thinner ([dir] −1) or thicker (+1) than [mm]. */
    fun step(mm: Float, dir: Int, highlighter: Boolean): Float {
        val from = snap(mm, highlighter)
        // Going down from 1.0 mm is a fine step, going up a coarse one.
        val s = stepAt(if (dir < 0) from - 0.01f else from, highlighter)
        return snap(from + dir * s, highlighter)
    }

    /** "0.40 mm". */
    fun text(mm: Float): String = String.format(Locale.US, "%.2f mm", mm)

    /** "0.4", "1.5", "5": for a preset button or under a toolbar slot. */
    fun short(mm: Float): String {
        val r = (mm * 100f).roundToInt()
        return when {
            r % 100 == 0 -> (r / 100).toString()
            r % 10 == 0 -> String.format(Locale.US, "%.1f", mm)
            else -> String.format(Locale.US, "%.2f", mm)
        }
    }
}
