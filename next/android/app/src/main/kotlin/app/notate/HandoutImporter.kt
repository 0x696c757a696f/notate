package app.notate

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import app.notate.core.doc.flow.HandoutParser
import app.notate.core.model.AssetId
import app.notate.core.model.Background
import app.notate.core.model.Clock
import app.notate.core.model.DocId
import app.notate.core.model.DocKind
import app.notate.core.model.DocumentMeta
import app.notate.core.model.PageId
import app.notate.core.model.PageInfo
import app.notate.core.model.PageSize
import app.notate.core.model.edit.Edit
import app.notate.core.model.log.Logger
import app.notate.core.store.AssetKind
import app.notate.core.store.DocStoreFactory
import app.notate.core.store.library.DocumentEntry
import app.notate.core.store.library.LibraryStore
import app.notate.render.flow.FlowBackground
import app.notate.render.flow.FlowLayout
import app.notate.render.flow.FormulaEngine
import app.notate.render.flow.JLatexFormulaEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Random

/**
 * Imports a handout written as Markdown (text, `$formulas$`, `:::quiz` questions; see [HandoutParser]) as a notebook with
 * one long page whose background is the laid-out handout ([Background.Flow]). The page is as wide as A4 and as tall as the
 * content, so every notebook tool works on it. Runs on [io].
 */
class HandoutImporter(
    private val context: Context,
    private val stagingRoot: File,
    private val docDir: (DocId) -> File,
    private val docs: DocStoreFactory,
    libraryProvider: () -> LibraryStore,
    private val clock: Clock,
    private val io: CoroutineDispatcher,
    private val logger: Logger,
    private val engine: FormulaEngine = JLatexFormulaEngine,
    private val random: Random = Random(),
) {
    private val library: LibraryStore by lazy(libraryProvider)

    /** Imports the Markdown file at [uri]. Throws when it cannot be read or is larger than [MAX_BYTES]. */
    suspend fun importUri(uri: Uri): DocId = withContext(io) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw java.io.IOException("Cannot open $uri")
        if (bytes.size > MAX_BYTES) throw java.io.IOException("Handout too large")
        val name = displayName(uri)?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: "Handout"
        importText(String(bytes, Charsets.UTF_8), name)
    }

    /** Imports handout [markdown]; [fallbackTitle] is used when it has no `#` heading. */
    suspend fun importText(markdown: String, fallbackTitle: String): DocId = withContext(io) {
        val doc = HandoutParser.parse(markdown, fallbackTitle)
        val width = PageSize.A4.widthPt
        val height = FlowLayout.build(doc, width, engine).heightPt.coerceAtLeast(PageSize.A4.heightPt ?: 0f)
        val id = DocId.new(clock, random)
        val dir = docDir(id)
        val staged = File(stagingRoot, "handout-${java.lang.Long.toHexString(random.nextLong())}.json")
        try {
            staged.parentFile?.mkdirs()
            staged.writeText(FlowBackground.write(doc))
            val now = clock.now()
            val title = doc.title.ifBlank { fallbackTitle }
            val meta = DocumentMeta(id, title, DocKind.NOTEBOOK, createdAt = now, modifiedAt = now)
            // As for PDFs: the asset id is known only once the file is stored, so the page starts with a placeholder.
            val page = PageInfo(PageId(1), 1.0, width, height, Background.Flow(AssetId("")), inkRev = 0, modifiedAt = now)
            val store = docs.create(dir, meta, listOf(page))
            try {
                val asset = store.putAsset(AssetKind.FLOW, "application/json", staged, "json")
                store.write(listOf(Edit.SetPage(page, page.copy(background = Background.Flow(asset)))))
            } finally {
                store.close()
            }
            library.upsert(DocumentEntry(id, title, DocKind.NOTEBOOK, null, now, now, null, pageCount = 1, coverRev = 0, pinned = false, trashed = null, tagIds = emptySet()))
            logger.i(TAG, "Imported handout '$title' as ${id.value} (${doc.blocks.size} blocks)")
            id
        } catch (t: Throwable) {
            dir.deleteRecursively()
            throw t
        } finally {
            staged.delete()
        }
    }

    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment

    companion object {
        private const val TAG = "HandoutImporter"
        const val MAX_BYTES = 2 * 1024 * 1024
    }
}
