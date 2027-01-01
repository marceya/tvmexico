package mx.mexicogoldtv.app.data

import android.content.Context
import android.net.Uri
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID

class AccountRepository(context: Context) {
    private val dao = GoldDatabase.get(context).catalogDao()

    suspend fun ensureBundledSuperLatino(): String {
        val playlistUrl = BUNDLED_SUPER_LATINO_URL
        val accountId = accountIdFor(playlistUrl)
        if (dao.allAccounts().none { it.accountId == accountId }) saveSuperLatino(playlistUrl)
        return accountId
    }

    suspend fun addSuperLatino(playlistUrl: String): String = saveSuperLatino(playlistUrl)

    suspend fun addM3u(name: String, playlistUrl: String): String {
        val uri = Uri.parse(playlistUrl.trim())
        require(uri.scheme == "http" || uri.scheme == "https") { "La dirección debe iniciar con http:// o https://" }
        require(!uri.host.isNullOrBlank()) { "Escribe una dirección M3U válida." }
        val id = "account-" + hash(playlistUrl.trim()).take(32)
        dao.saveAccount(AccountEntity(id, name.trim().ifBlank { "Mi lista M3U" }, "m3u", serverUrl = playlistUrl.trim()))
        return id
    }

    suspend fun addXtream(name: String, serverUrl: String, username: String, password: String, plus: Boolean): String {
        val server = serverUrl.trim().trimEnd('/')
        val uri = Uri.parse(server)
        require(uri.scheme == "http" || uri.scheme == "https") { "El servidor debe iniciar con http:// o https://" }
        require(!uri.host.isNullOrBlank() && username.isNotBlank() && password.isNotBlank()) { "Completa servidor, usuario y contraseña." }
        val id = "account-" + hash("$server|$username").take(32)
        dao.saveAccount(AccountEntity(id, name.trim().ifBlank { "Mi cuenta" }, if (plus) "xtream_m3u_plus" else "xtream", server, username.trim(), CredentialVault.encrypt(password)))
        return id
    }

    private suspend fun saveSuperLatino(playlistUrl: String): String {
        val uri = Uri.parse(playlistUrl.trim())
        require(uri.scheme == "http" || uri.scheme == "https") { "La dirección debe iniciar con http:// o https://" }
        require(uri.path?.endsWith("/get.php", true) == true) { "La dirección no corresponde a una lista Xtream get.php" }
        val username = uri.getQueryParameter("username").orEmpty()
        val password = uri.getQueryParameter("password").orEmpty()
        require(username.isNotBlank() && password.isNotBlank()) { "Falta usuario o contraseña en la dirección" }
        val server = Uri.Builder().scheme(uri.scheme).encodedAuthority(uri.encodedAuthority).build().toString()
        val accountId = "super-latino-" + UUID.nameUUIDFromBytes((server + username).toByteArray()).toString()
        dao.saveAccount(AccountEntity(accountId, "Súper Latino", "xtream_m3u_plus", server, username, CredentialVault.encrypt(password)))
        return accountId
    }

    private fun accountIdFor(playlistUrl: String): String {
        val uri = Uri.parse(playlistUrl)
        val server = Uri.Builder().scheme(uri.scheme).encodedAuthority(uri.encodedAuthority).build().toString()
        val username = uri.getQueryParameter("username").orEmpty()
        return "super-latino-" + UUID.nameUUIDFromBytes((server + username).toByteArray()).toString()
    }


    suspend fun resolvePlaybackUrl(item: CatalogItemEntity): String {
        if (!item.url.startsWith("xtream://")) return item.url
        val accountId = item.sourceId.substringBefore(":")
        val account = dao.accounts().firstOrNull { it.accountId == accountId }
            ?: error("No se encontró la cuenta de este contenido.")
        val password = CredentialVault.decrypt(account.passwordEncrypted)
        val parts = item.url.removePrefix("xtream://").split("/", limit = 2)
        require(parts.size == 2) { "La dirección de reproducción no es válida." }
        val kind = parts[0]
        val idAndExtension = parts[1]
        val id = idAndExtension.substringBefore(".")
        val extension = idAndExtension.substringAfter(".", "")
        val server = Uri.parse(account.serverUrl)
        val builder = server.buildUpon().clearQuery().fragment(null)
        when (kind) {
            "tv" -> builder.appendPath("live").appendPath(account.username).appendPath(password).appendPath("$id.ts")
            "movies" -> builder.appendPath("movie").appendPath(account.username).appendPath(password).appendPath("$id.${extension.ifBlank { "mp4" }}")
            "series" -> {
                val api = server.buildUpon().appendPath("player_api.php")
                    .appendQueryParameter("username", account.username)
                    .appendQueryParameter("password", password)
                    .appendQueryParameter("action", "get_series_info")
                    .appendQueryParameter("series_id", id).build()
                val episode = withContext(Dispatchers.IO) {
                    val connection = (URL(api.toString()).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15000
                        readTimeout = 30000
                    }
                    try {
                        val root = JsonParser.parseReader(connection.inputStream.reader()).asJsonObject
                        val episodes = root.getAsJsonObject("episodes") ?: error("Esta serie no tiene episodios disponibles.")
                        val first = episodes.entrySet().firstOrNull()?.value?.asJsonArray?.firstOrNull()?.asJsonObject
                            ?: error("No se encontraron episodios para esta serie.")
                        val episodeId = first.get("id")?.asString ?: first.get("episode_id")?.asString
                            ?: error("El proveedor no informó el identificador del episodio.")
                        val ext = first.get("container_extension")?.asString?.ifBlank { "mp4" } ?: "mp4"
                        episodeId to ext
                    } finally { connection.disconnect() }
                }
                builder.appendPath("series").appendPath(account.username).appendPath(password).appendPath("${episode.first}.${episode.second}")
            }
            else -> error("Tipo de contenido Xtream no compatible.")
        }
        return builder.build().toString()
    }

    suspend fun accounts(): List<AccountEntity> = dao.accounts()

    suspend fun removeAccount(accountId: String) {
        dao.deleteAccountCatalog(accountId, "$accountId:%")
        dao.deleteAccountSourceStates(accountId, "$accountId:%")
        dao.disableAccount(accountId)
    }

    private fun hash(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }

    private companion object {
        const val BUNDLED_SUPER_LATINO_URL = "http://superxlatino.com:8880/get.php?username=NJY6473&password=4gusfBUZnXcG&type=m3u_plus"
    }
}
