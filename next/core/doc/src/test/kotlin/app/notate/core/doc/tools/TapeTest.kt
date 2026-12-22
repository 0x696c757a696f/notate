package app.notate.core.doc.tools

import app.notate.core.doc.settings.Settings
import app.notate.core.model.Layer
import app.notate.core.model.PenType
import app.notate.core.model.Stroke
import app.notate.core.model.ToolKind
import app.notate.core.testing.InMemoryKeyValueStore
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class TapeTest {
    private fun tapePreset() = ToolController(Settings(InMemoryKeyValueStore())).also { it.select(ToolKind.TAPE) }.state.value.preset()

    @Test fun tapeIsAStraightBandAboveTheInk() = runTest {
        val r = ToolRig(this)
        val s = ToolSessionFactory().create(tapePreset(), r.ctx)
        s.begin(ip(20f, 100f)); s.move(listOf(ip(80f, 104f, 10))); s.end(ip(220f, 97f, 20))
        val tape = r.items().single() as Stroke
        assertThat(tape.style.pen).isEqualTo(PenType.TAPE)
        assertThat(tape.layer).isEqualTo(Layer.OVERLAY)
        assertThat(tape.points.xy.toList()).containsExactly(20f, 100f, 220f, 100f).inOrder()
    }

    @Test fun aTapFindsTheTapeUnderItAndNothingElse() = runTest {
        val r = ToolRig(this)
        val f = ToolSessionFactory()
        f.create(tapePreset(), r.ctx).let { it.begin(ip(20f, 100f)); it.end(ip(220f, 100f, 20)) }
        val pen = app.notate.core.model.ToolPreset(ToolKind.PEN, pen = PenType.BALLPOINT, color = 0xFF000000.toInt(), widthPt = 1f)
        f.create(pen, r.ctx).let { it.begin(ip(20f, 300f)); it.end(ip(220f, 300f, 20)) }
        val items = r.items()
        val half = (items.first { (it as Stroke).style.pen == PenType.TAPE } as Stroke).style.widthPt / 2f
        assertThat(TapeHit.at(items, 120f, 100f + half - 1f)?.style?.pen).isEqualTo(PenType.TAPE)
        assertThat(TapeHit.at(items, 120f, 100f + half + 3f)).isNull()           // beside the band
        assertThat(TapeHit.at(items, 120f, 100f + half + 3f, slopPt = 5f)).isNotNull()
        assertThat(TapeHit.at(items, 240f, 100f)).isNull()                        // past its end
        assertThat(TapeHit.at(items, 120f, 300f)).isNull()                        // a pen stroke is not a tape
    }
}
