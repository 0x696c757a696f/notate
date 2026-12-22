package app.notate.web

import app.notate.web.pane.WebTimers
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A web page nobody can see must not keep running (battery). */
@RunWith(RobolectricTestRunner::class)
class WebPanePowerTest {
    private fun frozen(h: WebPaneHarness) = h.pane.debugLines().any { "frozen=pane:true" in it }

    @Test fun aPaneThatLeftTheScreenIsFrozenAndWakesWhenItReturns() = runBlocking {
        val h = WebPaneHarness()
        val pane = h.open()
        assertThat(frozen(h)).isFalse()             // still loading: live

        pane.onShownChanged(false)
        assertThat(frozen(h)).isTrue()
        assertThat(WebTimers.isPaused).isTrue()     // the only web pane: the process-wide timers stop too

        pane.onShownChanged(true)
        assertThat(frozen(h)).isFalse()
        assertThat(WebTimers.isPaused).isFalse()
        h.close()
    }

    @Test fun releasingAHiddenPaneResumesTheTimers() = runBlocking {
        val h = WebPaneHarness()
        h.open().onShownChanged(false)
        assertThat(WebTimers.isPaused).isTrue()
        h.close()
        assertThat(WebTimers.isPaused).isFalse()
    }
}
