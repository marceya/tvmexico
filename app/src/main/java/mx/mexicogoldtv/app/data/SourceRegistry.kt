package mx.mexicogoldtv.app.data

object SourceRegistry {
    data class Source(val id: String, val title: String, val kind: String, val url: String, val priority: Int, val enabled: Boolean = true)

    // Verified public feed URLs and direct streams.
    val sources = listOf(
        Source("iptvorg-mx", "IPTV-org México", "tv", "https://iptv-org.github.io/iptv/countries/mx.m3u", 1),
        Source("iptvorg-world", "IPTV-org mundial", "tv", "https://iptv-org.github.io/iptv/index.m3u", 2),
        Source("cuautlaweb", "CuautlaWeb", "tv", "https://www.cuautlaweb.mx/canales.m3u", 3),
        Source("radio-browser-mx", "Radio-Browser México", "radio", "https://all.api.radio-browser.info/json/stations/search?countrycode=MX&hidebroken=true", 1),
        Source("radio-cuautla-web", "Radio Cuautla Web", "radio-direct", "https://stream9.mexiserver.com/8332/stream", 0),
        Source("maussan-tv", "Maussan Televisión", "tv-external", "https://maussantelevision.com/tv-en-vivo/", 0)
    )

    // Catalog discovery directories: discover channel metadata and permitted
    // feeds; these websites are not themselves treated as direct M3U streams.
    val discoveryDirectories = listOf(
        "TV Garden",
        "FAMELACK",
        "Nexonic",
        "LegalFree",
        "IPTV Nexus",
        "Free-TV",
        "IPTV-org"
    )

    // Host references recovered from prior project conversations. They are
    // intentionally pending: host:port is not a complete playlist or login.
    val pendingAuthorizedHosts = listOf(
        "sl.cdn.iutpcdn.com",
        "158.69.199.21",
        "tv.nousiptv.com:25462",
        "ss2.mxl-iptv.services:2052",
        "iptv.wtf:25461",
        "ipsatpro.com:8080"
    )
}
