package app.notate.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A handout: content blocks (text, formulas, quiz questions) that the app lays out and draws itself as the background of a
 * page, so ink goes on top exactly as on paper. The blocks are data, not code: nothing in them runs. Stored as a JSON
 * asset of the document ([Background.Flow]).
 */
@Serializable
data class FlowDoc(val version: Int = 1, val title: String = "", val blocks: List<Block> = emptyList())

/** A run of text inside a block. */
@Serializable
sealed interface Inline {
    @Serializable @SerialName("text")
    data class Text(val text: String, val bold: Boolean = false, val italic: Boolean = false) : Inline

    /** Inline formula, LaTeX source without the dollar signs. */
    @Serializable @SerialName("math")
    data class Math(val src: String) : Inline
}

/** One content block. [id] is unique within the handout and stays the same when the handout is edited elsewhere. */
@Serializable
sealed interface Block {
    val id: String

    /** [level] 1..3. */
    @Serializable @SerialName("heading")
    data class Heading(override val id: String, val level: Int, val text: List<Inline>) : Block

    /** [bullet]: a list item. */
    @Serializable @SerialName("paragraph")
    data class Paragraph(override val id: String, val text: List<Inline>, val bullet: Boolean = false) : Block

    /** Display formula on its own line, LaTeX source. */
    @Serializable @SerialName("formula")
    data class Formula(override val id: String, val src: String) : Block

    /**
     * A question. With [options] it is a choice question: [answer] holds the indices of the right options (more than one =
     * multiple choice) and the app grades it. Without options it is answered in handwriting; the reader then reveals
     * [solution] and marks the answer right or wrong themselves.
     */
    @Serializable @SerialName("quiz")
    data class Quiz(
        override val id: String,
        val prompt: List<Inline>,
        val options: List<List<Inline>> = emptyList(),
        val answer: List<Int> = emptyList(),
        val solution: List<Inline> = emptyList(),
    ) : Block {
        val isChoice: Boolean get() = options.isNotEmpty()
        val isMultiple: Boolean get() = answer.size > 1
    }
}

/** What the reader did with one quiz block. [selfMark] is only used by handwritten questions. */
@Serializable
data class QuizAnswer(val selected: List<Int> = emptyList(), val checked: Boolean = false, val selfMark: Boolean? = null)

/** The reader's answers of a handout, by block id. Part of [DocumentMeta]. */
@Serializable
data class FlowState(val answers: Map<String, QuizAnswer> = emptyMap())

enum class QuizResult { UNANSWERED, CORRECT, WRONG }

/** Grading and answering rules for quiz blocks. Pure functions. */
object Quizzes {
    /** The result once the reader asked for it ([QuizAnswer.checked]); before that every question is unanswered. */
    fun grade(quiz: Block.Quiz, a: QuizAnswer?): QuizResult {
        if (a == null || !a.checked) return QuizResult.UNANSWERED
        if (!quiz.isChoice) return when (a.selfMark) { true -> QuizResult.CORRECT; false -> QuizResult.WRONG; null -> QuizResult.UNANSWERED }
        if (a.selected.isEmpty()) return QuizResult.UNANSWERED
        return if (a.selected.toSet() == quiz.answer.toSet()) QuizResult.CORRECT else QuizResult.WRONG
    }

    /** The reader tapped [option]: single choice replaces the selection, multiple choice toggles it. A checked question no longer changes. */
    fun tapOption(quiz: Block.Quiz, a: QuizAnswer?, option: Int): QuizAnswer {
        val cur = a ?: QuizAnswer()
        if (cur.checked || option !in quiz.options.indices) return cur
        val next = if (!quiz.isMultiple) listOf(option) else if (option in cur.selected) cur.selected - option else (cur.selected + option).sorted()
        return cur.copy(selected = next)
    }

    /** "Check" (choice, needs a selection) or "Show solution" (handwritten). */
    fun check(quiz: Block.Quiz, a: QuizAnswer?): QuizAnswer {
        val cur = a ?: QuizAnswer()
        return if (quiz.isChoice && cur.selected.isEmpty()) cur else cur.copy(checked = true)
    }

    /** Handwritten question, after the solution is shown: the reader says whether they had it right. */
    fun selfMark(quiz: Block.Quiz, a: QuizAnswer?, correct: Boolean): QuizAnswer {
        val cur = a ?: QuizAnswer()
        return if (quiz.isChoice || !cur.checked) cur else cur.copy(selfMark = correct)
    }

    /** "Try again": back to unanswered. */
    fun reset(): QuizAnswer = QuizAnswer()

    /** (correct, graded, total) over all quiz blocks of [doc]. */
    fun score(doc: FlowDoc, state: FlowState?): Triple<Int, Int, Int> {
        var correct = 0
        var graded = 0
        var total = 0
        for (b in doc.blocks) {
            if (b !is Block.Quiz) continue
            total++
            when (grade(b, state?.answers?.get(b.id))) {
                QuizResult.CORRECT -> { correct++; graded++ }
                QuizResult.WRONG -> graded++
                QuizResult.UNANSWERED -> Unit
            }
        }
        return Triple(correct, graded, total)
    }
}
