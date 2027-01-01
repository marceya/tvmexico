package mx.mexicogoldtv.app.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import mx.mexicogoldtv.app.data.CatalogFileStore
import mx.mexicogoldtv.app.data.M3uImporter
import mx.mexicogoldtv.app.data.SourceRegistry
import java.net.HttpURLConnection
import java.net.URL

class CatalogSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val store = CatalogFileStore(applicationContext)
        var success = 0
        for (source in SourceRegistry.sources.filter { it.enabled && it.kind == "tv" }) {
            try {
                val connection = (URL(source.url).openConnection() as HttpURLConnection).apply { connectTimeout = 15000; readTimeout = 30000; setRequestProperty("User-Agent", "MexicoGoldTV/1.0") }
                connection.useConnection { M3uImporter(applicationContext).import(source.id, source.kind, it) }
                success++
            } catch (_: Exception) { /* Keep last good snapshot; continue other sources. */ }
        }
        if (success > 0 || store.isReady()) store.markReady()
        store.statusFile().writeText("{\"lastSync\":${System.currentTimeMillis()},\"successfulSources\":$success}")
        return if (success > 0) Result.success() else Result.retry()
    }
    private inline fun HttpURLConnection.useConnection(block: (java.io.InputStream) -> Unit) { try { block(inputStream) } finally { disconnect() } }
}
