package dev.jelan.jemci.island

import kotlinx.coroutines.flow.MutableStateFlow

/** Perintah dari overlay ke pemutar. Diisi oleh [IslandFeed] selama service pemutar hidup. */
interface IslandCommands {
    fun previous()
    fun toggle()
    fun next()
    fun seekFraction(fraction: Float)
}

/**
 * Titik temu antara service pemutar (yang tahu lagu apa yang main) dan
 * [IslandHost] (yang menggambar overlay).
 *
 * Dipisah supaya overlay tidak bergantung pada hidupnya service: mode "Atur di
 * layar" harus bisa dibuka dari pengaturan saat tidak ada lagu yang diputar.
 */
object IslandBridge {
    /** Lagu yang sedang diputar; [IslandNow.hasItem] false bila tidak ada. */
    val now = MutableStateFlow(IslandNow())

    /** Mode "Atur di layar": kapsul contoh ditampilkan dan bisa diseret. */
    val placement = MutableStateFlow(false)

    /** Diisi host: overlay sedang butuh lirik dan posisi yang rapat. */
    @Volatile
    var wantsLyrics: Boolean = false

    @Volatile
    var fastTick: Boolean = false

    @Volatile
    var commands: IslandCommands? = null
}
