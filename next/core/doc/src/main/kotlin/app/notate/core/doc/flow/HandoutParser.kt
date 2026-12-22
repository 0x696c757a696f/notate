package app.notate.core.doc.flow

import app.notate.core.model.Block
import app.notate.core.model.FlowDoc
import app.notate.core.model.Inline

/**
 * Reads a handout written as Markdown text into content blocks. Markdown is the exchange format; the blocks are what the
 * app stores and draws. Supported:
 *
 * - `#`, `##`, `###` headings; paragraphs (lines up to a blank line are joined); `- ` list items
 * - `**bold**`, `*italic*`, inline math `$...$`
 * - display math: `$$...$$` on one line, or `$$` lines around the formula
 * - questions:
 *   ```
 *   :::quiz
 *   What is the derivative of $x^2$?
 *   - [ ] $x$
 *   - [x] $2x$
 *   > Power rule.
 *   :::
 *   ```
 *   `[x]` marks a right option (several = multiple choice); `>` lines are the solution shown after checking. A question
 *   without options is answered in handwriting.
 *
 * Anything else is kept as paragraph text, never dropped. Block ids are `b1`, `b2`, ... in document order.
 */
object HandoutParser {
    fun parse(markdown: String, fallbackTitle: String = ""): FlowDoc {
        val lines = markdown.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val blocks = ArrayList<Block>()
        var n = 0
        fun id() = "b${++n}"
        val para = ArrayList<String>()
        fun flush() {
            if (para.isEmpty()) return
            blocks += Block.Paragraph(id(), inline(para.joinToString(" ")))
            para.clear()
        }
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            when {
                line.isEmpty() -> flush()
                line.startsWith(":::quiz") || line.startsWith("```quiz") -> {
                    flush()
                    val end = if (line.startsWith(":::")) ":::" else "```"
                    val body = ArrayList<String>()
                    i++
                    while (i < lines.size && lines[i].trim() != end) { body += lines[i]; i++ }
                    blocks += quiz(id(), body)
                }
                line.startsWith("$$") -> {
                    flush()
                    val rest = line.removePrefix("$$")
                    if (rest.endsWith("$$") && rest.length >= 2) {
                        blocks += Block.Formula(id(), rest.removeSuffix("$$").trim())
                    } else {
                        val src = ArrayList<String>()
                        if (rest.isNotBlank()) src += rest
                        i++
                        while (i < lines.size && !lines[i].trim().endsWith("$$")) { src += lines[i].trim(); i++ }
                        if (i < lines.size) lines[i].trim().removeSuffix("$$").takeIf { it.isNotBlank() }?.let { src += it }
                        blocks += Block.Formula(id(), src.joinToString(" ").trim())
                    }
                }
                HEADING.matches(line) -> {
                    flush()
                    val m = HEADING.find(line)!!
                    blocks += Block.Heading(id(), m.groupValues[1].length, inline(m.groupValues[2].trim()))
                }
                line.startsWith("- ") || line.startsWith("* ") -> {
                    flush()
                    blocks += Block.Paragraph(id(), inline(line.substring(2).trim()), bullet = true)
                }
                else -> para += line
            }
            i++
        }
        flush()
        val title = blocks.firstNotNullOfOrNull { b -> (b as? Block.Heading)?.takeIf { it.level == 1 }?.let { plain(it.text) } }
        return FlowDoc(title = title?.takeIf { it.isNotBlank() } ?: fallbackTitle, blocks = blocks)
    }

    private fun quiz(id: String, body: List<String>): Block.Quiz {
        val prompt = ArrayList<String>()
        val options = ArrayList<List<Inline>>()
        val answer = ArrayList<Int>()
        val solution = ArrayList<String>()
        for (raw in body) {
            val line = raw.trim()
            val opt = OPTION.find(line)
            when {
                line.isEmpty() -> Unit
                opt != null -> {
                    if (opt.groupValues[1].isNotBlank()) answer += options.size
                    options += inline(opt.groupValues[2].trim())
                }
                line.startsWith(">") -> solution += line.removePrefix(">").trim()
                options.isEmpty() -> prompt += line
                else -> solution += line          // text after the options belongs to the solution
            }
        }
        return Block.Quiz(id, inline(prompt.joinToString(" ")), options, answer, inline(solution.joinToString(" ")))
    }

    /** Splits [s] into text runs (bold / italic) and inline formulas. A `$` without a partner stays text. */
    fun inline(s: String): List<Inline> {
        val out = ArrayList<Inline>()
        val text = StringBuilder()
        var bold = false
        var italic = false
        fun flush() {
            if (text.isNotEmpty()) { out += Inline.Text(text.toString(), bold, italic); text.clear() }
        }
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c == '\\' && i + 1 < s.length && s[i + 1] in "$*\\" -> { text.append(s[i + 1]); i += 2 }
                c == '$' -> {
                    val end = closingDollar(s, i + 1)
                    if (end > i + 1) {
                        flush()
                        out += Inline.Math(s.substring(i + 1, end).trim())
                        i = end + 1
                    } else { text.append(c); i++ }
                }
                c == '*' && i + 1 < s.length && s[i + 1] == '*' && (bold || s.indexOf("**", i + 2) > 0) -> { flush(); bold = !bold; i += 2 }
                c == '*' && (italic || (i + 1 < s.length && !s[i + 1].isWhitespace() && s.indexOf('*', i + 1) > 0)) -> { flush(); italic = !italic; i++ }
                else -> { text.append(c); i++ }
            }
        }
        flush()
        return out
    }

    private fun closingDollar(s: String, from: Int): Int {
        var i = from
        while (i < s.length) {
            if (s[i] == '\\') { i += 2; continue }
            if (s[i] == '$') return i
            i++
        }
        return -1
    }

    /** The text of [runs] without markup (formulas as their source). */
    fun plain(runs: List<Inline>): String = runs.joinToString("") { when (it) { is Inline.Text -> it.text; is Inline.Math -> it.src } }

    private val HEADING = Regex("^(#{1,3})\\s+(.*)$")
    private val OPTION = Regex("^[-*]\\s*\\[([ xX]?)\\]\\s*(.*)$")
}
