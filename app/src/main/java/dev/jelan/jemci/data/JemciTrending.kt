package dev.jelan.jemci.data

import dev.jelan.jemci.JemciApplication
import dev.jelan.jemci.backend.SearchLabels
import java.util.concurrent.ConcurrentHashMap

/**
 * Tangga lagu per negara untuk beranda Jemci.
 *
 * YouTube Music: halaman Charts milik negara itu (lihat YouTubeBackend.chartTracks).
 * Spotify: pencarian lagu dengan kata kunci negara, karena akun Spotify tidak
 * punya endpoint tangga lagu terbuka. Hasilnya disimpan di memori selama
 * [TTL_MS] supaya membuka beranda berulang kali tidak mengulang belasan permintaan.
 */
object JemciTrending {

    class Region(
        /** Kode ISO dua huruf. */
        val code: String,
        val label: String,
        val flag: String,
        /** Pencarian cadangan bila halaman Charts tidak menjawab. */
        val query: String,
    )

    // "Global" = tangga lagu Amerika: lagu berbahasa Inggris yang sedang naik.
    val global = Region("US", "Global", "\uD83C\uDF0D", "Billboard hot 100 english songs 2026")

    val regions: List<Region> = listOf(
        global,
        Region("GB", "Inggris", "\uD83C\uDDEC\uD83C\uDDE7", "UK top hits 2026"),
        Region("ID", "Indonesia", "\uD83C\uDDEE\uD83C\uDDE9", "lagu indonesia terpopuler 2026"),
        Region("PH", "Filipina", "\uD83C\uDDF5\uD83C\uDDED", "OPM hits Philippines 2026"),
        Region("JP", "Jepang", "\uD83C\uDDEF\uD83C\uDDF5", "J-pop hits Japan 2026"),
        Region("MY", "Malaysia", "\uD83C\uDDF2\uD83C\uDDFE", "lagu malaysia popular 2026"),
        Region("KR", "Korea", "\uD83C\uDDF0\uD83C\uDDF7", "K-pop hits Korea 2026"),
        Region("TH", "Thailand", "\uD83C\uDDF9\uD83C\uDDED", "T-pop hits Thailand 2026"),
        Region("IN", "India", "\uD83C\uDDEE\uD83C\uDDF3", "Bollywood hits India 2026"),
        Region("BR", "Brasil", "\uD83C\uDDE7\uD83C\uDDF7", "sucessos Brasil 2026"),
    )

    private val COMPILATION = Regex(
        "(top\\s*\\d{2,3}\\b|hot\\s*100|billboard|playlist|compilation|full album|best songs|best of|" +
            "greatest hits|hits \\d{4}|songs \\d{4}|\\bmix\\b|nonstop|non-stop|\\d+\\s*(songs|lagu|tracks))",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Satu lagu, bukan video kompilasi. Pencarian tangga lagu kadang mengembalikan
     * "Top 100 Songs 2026 (Billboard ...)" dari kanal acak; itu tidak boleh jadi
     * banner atau daftar Global.
     */
    fun isSong(track: CatalogTrack): Boolean {
        if (COMPILATION.containsMatchIn(track.name)) return false
        val ms = track.durationMs
        return ms <= 0L || ms <= 12 * 60 * 1000L
    }

    private const val TTL_MS = 30 * 60 * 1000L

    private class Entry(val at: Long, val tracks: List<CatalogTrack>)

    private val cache = ConcurrentHashMap<String, Entry>()

    /** Yang sudah ada di cache, tanpa jaringan; kosong bila belum pernah dimuat. */
    fun cached(region: Region, spotify: Boolean): List<CatalogTrack> =
        cache[keyOf(region, spotify)]?.tracks.orEmpty()

    private fun keyOf(region: Region, spotify: Boolean) = (if (spotify) "sp:" else "yt:") + region.code

    /** Memuat satu negara. Tidak pernah melempar: gagal berarti daftar kosong. */
    suspend fun load(app: JemciApplication, region: Region, spotify: Boolean): List<CatalogTrack> {
        val key = keyOf(region, spotify)
        val hit = cache[key]
        if (hit != null && System.currentTimeMillis() - hit.at < TTL_MS && hit.tracks.isNotEmpty()) {
            return hit.tracks
        }
        val fresh = runCatching {
            if (spotify) {
                app.spotifyBackend.search(
                    region.query,
                    SearchLabels(artist = "Artis", album = "Album", playlist = "Playlist"),
                ).tracks.distinctBy { it.uri }.take(30)
            } else {
                app.youtubeBackend.chartTracks(region.code, region.query, limit = 30)
            }
        }.getOrDefault(emptyList()).filter(::isSong)
        if (fresh.isNotEmpty()) cache[key] = Entry(System.currentTimeMillis(), fresh)
        return fresh.ifEmpty { hit?.tracks.orEmpty() }
    }
}
