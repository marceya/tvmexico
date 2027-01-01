package mx.mexicogoldtv.app.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.gson.Gson
import mx.mexicogoldtv.app.data.CatalogFileStore
import mx.mexicogoldtv.app.data.CatalogItem
import mx.mexicogoldtv.app.data.M3uImporter
import mx.mexicogoldtv.app.data.RadioBrowserImporter
import mx.mexicogoldtv.app.data.SourceRegistry
import java.net.HttpURLConnection
import java.net.URL

class CatalogSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val store = CatalogFileStore(applicationContext)
        val radioImporter = RadioBrowserImporter(applicationContext)
        val gson = Gson()
        val successful = mutableSetOf<String>()

        // Preserve the two user-requested special stations as independent records.
        radioImporter.writeSpecial("radio-cuautla-web", CatalogItem(
            id = store.stableId("https://stream9.mexiserver.com/8332/stream"),
            title = "Radio Cuautla Web",
            url = "https://stream9.mexiserver.com/8332/stream",
            kind = "radio", countryCode = "MX", language = "Español",
            category = "Regional Mexicano", region = "Morelos", city = "Cuautla",
            sourceId = "radio-cuautla-web", isSpecial = true
        ))
        radioImporter.writeSpecial("maussan-tv", CatalogItem(
            id = store.stableId("https://maussantelevision.com/tv-en-vivo/"),
            title = "Maussan Televisión",
            url = "https://maussantelevision.com/tv-en-vivo/",
            kind = "tv-external", countryCode = "MX", language = "Español",
            category = "Ciencia y Educación", sourceId = "maussan-tv", isSpecial = true
        ))

        for (source in SourceRegistry.sources.filter { it.enabled && it.kind in setOf("tv", "radio") }) {
            try {
                val connection = (URL(source.url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 45000
                    setRequestProperty("User-Agent", "MexicoGoldTV/1.0")
                }
                connection.useConnection { input ->
                    if (source.id == "radio-browser-mx") radioImporter.importMexico(input)
                    else M3uImporter(applicationContext).import(source.id, source.kind, input)
                }
                successful.add(source.id)
            } catch (_: Exception) {
                // Keep the previous good snapshot and continue with the remaining sources.
            }
        }

        val coreTvReady = "iptvorg-mx" in successful || store.snapshotFile("iptvorg-mx").exists()
        val coreRadioReady = "radio-browser-mx" in successful || store.snapshotFile("radio-browser-mx").exists()
        if (coreTvReady && coreRadioReady) store.markReady()
        store.statusFile().writeText(gson.toJson(mapOf(
            "lastSync" to System.currentTimeMillis(),
            "successfulSources" to successful.toList(),
            "catalogReady" to store.isReady()
        )))
        return if (successful.isNotEmpty() || store.isReady()) Result.success() else Result.retry()
    }

    private inline fun HttpURLConnection.useConnection(block: (java.io.InputStream) -> Unit) {
        try { block(inputStream) } finally { disconnect() }
    }
}
