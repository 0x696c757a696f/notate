package app.notate.core.doc.tools

import app.notate.core.doc.select.SelectRig
import app.notate.core.ink.outline.Outlines
import app.notate.core.ink.shape.ShapeOutline
import app.notate.core.model.EraserMode
import app.notate.core.model.InkPoint
import app.notate.core.model.LassoMode
import app.notate.core.model.PenType
import app.notate.core.model.Shape
import app.notate.core.model.ShapeKind
import app.notate.core.model.Stroke
import app.notate.core.model.ToolKind
import app.notate.core.model.ToolPreset
import kotlin.random.Random
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * Hundreds of random gestures with every tool on one page, in any order, with undo and redo in between, and the geometry of
 * the result built as the renderer does. Nothing may throw. Seeds are fixed, so a failure repeats.
 */
class RandomToolUseTest {
    private val pens = PenType.entries.filter { it != PenType.HIGHLIGHTER && it != PenType.TAPE }

    private fun preset(r: Random): ToolPreset {
        val kind = ToolKind.entries.random(r)
        return ToolPreset(
            kind, pen = if (kind == ToolKind.TAPE) PenType.TAPE else pens.random(r), color = 0xFF000000.toInt(),
            widthPt = listOf(0.1f, 1f, 8f).random(r), shapeKind = ShapeKind.entries.random(r), straight = r.nextBoolean(),
            fillShapes = r.nextBoolean(), snapToGrid = r.nextBoolean(), polygonSides = 3 + r.nextInt(6), eraserRadiusDp = 6f,
            eraserMode = EraserMode.entries.random(r), lassoMode = LassoMode.entries.random(r),
        )
    }

    /** Taps, straight and closed strokes, scribbles and strokes that leave the page. */
    private fun path(r: Random, t0: Long): List<InkPoint> {
        val x = r.nextFloat() * 700f - 50f
        val y = r.nextFloat() * 900f - 50f
        val dx = r.nextFloat() * 400f - 200f
        val dy = if (r.nextInt(3) == 0) 0f else r.nextFloat() * 400f - 200f
        val n = listOf(1, 2, 12, 60).random(r)
        val form = r.nextInt(4)
        return (0 until n).map { i ->
            val f = if (n == 1) 0f else i / (n - 1f)
            val a = f * 2f * Math.PI.toFloat()
            val (px, py) = when (form) {
                0 -> x + dx * f to y + dy * f
                1 -> x + dx * kotlin.math.cos(a) to y + dy * kotlin.math.sin(a)
                2 -> x + (if (i % 2 == 0) 0f else dx) to y + f * 30f
                else -> x to y
            }
            ip(px, py, t0 + i * 6L, r.nextFloat())
        }
    }

    @Test fun nothingThrows() = runTest {
        for (seed in 1..20) {
            val r = Random(seed)
            val rig = SelectRig(this)
            var t = 0L
            repeat(150) { step ->
                val tool = preset(r)
                try {
                    val ctx = ToolContext(rig.editor, rig.p1, null, 1f + r.nextInt(4), rig.preview, ToolSettings(600L, 8f), rig.clock, selection = rig.controller)
                    val pts = path(r, t)
                    val s = ToolSessionFactory().create(tool, ctx)
                    s.begin(pts.first())
                    pts.drop(1).chunked(5).forEach { rig.clock.advance(30); s.move(it) }
                    if (r.nextBoolean()) { rig.clock.advance(700); (s as? PenSession)?.poll(); s.move(listOf(pts.last().copy(x = pts.last().x + 20f))) }
                    if (r.nextInt(8) == 0) s.cancel() else s.end(pts.last())
                    t = pts.last().tMs + 100
                    when (r.nextInt(6)) { 0 -> rig.editor.undo(); 1 -> rig.editor.redo(); 2 -> rig.controller.clear() }
                    rig.controller.refresh()
                    for (item in rig.items()) when (item) {
                        is Stroke -> Outlines.forPen(item.style.pen).outline(item.points, item.style)
                        is Shape -> ShapeOutline.of(item.kind, item.params, item.style.widthPt)
                        else -> Unit
                    }
                } catch (e: Throwable) {
                    throw AssertionError("seed $seed, step $step, tool $tool", e)
                }
            }
        }
    }
}
