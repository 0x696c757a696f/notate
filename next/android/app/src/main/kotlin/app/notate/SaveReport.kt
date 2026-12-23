package app.notate

import android.content.Context
import android.widget.Toast
import app.notate.platform.log.ShareLogs
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Saves crash reports and logs to the Download folder and says where they are. */
internal fun saveReport(context: Context) {
    val graph = NotateApp.graph
    val app = context.applicationContext
    graph.appScope.launch {
        val text = try {
            app.getString(R.string.report_saved, withContext(graph.dispatchers.io) { ShareLogs.saveToDownloads(app, graph.paths, graph.logger) })
        } catch (e: Exception) {
            graph.logger.e("SaveReport", "Saving the report failed", e)
            app.getString(R.string.export_failed)
        }
        withContext(graph.dispatchers.main) { Toast.makeText(app, text, Toast.LENGTH_LONG).show() }
    }
}
