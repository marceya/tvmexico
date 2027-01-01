package mx.mexicogoldtv.app.data

object CatalogTaxonomy {
    fun normalize(raw: String, kind: String, country: String = ""): String {
        val s = raw.lowercase().replace('_', ' ').trim()
        if (kind == "radio") return when {
            listOf("banda", "banda sinaloense").any(s::contains) -> "Banda"
            listOf("norteño", "norteno", "norteña", "nortena").any(s::contains) -> "Norteño"
            listOf("grupera", "grupero").any(s::contains) -> "Grupera"
            listOf("ranchera", "ranchero").any(s::contains) -> "Ranchera"
            listOf("mariachi").any(s::contains) -> "Mariachi"
            s.contains("regional mexicano") -> "Regional Mexicano"
            s.contains("cumbia") -> "Cumbia"
            s.contains("salsa") -> "Salsa"
            listOf("merengue", "bachata", "tropical").any(s::contains) -> "Tropical"
            listOf("noticia", "news", "información", "informacion").any(s::contains) -> "Noticias"
            listOf("rock", "metal", "punk", "alternativa").any(s::contains) -> "Rock"
            listOf("pop", "hits", "éxitos", "exitos").any(s::contains) -> "Pop"
            listOf("jazz", "blues").any(s::contains) -> "Jazz y Blues"
            listOf("classical", "clásica", "clasica", "orquesta").any(s::contains) -> "Clásica"
            listOf("electrónica", "electronica", "electronic", "dance", "techno", "house").any(s::contains) -> "Electrónica"
            listOf("hip hop", "hip-hop", "rap").any(s::contains) -> "Hip-hop y Rap"
            listOf("cristiana", "cristiano", "gospel", "adoración", "adoracion").any(s::contains) -> "Cristiana"
            listOf("reggae", "ska").any(s::contains) -> "Reggae y Ska"
            listOf("instrumental", "ambient", "relax").any(s::contains) -> "Instrumental y Ambiental"
            listOf("infantil", "kids", "children").any(s::contains) -> "Infantil"
            else -> "General"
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
