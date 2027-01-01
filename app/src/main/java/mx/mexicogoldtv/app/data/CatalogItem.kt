package mx.mexicogoldtv.app.data

data class CatalogItem(
    val id: String,
    val title: String,
    val url: String,
    val kind: String,
    val countryCode: String = "",
    val language: String = "",
    val category: String = "Otros",
    val region: String = "",
    val city: String = "",
    val sourceId: String = "",
    val logo: String = "",
    val isSpecial: Boolean = false
)
