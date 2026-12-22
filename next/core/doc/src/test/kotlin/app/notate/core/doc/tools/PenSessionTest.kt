package app.notate.core.doc.tools

import app.notate.core.model.PenType
import app.notate.core.model.Layer
import app.notate.core.model.Stroke
import app.notate.core.model.ToolKind
import app.notate.core.model.ToolPreset
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test

class PenSessionTest {
    private val pen = ToolPreset(ToolKind.PEN, pen = PenType.BALLPOINT, color = 0xFF000000.toInt(), widthPt = 1f)

    @Test fun commitsOneSimplifiedStroke() = runTest {
        val r = ToolRig(this)
        val s = PenSession(pen, r.ctx)
        s.begin(ip(10f, 10f, 0))
        // 40 points on a straight line: simplification must collapse the interior.
        s.move((1..40).map { ip(10f + it * 2f, 10f, it * 5L) })
        s.end(ip(92f, 10f, 205))
        val stroke = r.items().single() as Stroke
        assertThat(stroke.points.size).isAtMost(5)
        assertThat(stroke.points.size).isAtLeast(2)
        assertThat(r.editor.history.canUndo.value).isTrue()
        assertThat(r.preview.shown.first()).isInstanceOf(Preview.LiveStroke::class.java)
        assertThat(r.preview.cleared).isEqualTo(1)
    }

    @Test fun cancelCommitsNothing() = runTest {
        val r = ToolRig(this)
        val s = PenSession(pen, r.ctx)
        s.begin(ip(1f, 1f)); s.move(listOf(ip(20f, 20f, 10))); s.cancel()
        assertThat(r.items()).isEmpty()
        assertThat(r.preview.cleared).isEqualTo(1)
    }

    @Test fun singleTapIsADot() = runTest {
        val r = ToolRig(this)
        val s = PenSession(pen, r.ctx)
        s.begin(ip(5f, 5f)); s.end(ip(5f, 5f, 10))
        assertThat((r.items().single() as Stroke).points.size).isEqualTo(1)
    }

    @Test fun straightHighlighterIsOneLevelSegment() = runTest {
        val r = ToolRig(this)
        val s = PenSession(ToolPreset(ToolKind.HIGHLIGHTER, color = 0x80FFE14D.toInt(), widthPt = 8f, straight = true), r.ctx)
        s.begin(ip(10f, 50f)); s.move(listOf(ip(60f, 56f, 10), ip(120f, 47f, 20))); s.end(ip(200f, 54f, 30))
        val st = r.items().single() as Stroke
        assertThat(st.points.size).isEqualTo(2)
        assertThat(st.points.xy.toList()).containsExactly(10f, 50f, 200f, 50f).inOrder()   // nearly level: made level
    }

    @Test fun pollingIsWantedOnlyWhileAHeldShapeCanStillAppear() = runTest {
        val r = ToolRig(this)
        val hold = app.notate.core.doc.tools.ToolContext(r.editor, r.p1, null, 1f, r.preview, r.ctx.settings.copy(holdShapeMs = 600L), r.clock)
        val s = PenSession(pen, hold)
        assertThat(s.wantsPolling).isFalse()                       // not started
        s.begin(ip(10f, 10f)); s.move(listOf(ip(40f, 10f, 10)))
        assertThat(s.wantsPolling).isTrue()
        s.end(ip(60f, 10f, 20))
        assertThat(s.wantsPolling).isFalse()
        val off = app.notate.core.doc.tools.ToolContext(r.editor, r.p1, null, 1f, r.preview, r.ctx.settings.copy(holdShapeMs = null), r.clock)
        val t = PenSession(pen, off)
        t.begin(ip(10f, 30f))
        assertThat(t.wantsPolling).isFalse()                       // hold-to-shape off: nothing to wait for
        t.cancel()
    }

    @Test fun highlighterGoesToHighlightLayer() = runTest {
        val r = ToolRig(this)
        val s = PenSession(ToolPreset(ToolKind.HIGHLIGHTER, color = 0x80FFE14D.toInt(), widthPt = 8f), r.ctx)
        s.begin(ip(1f, 1f)); s.move(listOf(ip(60f, 3f, 10))); s.end(ip(80f, 3f, 20))
        val st = r.items().single() as Stroke
        assertThat(st.layer).isEqualTo(Layer.HIGHLIGHT)
        assertThat(st.style.pen).isEqualTo(PenType.HIGHLIGHTER)
    }

    @Test fun aNewStrokeIsReportedAsAppendedUnlessSomethingCoversIt() = runTest {
        val r = ToolRig(this)
        val seen = ArrayList<app.notate.core.doc.editor.ContentChange>()
        val job = launch(kotlinx.coroutines.Dispatchers.Unconfined) { r.editor.changes.collect { seen.add(it) } }
        fun draw(preset: ToolPreset, y: Float) = PenSession(preset, r.ctx).run { begin(ip(10f, y)); move(listOf(ip(60f, y, 10))); end(ip(90f, y, 20)) }
        draw(pen, 50f)
        assertThat(seen.last().appended!!.single()).isEqualTo(r.items().single())      // plain pen stroke: nothing above it
        val hl = ToolPreset(ToolKind.HIGHLIGHTER, color = 0x80FFE14D.toInt(), widthPt = 8f)
        draw(hl, 50f)
        assertThat(seen.last().appended).isNull()                                      // highlighter goes under the ink it crosses
        draw(hl, 300f)
        assertThat(seen.last().appended).isNotNull()                                   // highlighter on empty paper
        r.editor.undo()
        assertThat(seen.last().appended).isNull()                                      // a removal is never an append
        job.cancel()
    }
}
