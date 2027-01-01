package mx.mexicogoldtv.app.data

import android.content.Context
import android.net.Uri
import java.util.UUID

class AccountRepository(context: Context) {
    private val dao = GoldDatabase.get(context).catalogDao()

    /**
     * Creates the bundled account on first installation (or repairs a missing row).
     * The account is stored locally with its password encrypted by Android Keystore.
     */
    suspend fun ensureBundledSuperLatino(): String {
        val playlistUrl = BUNDLED_SUPER_LATINO_URL
        val accountId = accountIdFor(playlistUrl)
        if (dao.accounts().none { it.accountId == accountId }) {
            saveSuperLatino(playlistUrl)
        }
        return accountId
    }

    suspend fun addSuperLatino(playlistUrl: String): String = saveSuperLatino(playlistUrl)

    private suspend fun saveSuperLatino(playlistUrl: String): String {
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

    private fun accountIdFor(playlistUrl: String): String {
        val uri = Uri.parse(playlistUrl)
        val server = Uri.Builder().scheme(uri.scheme).encodedAuthority(uri.encodedAuthority).build().toString()
        val username = uri.getQueryParameter("username").orEmpty()
        return "super-latino-" + UUID.nameUUIDFromBytes((server + username).toByteArray()).toString()
    }

    suspend fun accounts(): List<AccountEntity> = dao.accounts()

    private companion object {
        // Bundled initial account requested by the app owner. Credentials in an APK
        // are extractable; the app re-encrypts the password locally with Android Keystore.
        const val BUNDLED_SUPER_LATINO_URL = "http://superxlatino.com:8880/get.php?username=NJY6473&password=4gusfBUZnXcG&type=m3u_plus"
    }
}
