package mx.mexicogoldtv.app.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import mx.mexicogoldtv.app.data.CatalogItemEntity
import mx.mexicogoldtv.app.data.CatalogRepository
import mx.mexicogoldtv.app.data.SourceRegistry
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class CatalogSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repository = CatalogRepository(applicationContext)
        val successful = mutableSetOf<String>()

        repository.upsertSpecial(CatalogItemEntity(
            "radio-cuautla-web", "special", stableId("https://stream9.mexiserver.com/8332/stream"),
            "Radio Cuautla Web", "https://stream9.mexiserver.com/8332/stream", "radio",
            "MX", "Español", "Regional Mexicano", "Morelos", "Cuautla", isSpecial = true
        ))
        repository.upsertSpecial(CatalogItemEntity(
            "maussan-tv", "special", stableId("https://maussantelevision.com/tv-en-vivo/"),
            "Maussan Televisión", "https://maussantelevision.com/tv-en-vivo/", "tv-external",
            "MX", "Español", "Ciencia y Educación", isSpecial = true
        ))

        for (source in SourceRegistry.sources.filter { it.enabled && it.kind in setOf("tv", "radio") }) {
            try {
                val connection = (URL(source.url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 45000
                    setRequestProperty("User-Agent", "MexicoGoldTV/1.0")
                }
                try {
                    val result = if (source.id == "radio-browser-mx") {
                        repository.importRadioBrowserMexico(connection.inputStream)
                    } else {
                        repository.importM3u(source.id, source.kind, connection.inputStream)
                    }
                    if (result.success) successful.add(source.id)
                } finally {
                    connection.disconnect()
                }
            } catch (_: Exception) {
                // Failed imports never replace the last active generation.
            }
        }
        return if (successful.isNotEmpty() || repository.isReady()) Result.success() else Result.retry()
    }

    private fun stableId(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.trim().toByteArray()).joinToString("") { "%02x".format(it) }
}
