package app.notate.render.flow

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ReplacementSpan
import android.text.style.StyleSpan
import app.notate.core.geometry.Rect
import app.notate.core.model.Block
import app.notate.core.model.FlowDoc
import app.notate.core.model.FlowState
import app.notate.core.model.Inline
import app.notate.core.model.QuizAnswer
import app.notate.core.model.QuizResult
import app.notate.core.model.Quizzes
import kotlin.math.ceil
import kotlin.math.max

/** A tap on a quiz changed its answer: store [answer] for [quizId] and redraw [dirty] (page points). */
class FlowTap(val quizId: String, val answer: QuizAnswer, val dirty: Rect)

/** Labels the layout draws. English only, like the rest of the app. */
data class FlowLabels(
    val check: String = "Check",
    val showSolution: String = "Show solution",
    val tryAgain: String = "Try again",
    val right: String = "I got it",
    val wrong: String = "I missed it",
    val correct: String = "Correct",
    val notQuite: String = "Not quite",
    val writeHere: String = "Write your answer here",
)

/**
 * A handout laid out to a page width: where every block sits, how to draw it, and what a tap means. Everything is in page
 * points. The geometry does not depend on the answers (the solution's space is always reserved), so ink written beside a
 * question stays where it was written. Built once per handout and width; drawing is serialized, so any thread may draw.
 */
