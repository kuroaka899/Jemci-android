package dev.jelan.jemci.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Semua pengaturan on/off buatan Jemci, di satu tempat.
 *
 * Tiap toggle punya kunci, judul, keterangan, nilai bawaan, dan kelompok. Halaman
 * pengaturan Jemci digambar langsung dari daftar [toggles] ini, jadi menambah satu
 * toggle cukup menambah satu baris di sini lalu membacanya di layar yang memakainya.
 *
 * Empat toggle audio (HD, antrean otomatis, potong keheningan, crossfade) menyimpan
 * nilainya di toko milik mesin pemutar; lihat [JemciAudio]. Selebihnya disimpan di sini.
 */
object JemciPrefs {

    enum class Group(val title: String, val summary: String) {
        HOME("Beranda", "Isi dan gerak halaman utama"),
        LOOK("Tampilan & Efek", "Kaca cair, animasi, getaran"),
        PLAYER("Pemutar", "Lirik, antrean, layar"),
        AUDIO("Audio", "Kualitas dan perilaku lagu"),
        SEARCH("Pencarian", "Riwayat dan kategori"),
    }

    class Toggle(
        val key: String,
        val title: String,
        val summary: String,
        val default: Boolean,
        val group: Group,
    )

    // ---- kunci yang dibaca di banyak tempat ----
    const val HERO_AUTOPLAY = "hero_autoplay"
    const val HERO_GLASS = "hero_glass"
    const val HERO_BADGE = "hero_badge"
    const val SHOW_CHIPS = "show_chips"
    const val SHOW_RECENT = "show_recent"
    const val SHOW_QUICK = "show_quick"
    const val SHOW_TOP20 = "show_top20"
    const val SHOW_COUNTRIES = "show_countries"

    const val HERO_PLAY = "hero_play"
    const val ANIMATIONS = "animations"
    const val HAPTICS = "haptics"
    const val RANK_NUMBERS = "rank_numbers"
    const val COMPACT_ROWS = "compact_rows"
    const val GREETING = "show_greeting"

    const val LYRICS_CARD = "lyrics_card"
    const val LYRICS_SMOOTH = "lyrics_smooth"
    const val LYRICS_EARLY = "lyrics_early"
    const val SHOW_QUEUE = "show_queue"
    const val KEEP_SCREEN_ON = "keep_screen_on"
    const val PLAYER_GRADIENT = "player_gradient"
    const val HD_PILL = "show_hd_pill"
    const val SPEED_PILL = "show_speed_pill"

    const val HD_AUDIO = "hd_audio"
    const val AUTO_QUEUE = "auto_queue"
    const val TRIM_SILENCE = "trim_silence"
    const val CROSSFADE = "crossfade"

    const val SEARCH_HISTORY = "search_history"
    const val SEARCH_CATEGORIES = "search_categories"
    const val SEARCH_FADE = "search_fade"

    const val PLAYER_MORE = "player_more"

    /** Dibaca langsung (bukan dari daftar) oleh toko mesin untuk empat toggle audio. */
    val storeBacked: Set<String> = setOf(HD_AUDIO, AUTO_QUEUE, TRIM_SILENCE, CROSSFADE)

