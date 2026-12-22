package app.notate.render.flow

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import app.notate.core.geometry.Rect
import app.notate.core.model.AssetId
import app.notate.core.model.Background
import app.notate.core.model.FlowDoc
import app.notate.core.model.FlowState
import app.notate.core.model.PageInfo
import app.notate.render.paper.BackgroundRenderer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Draws handout pages ([Background.Flow]) of one document: reads the blocks from the asset, lays them out once per page
 * width and paints them like any other page background, so tiles, thumbnails and exports all show the handout and ink goes
 * on top. [state] gives the reader's current answers. Any thread.
 */
class FlowBackground(
    private val assetFile: (AssetId) -> File?,
    private val state: () -> FlowState?,
    private val engine: FormulaEngine = JLatexFormulaEngine,
) : BackgroundRenderer {
    private val white = Paint().apply { color = Color.WHITE }
    private val layouts = HashMap<String, FlowLayout>()

    /** The layout of [page], or null when it is not a handout page or its blocks cannot be read. */
    fun layoutOf(page: PageInfo): FlowLayout? {
        val bg = page.background as? Background.Flow ?: return null
        val key = bg.asset.value + "@" + page.width
        synchronized(layouts) {
            layouts[key]?.let { return it }
            val doc = read(assetFile(bg.asset) ?: return null) ?: return null
            return FlowLayout.build(doc, page.width, engine).also { layouts[key] = it }
        }
    }

    override fun draw(canvas: Canvas, page: PageInfo, clipDoc: Rect) {
        val h = page.height ?: clipDoc.b
        val area = Rect(maxOf(clipDoc.l, 0f), maxOf(clipDoc.t, 0f), minOf(clipDoc.r, page.width), minOf(clipDoc.b, h))
        if (area.isEmpty) return
        canvas.drawRect(area.l, area.t, area.r, area.b, white)
        layoutOf(page)?.draw(canvas, area, state())
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true; classDiscriminator = "type" }

        fun read(file: File): FlowDoc? = runCatching { json.decodeFromString(FlowDoc.serializer(), file.readText()) }.getOrNull()

        fun write(doc: FlowDoc): String = json.encodeToString(FlowDoc.serializer(), doc)
    }
}
