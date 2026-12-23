package app.notate.core.doc

import app.notate.core.doc.tools.PartialEraserSession
import app.notate.core.doc.tools.PenSession
import app.notate.core.doc.tools.Preview
import app.notate.core.doc.tools.PreviewSink
import app.notate.core.doc.tools.StrokeEraserSession
import app.notate.core.doc.tools.ToolContext
import app.notate.core.doc.tools.ToolRig
import app.notate.core.doc.tools.ip
import app.notate.core.geometry.Rect
import app.notate.core.model.Item
import app.notate.core.model.PenType
import app.notate.core.model.ToolKind
import app.notate.core.model.ToolPreset
import app.notate.core.model.edit.Edit
import app.notate.core.testing.stroke
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin

/**
 * Timings of the paths that run per pen sample, per eraser sample and per committed stroke, on a densely written A4 page.
 * Prints only; no timing assertions (CI is noisy). Run: `../gradlew -p core :doc:test --tests '*HotPathBenchmark*' -i`.
 */
class HotPathBenchmark {
    private object NoPreview : PreviewSink {
        override fun show(p: Preview) {}
        override fun clear() {}
    }

    /** [n] glyph-sized strokes (about 6 pt, 12 points each) written in rows over an A4 page (595 × 842 pt). */
    private fun densePage(n: Int): List<Item> {
        val rnd = Random(7)
        val perRow = 80
        return (0 until n).map { i ->
            val ox = 30f + (i % perRow) * 6.7f
            val oy = 30f + (i / perRow) * (780f / (n / perRow + 1))
            stroke(i + 1L, points = FloatArray(24) { k -> (if (k % 2 == 0) ox else oy) + rnd.nextFloat() * 6f })
        }
    }

    private fun ms(block: () -> Unit): Double {
        val t = System.nanoTime(); block(); return (System.nanoTime() - t) / 1e6
    }

    private fun bestOf(times: Int, block: () -> Unit): Double = (1..times).minOf { ms(block) }

    @Test fun report() = runTest {
        val pen = ToolPreset(ToolKind.PEN, pen = PenType.BALLPOINT, color = 0xFF000000.toInt(), widthPt = 1f)
        val eraser = ToolPreset(ToolKind.ERASER)
        for (n in intArrayOf(1_000, 5_000, 20_000)) {
            val r = ToolRig(this, densePage(n), holdMs = null)
            val ctx = ToolContext(r.editor, r.p1, null, 1f, NoPreview, r.ctx.settings, r.clock)
            val content = r.editor.content(r.p1)!!

            // One long pen stroke (a spiral, 240 samples/s for [secs] s), one move() per sample like the digitizer delivers.
            fun penStroke(samples: Int) = ms {
                val s = PenSession(pen, ctx)
                s.begin(ip(300f, 400f))
                for (i in 1..samples) {
                    val a = i * 0.05f; val rad = 5f + i * 0.05f
                    s.move(listOf(ip(300f + rad * cos(a), 400f + rad * sin(a), i * 4L)))
                }
                s.cancel()
            }
            penStroke(500)
            val pen240 = (1..5).minOf { penStroke(240) }
            val pen2400 = (1..5).minOf { penStroke(2400) }

            // Eraser dragged across the page diagonally in 300 samples; cancelled so the page is unchanged between runs.
            fun sweep(make: () -> app.notate.core.doc.tools.ToolSession) = bestOf(5) {
                val s = make()
                s.begin(ip(30f, 30f))
                for (i in 1..300) s.move(listOf(ip(30f + i * 1.8f, 30f + i * 2.6f, i * 4L)))
                s.cancel()
            }
            val strokeErase = sweep { StrokeEraserSession(eraser, ctx) }
            val partErase = sweep { PartialEraserSession(eraser, ctx) }

            // What a tile render asks for: a 128 pt square, 200 of them.
            val query = bestOf(5) { for (i in 0 until 200) content.query(Rect(i % 4 * 128f, i % 6 * 128f, i % 4 * 128f + 128f, i % 6 * 128f + 128f)) }

            // Commit one more stroke to the full page (model only; the store is the fake).
            var id = 1_000_000L
            val commit = bestOf(20) { r.editor.apply(Edit.Items(r.p1, emptyList(), listOf(stroke(id++, points = FloatArray(24) { 300f + it })))) }

            println(
                "HotPath n=$n: pen 240 samples %.2f ms, pen 2400 samples %.2f ms, stroke-erase sweep %.2f ms, partial-erase sweep %.2f ms, 200 tile queries %.2f ms, commit %.3f ms"
                    .format(pen240, pen2400, strokeErase, partErase, query, commit),
            )
        }
    }
}