class FlowLayout private constructor(
    val widthPt: Float,
    val heightPt: Float,
    private val items: List<Item>,
    private val labels: FlowLabels,
) {
    private sealed class Item(val rect: Rect)
    private class TextItem(rect: Rect, val layout: StaticLayout) : Item(rect)
    private class FormulaItem(rect: Rect, val box: FormulaBox) : Item(rect)
    private class QuizItem(
        rect: Rect,
        val quiz: Block.Quiz,
        val prompt: TextItem,
        val options: List<TextItem>,       // rect = the whole tappable row; the text starts OPTION_INDENT to the right
        val answerArea: Rect?,             // handwritten questions: where the reader writes
        val buttons: List<Rect>,           // three button slots
        val resultAt: Float,               // x of the result label, on the button row
        val solution: TextItem?,
    ) : Item(rect)

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.75f; color = Color.BLACK }
    private val thick = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f; color = Color.BLACK }
    private val faint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.5f; color = GRAY }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.BLACK }
    private val label = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = SMALL_PT; color = Color.BLACK; textAlign = Paint.Align.CENTER }
    private val labelBold = TextPaint(label).apply { typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.LEFT }
    private val hint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = SMALL_PT; color = GRAY }

    /** Draws the blocks that touch [clip]; [state] decides what the quiz blocks show. */
    fun draw(canvas: Canvas, clip: Rect, state: FlowState?) = synchronized(this) {
        for (it in items) {
            if (it.rect.b < clip.t || it.rect.t > clip.b) continue
            when (it) {
                is TextItem -> drawText(canvas, it, 0f)
                is FormulaItem -> { canvas.save(); canvas.translate(it.rect.l, it.rect.t); it.box.draw(canvas); canvas.restore() }
                is QuizItem -> drawQuiz(canvas, it, state?.answers?.get(it.quiz.id))
            }
        }
    }

    private fun drawText(canvas: Canvas, t: TextItem, indent: Float) {
        canvas.save()
        canvas.translate(t.rect.l + indent, t.rect.t + if (indent > 0f) OPTION_PAD else 0f)
        t.layout.draw(canvas)
        canvas.restore()
    }

    private fun drawQuiz(canvas: Canvas, q: QuizItem, a: QuizAnswer?) {
        val checked = a?.checked == true
        val result = Quizzes.grade(q.quiz, a)
        canvas.drawRect(q.rect.l, q.rect.t, q.rect.r, q.rect.b, line)
        drawText(canvas, q.prompt, 0f)
        q.options.forEachIndexed { i, o ->
            val selected = a?.selected?.contains(i) == true
            val right = i in q.quiz.answer
            val cx = o.rect.l + MARK_PT
            val cy = o.rect.t + OPTION_PAD + BODY_PT * 0.7f
            val r = MARK_PT * 0.5f
            if (q.quiz.isMultiple) {
                canvas.drawRect(cx - r, cy - r, cx + r, cy + r, line)
                if (selected) canvas.drawRect(cx - r + 1.5f, cy - r + 1.5f, cx + r - 1.5f, cy + r - 1.5f, fill)
            } else {
                canvas.drawCircle(cx, cy, r, line)
                if (selected) canvas.drawCircle(cx, cy, r - 1.5f, fill)
            }
            drawText(canvas, o, OPTION_INDENT)
            if (checked && right) canvas.drawRect(o.rect.l + 1f, o.rect.t + 1f, o.rect.r - 1f, o.rect.b - 1f, thick)      // the right answer: framed
            if (checked && selected && !right) {                                                                          // a wrong pick: struck out
                val y = o.rect.t + o.rect.height / 2f
                canvas.drawLine(o.rect.l + OPTION_INDENT, y, o.rect.r - 6f, y, thick)
            }
        }
        q.answerArea?.let { r ->
            canvas.drawRect(r.l, r.t, r.r, r.b, faint)
            canvas.drawText(labels.writeHere, r.l + 4f, r.t + SMALL_PT + 3f, hint)
        }
        val names = buttonNames(q.quiz, a)
        names.forEachIndexed { i, name -> if (name != null) drawButton(canvas, q.buttons[i], name) }
        if (result != QuizResult.UNANSWERED) {
            val b = q.buttons[0]
            canvas.drawText(if (result == QuizResult.CORRECT) labels.correct else labels.notQuite, q.resultAt, b.t + b.height / 2f + SMALL_PT * 0.35f, labelBold)
        }
        if (checked) q.solution?.let { drawText(canvas, it, 0f) }
    }

    private fun drawButton(canvas: Canvas, r: Rect, name: String) {
        canvas.drawRoundRect(r.l, r.t, r.r, r.b, 3f, 3f, line)
        canvas.drawText(name, (r.l + r.r) / 2f, r.t + r.height / 2f + SMALL_PT * 0.35f, label)
    }

    /** What the three button slots show for this answer; null = empty slot. */
    private fun buttonNames(quiz: Block.Quiz, a: QuizAnswer?): List<String?> {
        val checked = a?.checked == true
        return when {
            !checked -> listOf(if (quiz.isChoice) labels.check else labels.showSolution, null, null)
            !quiz.isChoice && a?.selfMark == null -> listOf(null, labels.right, labels.wrong)
            else -> listOf(labels.tryAgain, null, null)
        }
    }

    /** A finger tap at ([x], [y]) on the page: the new answer of the quiz it hit, or null when it hit nothing that reacts. */
    fun onTap(x: Float, y: Float, state: FlowState?): FlowTap? {
        val q = items.firstOrNull { it is QuizItem && it.rect.contains(x, y) } as? QuizItem ?: return null
        val a = state?.answers?.get(q.quiz.id)
        val option = q.options.indexOfFirst { it.rect.contains(x, y) }
        val next: QuizAnswer = if (option >= 0) {
            Quizzes.tapOption(q.quiz, a, option)
        } else {
            val slot = q.buttons.indexOfFirst { it.contains(x, y) }
            if (slot < 0 || buttonNames(q.quiz, a)[slot] == null) return null
            val checked = a?.checked == true
            when {
                !checked -> Quizzes.check(q.quiz, a)
                !q.quiz.isChoice && a?.selfMark == null -> Quizzes.selfMark(q.quiz, a, correct = slot == 1)
                else -> Quizzes.reset()
            }
        }
        if (next == (a ?: QuizAnswer())) return null
        return FlowTap(q.quiz.id, next, q.rect)
    }

    /** Where the block [id] sits on the page, or null. */
    fun rectOf(id: String): Rect? = items.firstOrNull { (it as? QuizItem)?.quiz?.id == id }?.rect

    companion object {
        const val MARGIN_PT = 48f
        const val BODY_PT = 11f
        const val SMALL_PT = 9f
        private const val FORMULA_PT = 13f
        private const val GAP_PT = 9f
        private const val CARD_PAD = 10f
        private const val MARK_PT = 9f
        private const val OPTION_INDENT = 24f
        private const val OPTION_PAD = 5f
        private const val BUTTON_H = 22f
        private const val BUTTON_W = 86f
        private const val ANSWER_AREA_PT = 110f
        private const val GRAY = 0xFF808080.toInt()
        private val HEADING_PT = floatArrayOf(20f, 15f, 12.5f)

        /** Lays [doc] out on a page [widthPt] wide. */
        fun build(doc: FlowDoc, widthPt: Float, engine: FormulaEngine, labels: FlowLabels = FlowLabels()): FlowLayout {
            val items = ArrayList<Item>()
            val left = MARGIN_PT
            val contentW = max(120f, widthPt - 2 * MARGIN_PT)
            var y = MARGIN_PT
            fun text(runs: List<Inline>, x: Float, top: Float, w: Float, sizePt: Float, bold: Boolean, prefix: String = ""): TextItem {
                val layout = layoutOf(prefix, runs, w, sizePt, bold, engine)
                return TextItem(Rect(x, top, x + w, top + layout.height), layout)
            }
            for (b in doc.blocks) {
                when (b) {
                    is Block.Heading -> {
                        val size = HEADING_PT[(b.level - 1).coerceIn(0, 2)]
                        y += size * 0.5f
                        val t = text(b.text, left, y, contentW, size, bold = true)
                        items += t
                        y = t.rect.b + GAP_PT
                    }
                    is Block.Paragraph -> {
                        val t = if (b.bullet) text(b.text, left + 12f, y, contentW - 12f, BODY_PT, false, "•  ") else text(b.text, left, y, contentW, BODY_PT, false)
                        items += t
                        y = t.rect.b + GAP_PT
                    }
                    is Block.Formula -> {
                        val box = engine.layout(b.src, FORMULA_PT)
                        if (box == null) {
                            val t = text(listOf(Inline.Text(b.src)), left, y, contentW, BODY_PT, false)
                            items += t
                            y = t.rect.b + GAP_PT
                        } else {
                            val x = left + max(0f, (contentW - box.widthPt) / 2f)
                            items += FormulaItem(Rect(x, y + 2f, x + box.widthPt, y + 2f + box.heightPt), box)
                            y += box.heightPt + 4f + GAP_PT
                        }
                    }
                    is Block.Quiz -> {
                        val top = y
                        val inL = left + CARD_PAD
                        val inW = contentW - 2 * CARD_PAD
                        var cy = top + CARD_PAD
                        val prompt = text(b.prompt, inL, cy, inW, BODY_PT, bold = true)
                        cy = prompt.rect.b + 6f
                        val options = b.options.map { runs ->
                            val layout = layoutOf("", runs, inW - OPTION_INDENT - 4f, BODY_PT, false, engine)
                            val h = max(layout.height + 2 * OPTION_PAD, 26f)        // a row tall enough for a finger at reading zoom
                            TextItem(Rect(inL, cy, inL + inW, cy + h), layout).also { cy += h + 2f }
                        }
                        val area = if (b.isChoice) null else Rect(inL, cy, inL + inW, cy + ANSWER_AREA_PT).also { cy = it.b + 6f }
                        cy += 4f
                        val buttons = (0..2).map { i -> Rect(inL + i * (BUTTON_W + 8f), cy, inL + i * (BUTTON_W + 8f) + BUTTON_W, cy + BUTTON_H) }
                        val resultAt = inL + BUTTON_W + 12f
                        cy += BUTTON_H + 6f
                        val solution = if (b.solution.isEmpty()) null else text(b.solution, inL, cy, inW, BODY_PT, false).also { cy = it.rect.b + 4f }
                        cy += CARD_PAD - 4f
                        items += QuizItem(Rect(left, top, left + contentW, cy), b, prompt, options, area, buttons, resultAt, solution)
                        y = cy + GAP_PT + 4f
                    }
                }
            }
            return FlowLayout(widthPt, y + MARGIN_PT, items, labels)
        }

        private fun layoutOf(prefix: String, runs: List<Inline>, widthPt: Float, sizePt: Float, bold: Boolean, engine: FormulaEngine): StaticLayout {
            val sb = SpannableStringBuilder(prefix)
            for (r in runs) {
                when (r) {
                    is Inline.Text -> {
                        val start = sb.length
                        sb.append(r.text)
                        val style = (if (r.bold) Typeface.BOLD else 0) or (if (r.italic) Typeface.ITALIC else 0)
                        if (style != 0 && sb.length > start) sb.setSpan(StyleSpan(style), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    is Inline.Math -> {
                        val box = engine.layout(r.src, sizePt)
                        if (box == null) {
                            sb.append(r.src)
                        } else {
                            val start = sb.length
                            sb.append('\uFFFC')
                            sb.setSpan(FormulaSpan(box), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                    }
                }
            }
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
                textSize = sizePt
                color = Color.BLACK
                typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
            return StaticLayout.Builder.obtain(sb, 0, sb.length, paint, max(1, ceil(widthPt).toInt()))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setLineSpacing(0f, 1.3f).build()
        }
    }
}

/** An inline formula inside a line of text: takes the formula's width and makes the line tall enough for it. */
private class FormulaSpan(private val box: FormulaBox) : ReplacementSpan() {
    override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int {
        if (fm != null) {
            val up = -ceil(box.baselinePt).toInt()
            val down = ceil(box.heightPt - box.baselinePt).toInt()
            if (up < fm.ascent) fm.ascent = up
            if (up < fm.top) fm.top = up
            if (down > fm.descent) fm.descent = down
            if (down > fm.bottom) fm.bottom = down
        }
        return ceil(box.widthPt + 1f).toInt()
    }

    override fun draw(canvas: Canvas, text: CharSequence?, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
        canvas.save()
        canvas.translate(x, y - box.baselinePt)
        box.draw(canvas)
        canvas.restore()
    }
}
