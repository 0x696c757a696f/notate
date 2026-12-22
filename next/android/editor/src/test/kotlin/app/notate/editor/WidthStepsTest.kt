package app.notate.editor

import app.notate.editor.popup.SliderScale
import app.notate.editor.popup.WidthSteps
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WidthStepsTest {
    @Test fun penWidthsAreWholeStepsInRange() {
        assertThat(WidthSteps.snap(0.42f, false)).isEqualTo(0.4f)
        assertThat(WidthSteps.snap(0.43f, false)).isEqualTo(0.45f)
        assertThat(WidthSteps.snap(1.26f, false)).isEqualTo(1.3f)
        assertThat(WidthSteps.snap(0.01f, false)).isEqualTo(0.1f)
        assertThat(WidthSteps.snap(9f, false)).isEqualTo(3f)
        assertThat(WidthSteps.snap(5.3f, true)).isEqualTo(5.5f)
    }

    @Test fun theButtonsMoveOneStepAndStopAtTheEnds() {
        assertThat(WidthSteps.step(0.4f, 1, false)).isEqualTo(0.45f)
        assertThat(WidthSteps.step(0.4f, -1, false)).isEqualTo(0.35f)
        assertThat(WidthSteps.step(1f, -1, false)).isEqualTo(0.95f)
        assertThat(WidthSteps.step(1f, 1, false)).isEqualTo(1.1f)
        assertThat(WidthSteps.step(0.1f, -1, false)).isEqualTo(0.1f)
        assertThat(WidthSteps.step(3f, 1, false)).isEqualTo(3f)
        assertThat(WidthSteps.step(5f, 1, true)).isEqualTo(5.5f)
        // From the thinnest to the thickest and back, every value is reached once.
        var v = 0.1f
        var n = 0
        while (v < 3f) { v = WidthSteps.step(v, 1, false); n++ }
        assertThat(n).isEqualTo(18 + 20)
        while (v > 0.1f) { v = WidthSteps.step(v, -1, false); n-- }
        assertThat(n).isEqualTo(0)
    }

    @Test fun presetsAreValuesTheControlCanShow() {
        for (h in listOf(false, true)) for (p in WidthSteps.presets(h)) assertThat(WidthSteps.snap(p, h)).isEqualTo(p)
    }

    @Test fun labels() {
        assertThat(WidthSteps.text(0.4f)).isEqualTo("0.40 mm")
        assertThat(WidthSteps.short(0.4f)).isEqualTo("0.4")
        assertThat(WidthSteps.short(0.25f)).isEqualTo("0.25")
        assertThat(WidthSteps.short(5f)).isEqualTo("5")
    }

    @Test fun theSliderGivesThinWidthsMostOfTheTrack() {
        // 0.2 to 0.7 mm: a sixth of a straight track, about a quarter of the curved one, starting further from the end.
        val from = SliderScale.fraction(0.2f, 0.1f, 3f, 2f)
        val to = SliderScale.fraction(0.7f, 0.1f, 3f, 2f)
        assertThat(to - from).isGreaterThan(0.25f)
        assertThat(from).isGreaterThan(0.15f)
        for (f in listOf(0f, 0.3f, 0.5f, 1f)) {
            assertThat(SliderScale.fraction(SliderScale.value(f, 0.1f, 3f, 2f), 0.1f, 3f, 2f)).isWithin(1e-4f).of(f)
        }
        assertThat(SliderScale.value(0.5f, 0f, 1f, 1f)).isEqualTo(0.5f)
    }
}
