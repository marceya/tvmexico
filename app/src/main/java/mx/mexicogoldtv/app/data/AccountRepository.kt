package mx.mexicogoldtv.app.data

import android.content.Context
import android.net.Uri
import java.util.UUID

class AccountRepository(context: Context) {
    private val dao = GoldDatabase.get(context).catalogDao()

    suspend fun addSuperLatino(playlistUrl: String): String {
        val uri = Uri.parse(playlistUrl.trim())
        require(uri.scheme == "http" || uri.scheme == "https") { "La dirección debe iniciar con http:// o https://" }
        require(uri.path?.endsWith("/get.php", true) == true) { "La dirección no corresponde a una lista Xtream get.php" }
        val username = uri.getQueryParameter("username").orEmpty()
        val password = uri.getQueryParameter("password").orEmpty()
        require(username.isNotBlank() && password.isNotBlank()) { "Falta usuario o contraseña en la dirección" }
        val server = Uri.Builder().scheme(uri.scheme).encodedAuthority(uri.encodedAuthority).build().toString()
        val accountId = "super-latino-" + UUID.nameUUIDFromBytes((server + username).toByteArray()).toString()
        dao.saveAccount(AccountEntity(
            accountId = accountId,
            name = "Súper Latino",
            type = "xtream_m3u_plus",
            serverUrl = server,
            username = username,
            passwordEncrypted = CredentialVault.encrypt(password)
        ))
        return accountId
    }

    suspend fun accounts(): List<AccountEntity> = dao.accounts()
}
