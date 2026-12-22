package app.notate.render.flow

import android.graphics.Canvas
import android.graphics.Color
import ru.noties.jlatexmath.JLatexMathDrawable

/**
 * A laid-out formula in page points. [draw] paints it with its top-left corner at the canvas origin; [baselinePt] is the
 * distance from the top to the text baseline, so inline formulas sit on the line.
 */
class FormulaBox(val widthPt: Float, val heightPt: Float, val baselinePt: Float, val draw: (Canvas) -> Unit)

/** Turns formula source into vector drawing. Null = the source could not be typeset; the caller shows it as text. */
fun interface FormulaEngine {
    fun layout(latex: String, sizePt: Float): FormulaBox?
}

/**
 * LaTeX formulas through JLaTeXMath (pure Java, draws on an Android canvas). The prototype's engine: it stands behind
 * [FormulaEngine] so that Typst can replace it. The library measures in whole pixels, so formulas are typeset [SCALE] times
 * larger and drawn scaled down. Any thread; drawing one formula is serialized.
 */
object JLatexFormulaEngine : FormulaEngine {
    private const val SCALE = 8f

    override fun layout(latex: String, sizePt: Float): FormulaBox? = try {
        val d = JLatexMathDrawable.builder(latex).textSize(sizePt * SCALE).color(Color.BLACK).padding(0).build()
        val w = d.intrinsicWidth
        val h = d.intrinsicHeight
        if (w <= 0 || h <= 0) {
            null
        } else {
            d.setBounds(0, 0, w, h)
            val base = runCatching { d.icon().baseLine }.getOrDefault(0.8f).coerceIn(0.1f, 1f)
            FormulaBox(w / SCALE, h / SCALE, h / SCALE * base) { canvas ->
                synchronized(d) {
                    canvas.save()
                    canvas.scale(1f / SCALE, 1f / SCALE)
                    d.draw(canvas)
                    canvas.restore()
                }
            }
        }
    } catch (t: Throwable) {     // a formula the library cannot parse, or the library missing: fall back to the source text
        null
    }
}
