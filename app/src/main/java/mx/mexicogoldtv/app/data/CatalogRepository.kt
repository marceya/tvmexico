package mx.mexicogoldtv.app.data

import android.content.Context
import com.google.gson.stream.JsonReader
import com.google.gson.JsonParser
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.UUID

class CatalogRepository(context: Context) {
    private val dao = GoldDatabase.get(context).catalogDao()
    data class ImportResult(val count: Int, val errors: Int, val success: Boolean)

    suspend fun importM3u(sourceId: String, kind: String, stream: InputStream): ImportResult {
        val generation = UUID.randomUUID().toString()
        val runId = UUID.randomUUID().toString()
        dao.insertRun(ImportRunEntity(runId, sourceId, generation, System.currentTimeMillis()))
        var count = 0
        var errors = 0
        var title = ""
        var logo = ""
        var group = ""
        var country = ""
        var language = ""
        val batch = ArrayList<CatalogItemEntity>(500)
        try {
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 64 * 1024).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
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
                                val url = line.trim()
                                val entryType = if (sourceId.startsWith("super-latino-") || sourceId.startsWith("account-")) classifyXtreamEntry(group) else kind
                                batch.add(CatalogItemEntity(
                                    sourceId, generation, stableId(url), title.ifBlank { url }, url, entryType,
                                    country, language, CatalogTaxonomy.normalize(group, entryType, country),
                                    logo = logo
                                ))
                                count++
                                if (batch.size >= 500) {
                                    dao.insertItems(batch.toList())
                                    batch.clear()
                                }
                            } catch (_: Exception) { errors++ }
                            title = ""; logo = ""; group = ""; country = ""; language = ""
                        }
                    }
                }
            }
            if (batch.isNotEmpty()) dao.insertItems(batch.toList())
            if (count == 0) {
                dao.deleteGeneration(sourceId, generation)
                dao.finishRun(runId, System.currentTimeMillis(), count, errors, "FAILED", "La fuente no devolvió registros.")
                return ImportResult(count, errors, false)
            }
            dao.activateGeneration(sourceId, generation, count)
            dao.finishRun(runId, System.currentTimeMillis(), count, errors, "SUCCESS", "Catálogo activado.")
            return ImportResult(count, errors, true)
        } catch (e: Exception) {
            dao.deleteGeneration(sourceId, generation)
            dao.finishRun(runId, System.currentTimeMillis(), count, errors + 1, "FAILED", e.message ?: "Error de importación")
            return ImportResult(count, errors + 1, false)
        }
    }

    suspend fun importRadioBrowserMexico(stream: InputStream): ImportResult {
        val sourceId = "radio-browser-mx"
        val generation = UUID.randomUUID().toString()
        val runId = UUID.randomUUID().toString()
        dao.insertRun(ImportRunEntity(runId, sourceId, generation, System.currentTimeMillis()))
        var count = 0
        var errors = 0
        val batch = ArrayList<CatalogItemEntity>(500)
        try {
            val reader = JsonReader(InputStreamReader(stream, Charsets.UTF_8))
            reader.isLenient = true
            reader.beginArray()
            while (reader.hasNext()) {
                try {
                    val node = JsonParser.parseReader(reader).asJsonObject
                    val url = node.get("url_resolved")?.asString?.takeIf { it.isNotBlank() }
                        ?: node.get("url")?.asString.orEmpty()
                    if (url.isNotBlank()) {
                        val tags = node.get("tags")?.asString.orEmpty()
                        batch.add(CatalogItemEntity(
                            sourceId, generation, stableId(url),
                            node.get("name")?.asString.orEmpty().ifBlank { "Estación sin nombre" },
                            url, "radio",
                            node.get("countrycode")?.asString.orEmpty(),
                            node.get("language")?.asString.orEmpty(),
                            CatalogTaxonomy.normalize(tags, "radio"),
                            node.get("state")?.asString.orEmpty(),
                            node.get("city")?.asString.orEmpty(),
                            node.get("favicon")?.asString.orEmpty()
                        ))
                        count++
                        if (batch.size >= 500) {
                            dao.insertItems(batch.toList())
                            batch.clear()
                        }
                    }
                } catch (_: Exception) { errors++ }
            }
            reader.endArray()
            reader.close()
            if (batch.isNotEmpty()) dao.insertItems(batch.toList())
            if (count == 0) {
                dao.deleteGeneration(sourceId, generation)
                dao.finishRun(runId, System.currentTimeMillis(), 0, errors, "FAILED", "Radio-Browser no devolvió estaciones.")
                return ImportResult(0, errors, false)
            }
            dao.activateGeneration(sourceId, generation, count)
            dao.finishRun(runId, System.currentTimeMillis(), count, errors, "SUCCESS", "Estaciones activadas.")
            return ImportResult(count, errors, true)
        } catch (e: Exception) {
            dao.deleteGeneration(sourceId, generation)
            dao.finishRun(runId, System.currentTimeMillis(), count, errors + 1, "FAILED", e.message ?: "Error de importación")
            return ImportResult(count, errors + 1, false)
        }
    }

    suspend fun importXtreamArray(sourceId: String, kind: String, stream: InputStream, categories: Map<String, String>): ImportResult {
        val generation = UUID.randomUUID().toString()
        val runId = UUID.randomUUID().toString()
        dao.insertRun(ImportRunEntity(runId, sourceId, generation, System.currentTimeMillis()))
        var count = 0
        var errors = 0
        val batch = ArrayList<CatalogItemEntity>(500)
        try {
            val reader = JsonReader(InputStreamReader(stream, Charsets.UTF_8))
            reader.isLenient = true
            reader.beginArray()
            while (reader.hasNext()) {
                try {
                    val node = JsonParser.parseReader(reader).asJsonObject
                    val rawId = when (kind) {
                        "series" -> node.get("series_id")?.asString
                        else -> node.get("stream_id")?.asString
                    } ?: node.get("id")?.asString.orEmpty()
                    if (rawId.isNotBlank()) {
                        val title = node.get("name")?.asString
                            ?: node.get("title")?.asString
                            ?: "Contenido sin título"
                        val categoryId = node.get("category_id")?.asString.orEmpty()
                        val category = categories[categoryId] ?: categoryId.ifBlank { "Otros" }
                        val extension = node.get("container_extension")?.asString.orEmpty()
                        val playbackRef = when (kind) {
                            "series" -> "xtream://series/$rawId"
                            "movies" -> "xtream://movies/$rawId" + if (extension.isNotBlank()) ".$extension" else ""
                            else -> "xtream://tv/$rawId"
                        }
                        val contentKind = if (
                            kind == "tv" && listOf("radio", "audio", "estación", "estacion").any { category.lowercase().contains(it) }
                        ) "radio" else kind
                        val logo = node.get("stream_icon")?.asString
                            ?: node.get("cover")?.asString
                            ?: node.get("cover_big")?.asString.orEmpty()
                        batch.add(CatalogItemEntity(
                            sourceId, generation, stableId("$kind:$rawId"), title, playbackRef, contentKind,
                            "MX", "Español", category, logo = logo
                        ))
                        count++
                        if (batch.size >= 500) {
                            dao.insertItems(batch.toList())
                            batch.clear()
                        }
                    }
                } catch (_: Exception) { errors++ }
            }
            reader.endArray()
            reader.close()
            if (batch.isNotEmpty()) dao.insertItems(batch.toList())
            if (count == 0) {
                dao.deleteGeneration(sourceId, generation)
                dao.finishRun(runId, System.currentTimeMillis(), count, errors, "FAILED", "Xtream no devolvió registros para $kind.")
                return ImportResult(count, errors, false)
            }
            dao.activateGeneration(sourceId, generation, count)
            dao.finishRun(runId, System.currentTimeMillis(), count, errors, "SUCCESS", "Catálogo Xtream $kind activado.")
            return ImportResult(count, errors, true)
        } catch (e: Exception) {
            dao.deleteGeneration(sourceId, generation)
            dao.finishRun(runId, System.currentTimeMillis(), count, errors + 1, "FAILED", e.message ?: "Error Xtream")
            return ImportResult(count, errors + 1, false)
        }
    }

    suspend fun upsertSpecial(item: CatalogItemEntity) {
        val generation = "special"
        dao.insertItems(listOf(item.copy(generationId = generation)))
        dao.activateGeneration(item.sourceId, generation, 1)
    }

    suspend fun isReady(): Boolean = dao.coreSourcesReady() >= 1
    suspend fun page(kind: String, country: String = "", language: String = "", category: String = "", region: String = "", city: String = "", search: String = "", sourceFilter: String = "free", limit: Int = 100, offset: Int = 0) =
        dao.page(kind, country, language, category, region, city, search, sourceFilter, limit.coerceIn(1, 500), offset.coerceAtLeast(0))

    private fun classifyXtreamEntry(group: String): String {
        val value = group.lowercase()
        return when {
            listOf("series", "serie", "season", "temporada", "episodio").any(value::contains) -> "series"
            listOf("vod", "movie", "película", "pelicula", "film", "cine").any(value::contains) -> "movies"
            else -> "tv"
        }
    }

    private fun stableId(value: String): String = java.security.MessageDigest.getInstance("SHA-256")
        .digest(value.trim().toByteArray()).joinToString("") { "%02x".format(it) }
}
