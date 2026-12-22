package app.notate.render.flow

import android.graphics.Bitmap
import android.graphics.Canvas
import app.notate.core.doc.flow.HandoutParser
import app.notate.core.geometry.Rect
import app.notate.core.model.Block
import app.notate.core.model.FlowState
import app.notate.core.model.QuizResult
import app.notate.core.model.Quizzes
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FlowLayoutTest {
    private val engine = FormulaEngine { _, size -> FormulaBox(30f, size * 1.4f, size) { } }
    private val doc = HandoutParser.parse(
        """
        # Title

        Some text with ${'$'}x^2${'$'}.

        ${'$'}${'$'}E=mc^2${'$'}${'$'}

        :::quiz
        Pick one
        - [ ] a
        - [x] b
        > because
        :::

        :::quiz
        Write it down
        > the solution
        :::
        """.trimIndent(),
    )
    private val layout = FlowLayout.build(doc, 595f, engine)
    private val choice = doc.blocks.filterIsInstance<Block.Quiz>()[0]
    private val written = doc.blocks.filterIsInstance<Block.Quiz>()[1]

    /** Taps down the card of [quiz] at [x] until one changes the answer in the way [wanted] accepts. */
    private fun tapUntil(quiz: Block.Quiz, state: FlowState?, x: Float, wanted: (FlowTap) -> Boolean): FlowTap {
        val r = layout.rectOf(quiz.id)!!
        var y = r.t
        while (y < r.b) {
            layout.onTap(x, y, state)?.takeIf(wanted)?.let { return it }
            y += 2f
        }
        throw AssertionError("no tap on ${quiz.id} did what was wanted")
    }

    @Test fun blocksStackDownThePageInsideTheMargins() {
        assertThat(layout.heightPt).isGreaterThan(200f)
        val a = layout.rectOf(choice.id)!!
        val b = layout.rectOf(written.id)!!
        assertThat(a.l).isAtLeast(FlowLayout.MARGIN_PT)
        assertThat(a.r).isAtMost(595f - FlowLayout.MARGIN_PT + 0.01f)
        assertThat(b.t).isGreaterThan(a.b)
        assertThat(b.b).isLessThan(layout.heightPt)
    }

    @Test fun tappingAnOptionThenCheckGradesAChoiceQuestion() {
        val x = FlowLayout.MARGIN_PT + 60f
        val second = tapUntil(choice, null, x) { it.answer.selected == listOf(1) }
        var state = FlowState(mapOf(second.quizId to second.answer))
        val checked = tapUntil(choice, state, FlowLayout.MARGIN_PT + 30f) { it.answer.checked }
        state = FlowState(mapOf(checked.quizId to checked.answer))
        assertThat(Quizzes.grade(choice, state.answers[choice.id])).isEqualTo(QuizResult.CORRECT)
        // Checked: the options no longer react, the button resets.
        val again = tapUntil(choice, state, FlowLayout.MARGIN_PT + 30f) { true }
        assertThat(again.answer.checked).isFalse()
        assertThat(again.answer.selected).isEmpty()
    }

    @Test fun aHandwrittenQuestionShowsItsSolutionAndIsMarkedByTheReader() {
        val shown = tapUntil(written, null, FlowLayout.MARGIN_PT + 30f) { it.answer.checked }
        val state = FlowState(mapOf(written.id to shown.answer))
        assertThat(Quizzes.grade(written, shown.answer)).isEqualTo(QuizResult.UNANSWERED)
        val right = tapUntil(written, state, FlowLayout.MARGIN_PT + 150f) { it.answer.selfMark != null }
        assertThat(right.answer.selfMark).isTrue()
        val wrong = tapUntil(written, state, FlowLayout.MARGIN_PT + 240f) { it.answer.selfMark != null }
        assertThat(wrong.answer.selfMark).isFalse()
    }

    @Test fun aTapOutsideEveryQuestionDoesNothing() {
        assertThat(layout.onTap(300f, FlowLayout.MARGIN_PT + 2f, null)).isNull()
    }

    @Test fun drawingEveryStateDoesNotThrow() {
        val canvas = Canvas(Bitmap.createBitmap(600, 900, Bitmap.Config.ARGB_8888))
        val clip = Rect(0f, 0f, 595f, layout.heightPt)
        layout.draw(canvas, clip, null)
        val a = Quizzes.check(choice, Quizzes.tapOption(choice, null, 0))
        val w = Quizzes.selfMark(written, Quizzes.check(written, null), true)
        layout.draw(canvas, clip, FlowState(mapOf(choice.id to a, written.id to w)))
    }
}
