package mx.mexicogoldtv.app.sync

import android.content.Context
import android.net.Uri
import com.google.gson.stream.JsonReader
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.gson.JsonParser
import mx.mexicogoldtv.app.data.AccountRepository
import mx.mexicogoldtv.app.data.CatalogItemEntity
import mx.mexicogoldtv.app.data.CatalogRepository
import mx.mexicogoldtv.app.data.CredentialVault
import mx.mexicogoldtv.app.data.SourceRegistry
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class CatalogSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repository = CatalogRepository(applicationContext)
        val successful = mutableSetOf<String>()
        suspend fun report(percent: Int, message: String) {
            setProgress(androidx.work.workDataOf("progress" to percent, "message" to message))
        }
        report(2, "Preparando el catálogo")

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

        val sources = SourceRegistry.sources.filter { it.enabled && it.kind in setOf("tv", "radio") }
        for ((index, source) in sources.withIndex()) {
            report(5 + (index * 45 / sources.size.coerceAtLeast(1)), when (source.kind) { "radio" -> "Organizando estaciones de radio"; else -> "Cargando canales de televisión" })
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
                } finally { connection.disconnect() }
            } catch (_: Exception) {
                // Keep the last active source generation on network or parse errors.
            }
        }

        val accounts = AccountRepository(applicationContext).accounts()
        for ((accountIndex, account) in accounts.withIndex()) {
            report(55 + (accountIndex * 35 / accounts.size.coerceAtLeast(1)), "Cargando la cuenta ${account.name}")
            if (account.type == "m3u") {
                try {
                    val connection = (URL(account.serverUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 20000; readTimeout = 90000
                        setRequestProperty("User-Agent", "MexicoGoldTV/1.0")
                    }
                    try {
                        val result = repository.importM3u(account.accountId, "tv", connection.inputStream)
                        if (result.success) successful.add(account.accountId)
                    } finally { connection.disconnect() }
                } catch (_: Exception) { }
                continue
            }
            if (account.type !in setOf("xtream", "xtream_m3u_plus")) continue
            try {
                val password = CredentialVault.decrypt(account.passwordEncrypted)
                var accountImported = false
                val actions = listOf(
                    Triple("tv", "get_live_categories", "get_live_streams"),
                    Triple("movies", "get_vod_categories", "get_vod_streams"),
                    Triple("series", "get_series_categories", "get_series")
                )
                for ((kind, categoriesAction, streamsAction) in actions) {
                    try {
                        val categories = fetchCategoryMap(account.serverUrl, account.username, password, categoriesAction)
                        val connection = openXtream(account.serverUrl, account.username, password, streamsAction)
                        try {
                            val result = repository.importXtreamArray(
                                account.accountId + ":" + kind, kind, connection.inputStream, categories
                            )
                            if (result.success) accountImported = true
                        } finally { connection.disconnect() }
                    } catch (_: Exception) {
                        // A failed content type does not erase the previous successful type.
                    }
                }

                // Fallback: some providers expose only the supplied get.php M3U endpoint.
                if (!accountImported) {
                    val playlist = Uri.parse(account.serverUrl).buildUpon()
                        .appendPath("get.php")
                        .appendQueryParameter("username", account.username)
                        .appendQueryParameter("password", password)
                        .appendQueryParameter("type", "m3u_plus")
                        .appendQueryParameter("output", "ts")
                        .build()
                    val connection = (URL(playlist.toString()).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 20000
                        readTimeout = 90000
                        setRequestProperty("User-Agent", "VLC/3.0.20")
                    }
                    try {
                        val result = repository.importM3u(account.accountId, "tv", connection.inputStream)
                        if (result.success) accountImported = true
                    } finally { connection.disconnect() }
                }
                if (accountImported) successful.add(account.accountId)
            } catch (_: Exception) {
                // Credentials remain encrypted and the last successful account catalog is preserved.
            }
        }

        report(100, "Catálogo listo")
        return if (successful.isNotEmpty() || repository.isReady()) Result.success() else Result.retry()
    }

    private fun openXtream(server: String, username: String, password: String, action: String): HttpURLConnection {
        val uri = Uri.parse(server).buildUpon()
            .appendPath("player_api.php")
            .appendQueryParameter("username", username)
            .appendQueryParameter("password", password)
            .appendQueryParameter("action", action)
            .build()
        return (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 90000
            setRequestProperty("User-Agent", "VLC/3.0.20")
        }
    }

    private fun fetchCategoryMap(server: String, username: String, password: String, action: String): Map<String, String> {
        val connection = openXtream(server, username, password, action)
        try {
            val result = LinkedHashMap<String, String>()
            val reader = JsonReader(InputStreamReader(connection.inputStream, Charsets.UTF_8))
            reader.isLenient = true
            reader.beginArray()
            while (reader.hasNext()) {
                val item = JsonParser.parseReader(reader).asJsonObject
                val id = item.get("category_id")?.asString.orEmpty()
                val name = item.get("category_name")?.asString.orEmpty()
                if (id.isNotBlank() && name.isNotBlank()) result[id] = name
            }
            reader.endArray()
            reader.close()
            return result
        } finally { connection.disconnect() }
    }

    private fun stableId(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.trim().toByteArray()).joinToString("") { "%02x".format(it) }
}
