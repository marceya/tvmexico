package mx.mexicogoldtv.app.data

object CatalogTaxonomy {
    fun normalize(raw: String, kind: String, country: String = ""): String {
        val s = raw.lowercase().replace('_', ' ').trim()
        if (kind == "radio") return when {
            listOf("regional mexicano", "banda", "norteño", "grupera", "ranchera", "mariachi").any(s::contains) -> "Regional Mexicano"
            s.contains("cumbia") -> "Cumbia"
            s.contains("salsa") -> "Salsa"
            s.contains("noticia") || s.contains("news") -> "Noticias"
            s.contains("rock") -> "Rock"
            s.contains("pop") -> "Pop"
            s.contains("jazz") -> "Jazz"
            s.contains("classical") || s.contains("clásica") -> "Clásica"
            else -> "Otros"
        }
        return when {
            listOf("news", "noticias", "información").any(s::contains) -> "Noticias"
            listOf("sport", "deporte").any(s::contains) -> "Deportes"
            listOf("movie", "película", "cinema", "cine").any(s::contains) -> "Cine"
            listOf("series", "drama").any(s::contains) -> "Series"
            listOf("kids", "children", "infantil", "cartoon", "animación").any(s::contains) -> "Infantil y Animación"
            listOf("music", "música").any(s::contains) -> "Música"
            listOf("documentary", "documental").any(s::contains) -> "Documentales"
            listOf("science", "ciencia").any(s::contains) -> "Ciencia y Educación"
            listOf("culture", "cultura").any(s::contains) -> "Cultura"
            else -> if (country.equals("MX", true)) "General" else "Otros"
        }
    }
}
