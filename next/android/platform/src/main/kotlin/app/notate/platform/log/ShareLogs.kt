package app.notate.platform.log

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import app.notate.platform.fs.AppPaths
import java.io.File

/** Hands logs and crash reports to other apps (mail, file manager) as a `text/plain` attachment through the app's FileProvider. */
object ShareLogs {
    /** FileProvider authority registered in the app manifest. */
    fun authority(context: Context): String = context.packageName + ".files"

    /** Merges the last days of logs into `exports/` and returns a chooser for them. */
    fun logsIntent(context: Context, paths: AppPaths, logger: AndroidLogger, subject: String): Intent =
        sendIntent(context, logger.exportLogs(out = File(paths.exportsDir, "notate-logs.txt")), subject)

    /** Merges [reports] (and the recent log lines) into `exports/` and returns a chooser for them. */
    fun crashIntent(context: Context, paths: AppPaths, logger: AndroidLogger, reports: List<File>, subject: String): Intent =
        sendIntent(context, CrashHandler.bundle(reports, File(paths.exportsDir, "notate-crash.txt")), subject)

    /**
     * Writes the latest crash reports (offered before or not) and the logs into one text file in the public Download folder,
     * for devices whose share sheet has no way to save a file. Returns where it is, for the user. Blocking; call on IO.
     */
    fun saveToDownloads(context: Context, paths: AppPaths, logger: AndroidLogger): String {
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd-HHmmss", java.util.Locale.US).format(java.util.Date())
        val name = "penvulo-report-$stamp.txt"
        val crashes = CrashHandler.recentReports(paths)
        val logs = logger.exportLogs(out = File(paths.exportsDir, "notate-logs.txt"))
        fun write(out: java.io.OutputStream) {
            for (f in crashes) {
                out.write("===== crash ${f.name} =====\n".toByteArray())
                f.inputStream().use { it.copyTo(out) }
                out.write("\n".toByteArray())
            }
            out.write("===== logs =====\n".toByteArray())
            logs.inputStream().use { it.copyTo(out) }
        }
        if (Build.VERSION.SDK_INT >= 29) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("Cannot create $name")
            (resolver.openOutputStream(uri) ?: error("Cannot write $name")).use(::write)
            return "${Environment.DIRECTORY_DOWNLOADS}/$name"
        }
        // Before Android 10 the public folder needs a permission; the app's own external folder does not.
        val dir = context.getExternalFilesDir(null) ?: error("No external storage")
        return File(dir, name).also { it.outputStream().use(::write) }.path
    }

    private fun sendIntent(context: Context, file: File, subject: String): Intent {
        val uri = FileProvider.getUriForFile(context, authority(context), file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, subject)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(send, subject).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
