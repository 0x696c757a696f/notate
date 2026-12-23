package app.notate.export.legacy

import android.content.Context
import app.notate.core.model.Clock
import app.notate.core.store.library.LibraryStore
import java.io.File

/**
 * Moves the old app's data into the new store when Notate Next replaces Notate in place (R7-1 calls this at startup).
 * Reads `filesDir/projects/` (local notes, folder tree kept) and `filesDir/webdocs/` (books). Runs once: the time is saved in
 * `kv["legacy_migrated"]`. Old data stays on disk; notes that fail are reported and left alone.
 */
class LegacyLocalMigrator(
    private val importer: LegacyImporter,
    private val library: () -> LibraryStore,
    private val clock: Clock,
) {
    /** True when there is nothing left to migrate (already done, or no old data exists). Blocking; call on IO. */
    suspend fun isDone(): Boolean = library().getKv(KV_DONE) != null

    /**
     * True when the old app left data in [filesDir] that has not been moved yet: the app shows the migration at startup.
     * A fresh install has neither folder and is marked done without a word.
     */
    suspend fun isNeeded(filesDir: File): Boolean {
        if (isDone()) return false
        if (File(filesDir, "projects").isDirectory || File(filesDir, "webdocs").isDirectory) return true
        library().putKv(KV_DONE, clock.now().toString())
        return false
    }

    /**
     * Returns null when the migration already ran; otherwise the report. A cancelled run is not marked done and resumes next
     * time. Also scans the folders the old app was given through the system picker (their permissions came over with the
     * app id); a folder that can no longer be read is skipped.
     */
    suspend fun migrate(ctx: Context, onProgress: (done: Int, total: Int, current: String) -> Unit = { _, _, _ -> }, stopRequested: () -> Boolean = { false }): ImportReport? {
        if (isDone()) return null
        val picked = ctx.contentResolver.persistedUriPermissions.filter { it.isReadPermission }.flatMap { p ->
            runCatching { LegacyScanner.scanTree(ctx, p.uri).notes }.getOrDefault(emptyList())
        }
        return migrate(ctx.filesDir, onProgress, stopRequested, picked)
    }

    suspend fun migrate(
        filesDir: File,
        onProgress: (done: Int, total: Int, current: String) -> Unit = { _, _, _ -> },
        stopRequested: () -> Boolean = { false },
        /** Notes found outside [filesDir] (project folders on shared storage). */
        extra: List<LegacyEntry> = emptyList(),
    ): ImportReport? {
        if (isDone()) return null
        val notes = File(filesDir, "projects").takeIf { it.isDirectory }?.let { LegacyScanner.scanDir(it).notes }.orEmpty() + extra
        val webs = File(filesDir, "webdocs").listFiles()?.filter { File(it, "meta.json").isFile }?.sortedBy { it.name }
            ?.map(::LegacyWebEntry).orEmpty()
        val report = importer.importAll(notes, webs, onProgress, stopRequested)
        if (!report.cancelled) library().putKv(KV_DONE, clock.now().toString())
        return report
    }

    companion object {
        const val KV_DONE = "legacy_migrated"
    }
}
