package mx.mexicogoldtv.app.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonParser
import java.io.InputStream
import java.io.InputStreamReader

class RadioBrowserImporter(context: Context) {
    private val store = CatalogFileStore(context)
    private val gson = Gson()

    fun importMexico(stream: InputStream): Int {
        val out = store.tempFile("radio-browser-mx")
        out.parentFile?.mkdirs()
        var count = 0
        val stations = JsonParser.parseReader(InputStreamReader(stream, Charsets.UTF_8)).asJsonArray
        out.bufferedWriter(Charsets.UTF_8, 64 * 1024).use { writer ->
            stations.forEach { node ->
                try {
                    val s = node.asJsonObject
                    val url = s.get("url_resolved")?.asString?.takeIf { it.isNotBlank() }
                        ?: s.get("url")?.asString.orEmpty()
                    if (url.isBlank()) return@forEach
                    val tags = s.get("tags")?.asString.orEmpty()
                    val city = s.get("state")?.asString.orEmpty()
                    val item = CatalogItem(
                        id = store.stableId(url),
                        title = s.get("name")?.asString.orEmpty().ifBlank { "Estación sin nombre" },
                        url = url,
                        kind = "radio",
                        countryCode = s.get("countrycode")?.asString.orEmpty(),
                        language = s.get("language")?.asString.orEmpty(),
                        category = CatalogTaxonomy.normalize(tags, "radio"),
                        region = city,
                        city = s.get("city")?.asString.orEmpty(),
                        sourceId = "radio-browser-mx",
                        logo = s.get("favicon")?.asString.orEmpty()
                    )
                    writer.append(gson.toJson(item)); writer.newLine(); count++
                } catch (_: Exception) { }
            }
        }
        if (count > 0) store.replaceSnapshot("radio-browser-mx")
        return count
    }

    fun writeSpecial(sourceId: String, item: CatalogItem) {
        val out = store.tempFile(sourceId)
        out.parentFile?.mkdirs()
        out.writeText(gson.toJson(item) + "\n")
        store.replaceSnapshot(sourceId)
    }
}
