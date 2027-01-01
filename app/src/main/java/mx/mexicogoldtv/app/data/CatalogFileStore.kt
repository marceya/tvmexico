package mx.mexicogoldtv.app.data

import android.content.Context
import java.io.File
import java.security.MessageDigest

/** File-backed snapshot store: no SQLite and no full-catalog in-memory lists. */
class CatalogFileStore(context: Context) {
    private val root = File(context.filesDir, "gold-catalog")
    init { root.mkdirs() }

    fun snapshotFile(sourceId: String) = File(root, "sources/${safe(sourceId)}.jsonl")
    fun tempFile(sourceId: String) = File(root, "sources/${safe(sourceId)}.jsonl.tmp")
    fun markReady() { File(root, "catalog.ready.tmp").writeText("ready"); File(root, "catalog.ready.tmp").renameTo(File(root, "catalog.ready")) }
    fun isReady() = File(root, "catalog.ready").exists()
    fun statusFile() = File(root, "status.json")
    fun replaceSnapshot(sourceId: String): Boolean {
        val tmp = tempFile(sourceId); if (!tmp.exists() || tmp.length() == 0L) return false
        val target = snapshotFile(sourceId); target.parentFile?.mkdirs()
        val backup = File(target.parentFile, target.name + ".previous")
        if (target.exists()) target.copyTo(backup, overwrite = true)
        if (!tmp.renameTo(target)) { if (backup.exists()) backup.copyTo(target, overwrite = true); return false }
        return true
    }
    fun stableId(url: String) = MessageDigest.getInstance("SHA-256").digest(url.trim().toByteArray()).joinToString("") { "%02x".format(it) }
    private fun safe(s: String) = s.replace(Regex("[^A-Za-z0-9._-]"), "_")
}
