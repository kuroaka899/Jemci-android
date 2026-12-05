package dev.jelan.jemci.data

import dev.jelan.jemci.JemciApplication
import dev.jelan.jemci.backend.SearchLabels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Rak tambahan di beranda Jemci: Rilis Terbaru, R&B, Hip-Hop, Galau berbahasa
 * Inggris, dan deretan artis terkenal dunia.
 *
 * Semuanya dimuat malas (baru saat barisnya mendekati layar) dan disimpan di
 * memori serta di disk. Pembukaan berikutnya langsung menampilkan isi terakhir,
 * lalu diam-diam menyegarkannya dari jaringan: tidak ada layar kosong yang
 * menunggu.
 */
object JemciShelves {

    class Shelf(val id: String, val title: String, val query: String)

    @Serializable
    class ArtistCard(val name: String, val photoUrl: String?, val tracks: List<CatalogTrack>, val artistUri: String? = null)

    val shelves: List<Shelf> = listOf(
        Shelf("new", "Rilis Terbaru", "new english songs released this week 2026"),
        Shelf("rnb", "R&B", "best r&b songs 2026"),
        Shelf("hiphop", "Hip-Hop", "hip hop rap hits 2026"),
        Shelf("sad", "Galau (English)", "sad english songs heartbreak 2026"),
    )

    /** Artis terkenal dunia yang berbahasa Inggris. */
    val artistNames: List<String> = listOf(
        "Taylor Swift", "Ed Sheeran", "Billie Eilish", "The Weeknd",
        "Ariana Grande", "Drake", "Dua Lipa", "Bruno Mars",
        "Justin Bieber", "Adele", "Post Malone", "Harry Styles",
        "Rihanna", "Eminem", "Olivia Rodrigo", "Sabrina Carpenter",
        "Kendrick Lamar", "SZA", "Lady Gaga", "Coldplay",
    )

    private const val TTL_MS = 30 * 60 * 1000L
    private val json = Json { ignoreUnknownKeys = true }
    private val labels = SearchLabels(artist = "Artis", album = "Album", playlist = "Playlist")

    private class Entry(val at: Long, val value: Any)

    private val memory = ConcurrentHashMap<String, Entry>()

    private fun dir(app: JemciApplication): File = File(app.cacheDir, "jemci_home").also { it.mkdirs() }

    private fun fileOf(app: JemciApplication, key: String): File =
        File(dir(app), key.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json")

    /**
     * Memuat satu nilai: dari memori bila masih segar; kalau tidak, isi terakhir
     * dari disk diserahkan dulu lewat [onFirst], lalu jaringan menyegarkannya.
     * Tidak pernah melempar: gagal berarti null atau isi lama.
     */
    suspend fun <T : Any> cachedLoad(
        app: JemciApplication,
        key: String,
        serializer: KSerializer<T>,
        onFirst: (T) -> Unit,
        fetch: suspend () -> T?,
    ): T? {
        @Suppress("UNCHECKED_CAST")
        val hit = memory[key]?.let { it.at to (it.value as T) }
        if (hit != null && System.currentTimeMillis() - hit.first < TTL_MS) {
            onFirst(hit.second)
            return hit.second
        }
        var shown: T? = hit?.second
        if (shown != null) {
            onFirst(shown)
        } else {
            val disk = withContext(Dispatchers.IO) {
                runCatching {
                    val f = fileOf(app, key)
                    if (f.exists()) json.decodeFromString(serializer, f.readText()) else null
                }.getOrNull()
            }
            if (disk != null) {
                shown = disk
                memory[key] = Entry(0L, disk)
                onFirst(disk)
            }
        }
        val fresh = runCatching { fetch() }.getOrNull()
        if (fresh == null) return shown
        memory[key] = Entry(System.currentTimeMillis(), fresh)
        withContext(Dispatchers.IO) {
            runCatching { fileOf(app, key).writeText(json.encodeToString(serializer, fresh)) }
        }
        return fresh
    }

    /** Satu rak lagu. [spotify] memilih sumbernya; kunci cache dibedakan menurutnya. */
    suspend fun loadShelf(
        app: JemciApplication,
        shelf: Shelf,
        spotify: Boolean,
        onFirst: (List<CatalogTrack>) -> Unit,
    ): List<CatalogTrack> = cachedLoad(
        app = app,
        key = (if (spotify) "sp_" else "yt_") + "shelf_" + shelf.id,
        serializer = ListSerializer(CatalogTrack.serializer()),
        onFirst = onFirst,
        fetch = {
            val backend: dev.jelan.jemci.backend.MusicBackend = if (spotify) app.spotifyBackend else app.youtubeBackend
            backend.search(shelf.query, labels).tracks.distinctBy { it.uri }.take(30).ifEmpty { null }
        },
    ).orEmpty()

    /** Satu artis: foto dan lagu-lagunya. */
    suspend fun loadArtist(
        app: JemciApplication,
        name: String,
        spotify: Boolean,
        onFirst: (ArtistCard) -> Unit,
    ): ArtistCard? = cachedLoad(
        app = app,
        key = (if (spotify) "sp_" else "yt_") + "artist_" + name,
        serializer = ArtistCard.serializer(),
        onFirst = onFirst,
        fetch = {
            val backend: dev.jelan.jemci.backend.MusicBackend = if (spotify) app.spotifyBackend else app.youtubeBackend
            val found = backend.search(name, labels)
            val artist = found.artists.firstOrNull { it.title.equals(name, ignoreCase = true) }
                ?: found.artists.firstOrNull()
            val tracks = found.tracks.filter { it.artist.contains(name, ignoreCase = true) }
                .ifEmpty { found.tracks }
                .distinctBy { it.uri }
                .take(25)
            val photo = artist?.artworkUrl ?: tracks.firstOrNull()?.artworkUrl
            if (photo == null && tracks.isEmpty()) null else ArtistCard(name, photo, tracks, artist?.uri)
        },
    )

    /** Tangga lagu satu negara, lewat cache yang sama; lihat [JemciTrending]. */
    suspend fun loadChart(
        app: JemciApplication,
        region: JemciTrending.Region,
        spotify: Boolean,
        onFirst: (List<CatalogTrack>) -> Unit,
    ): List<CatalogTrack> = cachedLoad(
        app = app,
        key = (if (spotify) "sp_" else "yt_") + "chart_" + region.code,
        serializer = ListSerializer(CatalogTrack.serializer()),
        onFirst = onFirst,
        fetch = {
            val list = if (spotify) {
                app.spotifyBackend.search(region.query, labels).tracks.distinctBy { it.uri }.take(30)
            } else {
                app.youtubeBackend.chartTracks(region.code, region.query, limit = 30)
            }
            list.filter(JemciTrending::isSong).ifEmpty { null }
        },
    ).orEmpty().filter(JemciTrending::isSong)
}
