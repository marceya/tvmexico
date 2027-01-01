package mx.mexicogoldtv.app.data

import android.content.Context
import com.google.gson.Gson
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

class M3uImporter(context: Context) {
    private val store = CatalogFileStore(context)
    private val gson = Gson()

    data class Result(val count: Int, val errors: Int)

    fun import(sourceId: String, kind: String, stream: InputStream): Result {
        val out = store.tempFile(sourceId); out.parentFile?.mkdirs()
        var count = 0; var errors = 0; var title = ""; var logo = ""; var group = ""; var country = ""; var language = ""
        BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 64 * 1024).use { reader ->
            out.bufferedWriter(Charsets.UTF_8, 64 * 1024).use { writer ->
                reader.forEachLine { line ->
                    when {
                        line.startsWith("#EXTINF", true) -> {
                            title = line.substringAfterLast(',').trim()
                            logo = Regex("tvg-logo=\"([^\"]*)\"").find(line)?.groupValues?.get(1).orEmpty()
                            group = Regex("group-title=\"([^\"]*)\"").find(line)?.groupValues?.get(1).orEmpty()
                            country = Regex("tvg-country=\"([^\"]*)\"").find(line)?.groupValues?.get(1).orEmpty()
                            language = Regex("tvg-language=\"([^\"]*)\"").find(line)?.groupValues?.get(1).orEmpty()
                        }
                        line.isNotBlank() && !line.startsWith("#") -> {
                            try {
                                val item = CatalogItem(store.stableId(line), title.ifBlank { line }, line.trim(), kind, country, language, CatalogTaxonomy.normalize(group, kind, country), sourceId = sourceId, logo = logo)
                                writer.append(gson.toJson(item)); writer.newLine(); count++
                            } catch (_: Exception) { errors++ }
                            title = ""; logo = ""; group = ""
                        }
                    }
                }
            }
        }
        if (count > 0) store.replaceSnapshot(sourceId)
        return Result(count, errors)
    }
}
