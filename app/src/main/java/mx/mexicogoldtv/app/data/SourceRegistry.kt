package mx.mexicogoldtv.app.data

object SourceRegistry {
    data class Source(val id: String, val title: String, val kind: String, val url: String, val priority: Int, val enabled: Boolean = true)

    // Sources confirmed in the user's history. Private Xtream credentials are added only by the user in Accounts.
    val sources = listOf(
        Source("iptvorg-mx", "IPTV-org México", "tv", "https://iptv-org.github.io/iptv/countries/mx.m3u", 1),
        Source("iptvorg-world", "IPTV-org mundial", "tv", "https://iptv-org.github.io/iptv/index.m3u", 2),
        Source("cuautlaweb", "CuautlaWeb", "tv", "https://www.cuautlaweb.mx/canales.m3u", 3),
        Source("radio-browser-mx", "Radio-Browser México", "radio", "https://all.api.radio-browser.info/json/stations/search?countrycode=MX&hidebroken=true", 1),
        Source("radio-cuautla-web", "Radio Cuautla Web", "radio", "https://stream9.mexiserver.com/8332/stream", 0),
        Source("maussan-tv", "Maussan Televisión", "tv-external", "https://maussantelevision.com/tv-en-vivo/", 0)
    )

    // TV Garden is a discovery directory, not a stream provider. FAMELACK remains pending license/source validation.
    val discoveryDirectories = listOf("TV Garden", "FAMELACK", "Nexonic", "LegalFree", "IPTV Nexus", "Free-TV")
}
