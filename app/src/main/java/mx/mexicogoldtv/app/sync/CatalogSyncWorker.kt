package mx.mexicogoldtv.app.sync

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import mx.mexicogoldtv.app.data.CatalogItemEntity
import mx.mexicogoldtv.app.data.CatalogRepository
import mx.mexicogoldtv.app.data.AccountRepository
import mx.mexicogoldtv.app.data.CredentialVault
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
                // A failed import never replaces the last active generation.
            }
        }

        val accounts = AccountRepository(applicationContext).accounts()
        for (account in accounts.filter { it.type == "xtream_m3u_plus" }) {
            try {
                val password = CredentialVault.decrypt(account.passwordEncrypted)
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
                    if (result.success) successful.add(account.accountId)
                } finally {
                    connection.disconnect()
                }
            } catch (_: Exception) {
                // Account credentials and last successful catalog remain stored locally.
            }
        }

        return if (successful.isNotEmpty() || repository.isReady()) Result.success() else Result.retry()
    }

    private fun stableId(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.trim().toByteArray()).joinToString("") { "%02x".format(it) }
}
