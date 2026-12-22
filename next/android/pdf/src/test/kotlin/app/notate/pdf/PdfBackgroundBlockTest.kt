package app.notate.pdf

import android.graphics.Bitmap
import app.notate.core.doc.layout.Viewport
import app.notate.core.geometry.Rect
import app.notate.core.model.AssetId
import app.notate.core.model.Background
import app.notate.core.model.PageId
import app.notate.core.model.PageInfo
import app.notate.render.tile.BackgroundTileCache
import app.notate.render.tile.TileGeometry
import app.notate.render.tile.TileKey
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A PDF page is rasterized once per block of tiles, not once per tile (scrolling a PDF showed white tiles for seconds). */
@RunWith(RobolectricTestRunner::class)
class PdfBackgroundBlockTest {
    private class Call(val left: Float, val top: Float, val scale: Float, val w: Int, val h: Int)

    private val calls = ArrayList<Call>()
    private val cache = BackgroundTileCache()
    private val page = PageInfo(PageId(1), 1.0, 595f, 842f, Background.Pdf(AssetId("a"), 0), 0, 0)
    private val recorder = PdfRegionRasterizer { _, left, top, scale, out -> calls.add(Call(left, top, scale, out.width, out.height)) }
    private val background = PdfBackground({ null }, PdfDocumentCache(), Dispatchers.Unconfined, cache, recorder)

    private fun tile() = Bitmap.createBitmap(TileGeometry.TILE_PX, TileGeometry.TILE_PX, Bitmap.Config.ARGB_8888)

    /** What `TileRenderer` does for every tile it needs. */
    private fun request(key: TileKey) = runBlocking {
        if (cache.get(key) == null) tile().also { background.renderTile(key, page, it); cache.put(key, it) }
    }

    @Test fun aFitWidthPageIsRasterizedOnce() {
        val level = 2                                                  // 2 px per pt: an A4 page is 3 × 4 tiles
        val all = TileGeometry.cover(page.id, level, Rect(0f, 0f, 595f, 842f), Rect(0f, 0f, 595f, 842f))
        assertThat(all).hasSize(12)
        all.forEach(::request)
        assertThat(calls).hasSize(1)
        assertThat(cache.size).isEqualTo(12)
        val c = calls.single()
        assertThat(c.left).isEqualTo(0f)
        assertThat(c.top).isEqualTo(0f)
        assertThat(c.scale).isEqualTo(Viewport.scaleOf(level))
        assertThat(c.w).isEqualTo(1190)                               // the page, not the 4 × 4 tile grid around it
        assertThat(c.h).isEqualTo(1684)
    }

    @Test fun aZoomedPageIsRasterizedOncePerBlock() {
        val level = 4                                                  // 4 px per pt: 5 × 7 tiles, 2 × 2 blocks
        val bounds = Rect(0f, 0f, 595f, 842f)
        val all = TileGeometry.cover(page.id, level, bounds, bounds)
        assertThat(all).hasSize(35)
        all.forEach(::request)
        assertThat(calls).hasSize(4)
        assertThat(calls.maxOf { it.w }).isAtMost(TileGeometry.BLOCK_TILES * TileGeometry.TILE_PX)
        assertThat(calls.maxOf { it.h }).isAtMost(TileGeometry.BLOCK_TILES * TileGeometry.TILE_PX)
    }

    @Test fun aBlockKeepsTheTilesThatAreStillCached() {
        request(TileKey(page.id, 2, 1, 1))
        val kept = cache.get(TileKey(page.id, 2, 0, 0))
        assertThat(kept).isNotNull()
        // One tile fell out of the cache: the block is rendered again for it, the tiles still cached are not replaced.
        val lost = TileKey(page.id, 2, 2, 3)
        val rest = TileGeometry.cover(page.id, 2, Rect(0f, 0f, 595f, 842f), Rect(0f, 0f, 595f, 842f)).filter { it != lost }.map { it to cache.get(it)!! }
        cache.clear()
        rest.forEach { (k, b) -> cache.put(k, b) }
        request(lost)
        assertThat(calls).hasSize(2)
        assertThat(calls.last().w).isEqualTo(TileGeometry.TILE_PX)     // nothing else is missing: just that tile
        assertThat(cache.get(TileKey(page.id, 2, 0, 0))).isSameInstanceAs(kept)
    }

    @Test fun withoutACacheEveryTileIsRasterizedOnItsOwn() {
        val plain = PdfBackground({ null }, PdfDocumentCache(), Dispatchers.Unconfined, null, recorder)
        runBlocking { plain.renderTile(TileKey(page.id, 2, 1, 2), page, tile()) }
        val c = calls.single()
        assertThat(c.left).isEqualTo(256f)
        assertThat(c.top).isEqualTo(512f)
        assertThat(c.w).isEqualTo(TileGeometry.TILE_PX)
    }
}
