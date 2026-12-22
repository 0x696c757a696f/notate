package app.notate.render.flow

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import app.notate.core.doc.flow.HandoutParser
import app.notate.core.geometry.Rect
import app.notate.core.model.Block
import app.notate.core.model.FlowState
import app.notate.core.model.Quizzes
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the sample handout with the real layout code and the real formula engine into `build/handout-preview.png`: a
 * picture of what a handout page looks like, and a check that formulas typeset and nothing throws on real text.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HandoutPreviewTest {
    @Test fun rendersTheSampleHandout() {
        runCatching { ru.noties.jlatexmath.JLatexMathAndroid.init(RuntimeEnvironment.getApplication()) }
        val md = javaClass.classLoader!!.getResourceAsStream("sample-handout.md")!!.readBytes().toString(Charsets.UTF_8)
        val doc = HandoutParser.parse(md)
        val formula = JLatexFormulaEngine.layout("\\omega_n = \\sqrt{k/m}", 13f)
        println("handout-preview: formula=" + formula?.let { "${it.widthPt}x${it.heightPt}" })
        val layout = FlowLayout.build(doc, WIDTH, JLatexFormulaEngine)
        val quizzes = doc.blocks.filterIsInstance<Block.Quiz>()
        // One question answered and checked, one with a selection, one untouched: the three looks a question has.
        val state = FlowState(
            mapOf(
                quizzes[0].id to Quizzes.check(quizzes[0], Quizzes.tapOption(quizzes[0], null, 1)),
                quizzes[1].id to Quizzes.tapOption(quizzes[1], null, 0),
            ),
        )
        val bitmap = Bitmap.createBitmap((WIDTH * SCALE).toInt(), (layout.heightPt * SCALE).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        canvas.scale(SCALE, SCALE)
        layout.draw(canvas, Rect(0f, 0f, WIDTH, layout.heightPt), state)
        val out = File("build/handout-preview.png").also { it.parentFile?.mkdirs() }
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertThat(layout.heightPt).isGreaterThan(400f)
        assertThat(formula).isNotNull()
    }

    private companion object {
        const val WIDTH = 595.28f
        const val SCALE = 2f
    }
}