    val toggles: List<Toggle> = listOf(
        // ---- Beranda ----
        Toggle(HERO_AUTOPLAY, "Carousel geser otomatis", "Kartu besar di atas berganti sendiri tiap beberapa detik", true, Group.HOME),
        Toggle(HERO_GLASS, "Kartu hero kaca", "Latar kartu besar memakai warna cover dengan efek kaca", true, Group.HOME),
        Toggle(HERO_BADGE, "Lencana peringkat", "Tampilkan lencana seperti \"#1 Trending\" di kartu besar", true, Group.HOME),
        Toggle(SHOW_CHIPS, "Chip suasana", "Chill, Focus, Commute, Gaming di bawah sapaan", true, Group.HOME),
        Toggle(SHOW_RECENT, "Lanjutkan Mendengar", "Baris lagu yang baru kamu putar", true, Group.HOME),
        Toggle(SHOW_QUICK, "Mulai Cepat", "Kotak pintas dua kolom untuk lagu pilihan", true, Group.HOME),
        Toggle(SHOW_TOP20, "Global Top 20", "Daftar peringkat lagu dunia", true, Group.HOME),
        Toggle(SHOW_COUNTRIES, "Tangga lagu negara", "Trending Indonesia, Filipina, Jepang, Malaysia, Amerika, dan lainnya", true, Group.HOME),

        // ---- Tampilan & Efek ----
        Toggle(HERO_PLAY, "Tombol Putar di kartu hero", "Tombol putih \"Putar\" di kartu besar Beranda", true, Group.LOOK),
        Toggle(ANIMATIONS, "Animasi halus", "Gerak masuk bertahap dan transisi lembut", true, Group.LOOK),
        Toggle(HAPTICS, "Getar halus", "Getaran kecil saat menekan tombol utama", true, Group.LOOK),
        Toggle(RANK_NUMBERS, "Angka peringkat besar", "Nomor 1, 2, 3 di sisi kiri daftar peringkat", true, Group.LOOK),
        Toggle(COMPACT_ROWS, "Daftar lebih rapat", "Jarak antar baris dipersempit supaya muat lebih banyak", false, Group.LOOK),
        Toggle(GREETING, "Sapaan di beranda", "Selamat pagi, siang, sore, atau malam", true, Group.LOOK),

        // ---- Pemutar ----
        Toggle(LYRICS_CARD, "Kartu lirik", "Dua baris lirik di bawah tombol pemutar", true, Group.PLAYER),
        Toggle(LYRICS_SMOOTH, "Animasi lirik halus", "Lirik bergeser lembut, tanpa efek per huruf", true, Group.PLAYER),
        Toggle(LYRICS_EARLY, "Lirik lebih cepat", "Kompensasi jeda audio supaya lirik tidak telat", true, Group.PLAYER),
        Toggle(SHOW_QUEUE, "Antrean di pemutar", "Daftar Antrean otomatis di bawah lirik", true, Group.PLAYER),
        Toggle(KEEP_SCREEN_ON, "Layar tetap menyala", "Layar tidak padam selama pemutar terbuka", false, Group.PLAYER),
        Toggle(PLAYER_GRADIENT, "Latar gradien cover", "Warna cover menyelimuti seluruh pemutar", true, Group.PLAYER),
        Toggle(HD_PILL, "Tombol HD di pemutar", "Pintasan untuk menyalakan audio HD", true, Group.PLAYER),
        Toggle(SPEED_PILL, "Tombol kecepatan", "Pintasan 1x, 1.25x, 1.5x di pemutar", true, Group.PLAYER),
        Toggle(PLAYER_MORE, "Menu titik tiga di pemutar", "Download, radio, playlist, timer tidur, kecepatan, nada, HD, dan lainnya di satu lembar", true, Group.PLAYER),

        // ---- Audio ----
        Toggle(HD_AUDIO, "Audio HD", "Pilih aliran dengan bitrate tertinggi yang tersedia", true, Group.AUDIO),
        Toggle(AUTO_QUEUE, "Antrean otomatis", "Tambahkan lagu serupa saat antrean hampir habis", true, Group.AUDIO),
        Toggle(TRIM_SILENCE, "Potong keheningan", "Buang diam di ujung lagu saat pindah ke lagu berikutnya", true, Group.AUDIO),
        Toggle(CROSSFADE, "Crossfade", "Lagu saling melebur selama beberapa detik", false, Group.AUDIO),

        // ---- Pencarian ----
        Toggle(SEARCH_HISTORY, "Simpan riwayat pencarian", "Tampilkan chip riwayat saat kolom kosong", true, Group.SEARCH),
        Toggle(SEARCH_CATEGORIES, "Kartu kategori", "Grid kategori berwarna saat kolom pencarian kosong", true, Group.SEARCH),
        Toggle(SEARCH_FADE, "Hasil muncul bertahap", "Hasil naik pelan satu per satu saat mengetik", true, Group.SEARCH),

    )

    private val defaults: Map<String, Boolean> = toggles.associate { it.key to it.default }

    private const val FILE = "jemci_prefs"

    private var prefs: SharedPreferences? = null
    private val flows = HashMap<String, MutableStateFlow<Boolean>>()

    @Synchronized
    private fun store(context: Context): SharedPreferences {
        val existing = prefs
        if (existing != null) return existing
        val made = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        prefs = made
        return made
    }

    /** Dipanggil sekali dari Application.onCreate. */
    fun init(context: Context) {
        store(context)
    }

    @Synchronized
    fun flow(context: Context, key: String): StateFlow<Boolean> {
        val existing = flows[key]
        if (existing != null) return existing.asStateFlow()
        val initial = store(context).getBoolean(key, defaults[key] ?: false)
        val made = MutableStateFlow(initial)
        flows[key] = made
        return made.asStateFlow()
    }

    @Synchronized
    fun get(context: Context, key: String): Boolean = flow(context, key).value

    @Synchronized
    fun set(context: Context, key: String, value: Boolean) {
        store(context).edit().putBoolean(key, value).apply()
        val existing = flows[key]
        if (existing != null) existing.value = value
        else flows[key] = MutableStateFlow(value)
    }

    /** Memulihkan semua toggle ke nilai bawaan. */
    @Synchronized
    fun resetAll(context: Context) {
        val editor = store(context).edit()
        toggles.forEach { editor.remove(it.key) }
        editor.apply()
        toggles.forEach { t -> flows[t.key]?.value = t.default }
    }
}

/** Nilai satu toggle sebagai State Compose; ikut berubah saat pengaturan diubah. */
@Composable
fun rememberJemci(key: String): State<Boolean> {
    val context = LocalContext.current
    val flow = remember(key) { JemciPrefs.flow(context, key) }
    return flow.collectAsState()
}

/**
 * Menyalurkan toggle audio ke toko milik mesin pemutar.
 *
 * Dipanggil saat aplikasi mulai (menanam nilai awal) dan dari halaman pengaturan.
 */
object JemciAudio {

    private const val SEEDED = "jemci_audio_seeded_v1"

    fun seed(app: dev.jelan.jemci.JemciApplication) {
        val flag = app.getSharedPreferences("jemci_seed", Context.MODE_PRIVATE)
        if (flag.getBoolean(SEEDED, false)) return
        // Pertama kali: HD dan antrean otomatis menyala, sesuai bawaan Jemci.
        setHd(app, true)
        app.preferences.setAutoplayInfinite(true)
        flag.edit().putBoolean(SEEDED, true).apply()
    }

    fun setHd(app: dev.jelan.jemci.JemciApplication, on: Boolean) {
        app.preferences.setYoutubeQuality(
            if (on) PreferencesStore.YouTubeQuality.HIGH else PreferencesStore.YouTubeQuality.AUTO,
        )
        app.quality.set(if (on) Quality.High else Quality.Auto)
    }

    fun setCrossfade(app: dev.jelan.jemci.JemciApplication, on: Boolean) {
        app.crossfade.set(if (on) CROSSFADE_DEFAULT_SECONDS else 0)
    }
}
