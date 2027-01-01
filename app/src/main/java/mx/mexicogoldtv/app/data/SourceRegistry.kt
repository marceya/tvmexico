package mx.mexicogoldtv.app.data

object SourceRegistry {
    data class Source(val id: String, val title: String, val kind: String, val url: String, val priority: Int, val enabled: Boolean = true)

    // Public M3U/API feeds and direct streams. Account-based Xtream endpoints are
    // registered only after the user supplies authorized credentials in Accounts.
    val sources = listOf(
        Source("iptvorg-mx", "IPTV-org México", "tv", "https://iptv-org.github.io/iptv/countries/mx.m3u", 1),
        Source("iptvorg-world", "IPTV-org mundial", "tv", "https://iptv-org.github.io/iptv/index.m3u", 2),
        Source("iptv-sv", "IPTV-SV", "tv", "https://raw.githubusercontent.com/JMigue85/IPTV-SV/refs/heads/main/IPTVSV.m3u", 3),
        Source("cuautlaweb", "CuautlaWeb", "tv", "https://www.cuautlaweb.mx/canales.m3u", 4),
        Source("radio-browser-mx", "Radio-Browser México", "radio", "https://all.api.radio-browser.info/json/stations/search?countrycode=MX&hidebroken=true", 1),
        Source("radio-cuautla-web", "Radio Cuautla Web", "radio-direct", "https://stream9.mexiserver.com/8332/stream", 0),
        Source("maussan-tv", "Maussan Televisión", "tv-external", "https://maussantelevision.com/tv-en-vivo/", 0)
    )

    // Discovery sites are retained in the registry, but are not falsely treated
    // as direct feeds until their current public endpoints are validated.
    val discoveryDirectories = listOf(
        "TV Garden",
        "FAMELACK",
        "Nexonic",
        "LegalFree",
        "IPTV Nexus",
        "Free-TV"
    )

    // Previously supplied host references. Hosts alone are not playable URLs;
    // Xtream/M3U credentials and complete authorized paths must be supplied by
    // the account owner before they can be imported.
    val pendingAuthorizedHosts = listOf(
        "sl.cdn.iutpcdn.com",
        "158.69.199.21",
        "tv.nousiptv.com:25462",
        "ss2.mxl-iptv.services:2052"
    )
}
