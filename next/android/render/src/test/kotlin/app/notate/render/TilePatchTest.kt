package app.notate.render

import android.graphics.Bitmap
import android.graphics.Canvas
import app.notate.core.doc.content.PageContent
import app.notate.core.geometry.Rect
import app.notate.core.model.Background
import app.notate.core.model.InkStyle
import app.notate.core.model.Item
import app.notate.core.model.ItemBounds
import app.notate.core.model.ItemId
import app.notate.core.model.PageId
import app.notate.core.model.PageInfo
import app.notate.core.model.PenType
import app.notate.core.model.Stroke
import app.notate.core.model.StrokePoints
import app.notate.render.ink.GeometryCache
import app.notate.render.ink.InkRenderer
import app.notate.render.paper.BackgroundRenderer
import app.notate.render.paper.BackgroundRendererSet
import app.notate.render.tile.TileGeometry
import app.notate.render.tile.TileKey
import app.notate.render.tile.TileRenderer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Random

/**
 * A patched tile (old picture plus the new stroke) must be pixel for pixel what a full render gives, drawn with the real
 * rasterizer. Also prints what each costs on a tile full of handwriting (no timing assertions: CI is noisy).
 */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TilePatchTest {
    private object NoPaper : BackgroundRenderer {
        override fun draw(canvas: Canvas, page: PageInfo, clipDoc: Rect) {}
    }

    private val page = PageInfo(PageId(1), 1.0, 595f, 842f, Background.None, 0, 0)
    private val key = TileKey(page.id, 2, 1, 1)     // level 2 = 2×: a 256 pt square of the page
    private fun renderer() = TileRenderer(BackgroundRendererSet(NoPaper), InkRenderer(GeometryCache()))
    private fun bitmap() = Bitmap.createBitmap(TileGeometry.TILE_PX, TileGeometry.TILE_PX, Bitmap.Config.ARGB_8888)

    /** Glyph-sized pen strokes (about 7 pt, 12 points) scattered over the tile's part of the page. */
    private fun handwriting(n: Int, firstId: Long = 1): List<Item> {
        val r = TileGeometry.rectOf(key)
        val rnd = Random(11 + firstId)
        return (0 until n).map { i ->
            val ox = r.l + rnd.nextFloat() * (r.r - r.l - 8f)
            val oy = r.t + rnd.nextFloat() * (r.b - r.t - 8f)
            val pts = StrokePoints(FloatArray(24) { k -> (if (k % 2 == 0) ox else oy) + rnd.nextFloat() * 7f }, FloatArray(12) { 0.3f + rnd.nextFloat() * 0.6f }, null)
            val style = InkStyle(if (i % 3 == 0) PenType.FOUNTAIN else PenType.BALLPOINT, 0xFF000000.toInt(), 1.1f)
            Stroke(ItemId(firstId + i), firstId + i, style, pts, ItemBounds.strokeBounds(pts, style))
        }
    }

    private fun pixels(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }

    @Test fun patchedTileEqualsAFullRender() = runBlocking {
        val old = handwriting(300)
        val added = handwriting(3, firstId = 10_000)
        val before = PageContent.of(page.id, old, 1L)
        val after = before.with(emptyList(), added, 2L)
        assertThat(after.isOnTop(added)).isTrue()
        val r = renderer()
        val base = bitmap().also { r.render(key, page, before, it) }
        val full = bitmap().also { r.render(key, page, after, it) }
        val patched = bitmap().also { r.patch(key, page, after, base, added, it) }
        assertThat(pixels(patched)).isEqualTo(pixels(full))
        assertThat(pixels(patched)).isNotEqualTo(pixels(base))
    }

    @Test fun report() = runBlocking {
        for (n in intArrayOf(100, 500, 2000)) {
            val old = handwriting(n)
            val added = handwriting(1, firstId = 100_000)
            val before = PageContent.of(page.id, old, 1L)
            val after = before.with(emptyList(), added, 2L)
            val r = renderer()
            val base = bitmap().also { r.render(key, page, before, it) }
            val out = bitmap()
            fun best(block: suspend () -> Unit): Double = (1..7).minOf { val t = System.nanoTime(); runBlocking { block() }; (System.nanoTime() - t) / 1e6 }
            val full = best { r.render(key, page, after, out) }
            val patch = best { r.patch(key, page, after, base, added, out) }
            println("TilePatch: tile with $n strokes, one stroke added: full render %.2f ms, patch %.3f ms, ×%.0f".format(full, patch, full / patch))
        }
    }
}
