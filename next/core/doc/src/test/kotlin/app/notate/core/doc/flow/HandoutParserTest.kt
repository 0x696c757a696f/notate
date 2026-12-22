package app.notate.core.doc.flow

import app.notate.core.model.Background
import app.notate.core.model.AssetId
import app.notate.core.model.Block
import app.notate.core.model.FlowDoc
import app.notate.core.model.FlowState
import app.notate.core.model.Inline
import app.notate.core.model.QuizAnswer
import app.notate.core.model.QuizResult
import app.notate.core.model.Quizzes
import app.notate.core.store.codec.JsonCodecs
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HandoutParserTest {
    private val sample = """
        # Damped vibration

        The equation of motion is
        written on **two** lines with ${'$'}m\ddot{x}+kx=0${'$'} inline.

        ${'$'}${'$'}
        \omega_n = \sqrt{k/m}
        ${'$'}${'$'}
        ${'$'}${'$'}E = mc^2${'$'}${'$'}

        - first item
        ## Practice

        :::quiz
        What is the derivative of ${'$'}x^2${'$'}?
        - [ ] ${'$'}x${'$'}
        - [x] ${'$'}2x${'$'}
        - [ ] 2
        > Power rule.
        :::

        :::quiz
        Derive the natural frequency.
        > ${'$'}\omega_n${'$'} as above
        :::
        Price is 5${'$'} only.
    """.trimIndent()

    @Test fun readsHeadingsParagraphsFormulasAndQuizzes() {
        val doc = HandoutParser.parse(sample)
        assertThat(doc.title).isEqualTo("Damped vibration")
        assertThat(doc.blocks.map { it::class.simpleName }).containsExactly(
            "Heading", "Paragraph", "Formula", "Formula", "Paragraph", "Heading", "Quiz", "Quiz", "Paragraph",
        ).inOrder()
        assertThat(doc.blocks.map { it.id }.toSet()).hasSize(doc.blocks.size)
        val p = doc.blocks[1] as Block.Paragraph
        assertThat(p.text).containsExactly(
            Inline.Text("The equation of motion is written on "), Inline.Text("two", bold = true), Inline.Text(" lines with "),
            Inline.Math("m\\ddot{x}+kx=0"), Inline.Text(" inline."),
        ).inOrder()
        assertThat((doc.blocks[2] as Block.Formula).src).isEqualTo("\\omega_n = \\sqrt{k/m}")
        assertThat((doc.blocks[3] as Block.Formula).src).isEqualTo("E = mc^2")
        assertThat((doc.blocks[4] as Block.Paragraph).bullet).isTrue()
        assertThat((doc.blocks[5] as Block.Heading).level).isEqualTo(2)
        // A lone dollar sign is text, not a formula.
        assertThat((doc.blocks[8] as Block.Paragraph).text).containsExactly(Inline.Text("Price is 5$ only."))
    }

    @Test fun choiceQuestionIsGradedByTheApp() {
        val q = HandoutParser.parse(sample).blocks[6] as Block.Quiz
        assertThat(q.isChoice).isTrue()
        assertThat(q.options).hasSize(3)
        assertThat(q.answer).containsExactly(1)
        assertThat(HandoutParser.plain(q.solution)).isEqualTo("Power rule.")

        var a: QuizAnswer? = null
        assertThat(Quizzes.grade(q, a)).isEqualTo(QuizResult.UNANSWERED)
        assertThat(Quizzes.check(q, a).checked).isFalse()                  // nothing selected yet
        a = Quizzes.tapOption(q, a, 0)
        a = Quizzes.tapOption(q, a, 1)                                     // single choice: replaces
        assertThat(a.selected).containsExactly(1)
        assertThat(Quizzes.grade(q, a)).isEqualTo(QuizResult.UNANSWERED)   // not checked yet
        a = Quizzes.check(q, a)
        assertThat(Quizzes.grade(q, a)).isEqualTo(QuizResult.CORRECT)
        assertThat(Quizzes.tapOption(q, a, 0)).isEqualTo(a)                // locked once checked
        val wrong = Quizzes.check(q, Quizzes.tapOption(q, Quizzes.reset(), 2))
        assertThat(Quizzes.grade(q, wrong)).isEqualTo(QuizResult.WRONG)
    }

    @Test fun multipleChoiceTogglesAndNeedsEveryRightOption() {
        val q = Block.Quiz("q", emptyList(), listOf(emptyList(), emptyList(), emptyList()), answer = listOf(0, 2))
        var a = Quizzes.tapOption(q, null, 2)
        a = Quizzes.tapOption(q, a, 1)
        a = Quizzes.tapOption(q, a, 1)                                     // toggled off again
        assertThat(Quizzes.grade(q, Quizzes.check(q, a))).isEqualTo(QuizResult.WRONG)
        a = Quizzes.tapOption(q, a, 0)
        assertThat(a.selected).containsExactly(0, 2).inOrder()
        assertThat(Quizzes.grade(q, Quizzes.check(q, a))).isEqualTo(QuizResult.CORRECT)
    }

    @Test fun handwrittenQuestionIsMarkedByTheReader() {
        val doc = HandoutParser.parse(sample)
        val q = doc.blocks[7] as Block.Quiz
        assertThat(q.isChoice).isFalse()
        assertThat(Quizzes.selfMark(q, null, true).selfMark).isNull()      // the solution must be shown first
        var a = Quizzes.check(q, null)
        assertThat(Quizzes.grade(q, a)).isEqualTo(QuizResult.UNANSWERED)
        a = Quizzes.selfMark(q, a, false)
        assertThat(Quizzes.grade(q, a)).isEqualTo(QuizResult.WRONG)
        val state = FlowState(mapOf(q.id to a, doc.blocks[6].id to QuizAnswer(listOf(1), checked = true)))
        assertThat(Quizzes.score(doc, state)).isEqualTo(Triple(1, 2, 2))
    }

    @Test fun blocksAndTheFlowBackgroundSurviveJson() {
        val doc = HandoutParser.parse(sample)
        val json = JsonCodecs.json.encodeToString(FlowDoc.serializer(), doc)
        assertThat(JsonCodecs.json.decodeFromString(FlowDoc.serializer(), json)).isEqualTo(doc)
        val bg: Background = Background.Flow(AssetId("abc"))
        assertThat(JsonCodecs.decodeBackground(JsonCodecs.encodeBackground(bg))).isEqualTo(bg)
    }
}
