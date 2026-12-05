package dev.jelan.jemci.island

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Gaya latar kapsul dan kartu. */
enum class IslandStyle(val label: String) {
    KLASIK("Klasik"),
    KACA("Kaca"),
    BERWARNA("Berwarna"),
}

/** Bentuk sampul album. */
enum class ArtShape(val label: String) {
    ROUNDED("Persegi membulat"),
    CIRCLE("Lingkaran"),
    SQUARE("Persegi"),
}

/** Apa yang digambar di kapsul ringkas. */
enum class CapsuleContent(val label: String) {
    ARTWORK_EQ("Sampul dan equalizer"),
    ARTWORK("Sampul saja"),
    EQ("Equalizer saja"),
    ARTWORK_TITLE("Sampul dan judul"),
    ARTWORK_LYRICS("Sampul dan lirik"),
}

/** Cara kapsul diletakkan. */
enum class IslandPosition(val label: String) {
    FLOATING("Mengambang"),
    CAMERA("Menempel di kamera"),
}

enum class EqStyle(val label: String) {
    BARS("Batang"),
    WAVE("Gelombang"),
    DOTS("Titik"),
}

enum class CardLayout(val label: String) {
    CARD("Kartu"),
    COMPACT("Ringkas"),
}

enum class ButtonStyle(val label: String) {
    FILLED("Terisi"),
    OUTLINE("Garis"),
}

enum class TapAction(val label: String) {
    EXPAND("Perluas"),
    OPEN_APP("Buka Jemci"),
    PLAY_PAUSE("Putar / jeda"),
    NONE("Tidak ada"),
}

enum class LongPressAction(val label: String) {
    DRAG("Seret untuk memindahkan"),
    OPEN_APP("Buka Jemci"),
    NEXT("Lagu berikutnya"),
    NONE("Tidak ada"),
}

/** Preset yang menimpa banyak pengaturan sekaligus. */
enum class IslandPreset(val label: String) {
    IPHONE("iPhone"),
    KACA("Kaca"),
    BERWARNA("Berwarna"),
    MINIMALIS("Minimalis"),
    CAIR("Cair"),
    NEON("Neon"),
}

/**
 * Semua pengaturan Dynamic Island.
 *
 * Warna disimpan sebagai ARGB Int; 0 berarti "otomatis" (ikut sampul).
 */
data class IslandConfig(
    val enabled: Boolean = false,
    val preset: IslandPreset = IslandPreset.IPHONE,

    // ---- Tampilan ----
    val style: IslandStyle = IslandStyle.KLASIK,
    val cornerPct: Int = 100,
    val opacityPct: Int = 100,
    val textColor: Int = 0,
    val accentColor: Int = 0,
    /** 0 = otomatis. */
    val borderWidthTenthDp: Int = 0,
    val borderColor: Int = 0,
    val glow: Boolean = false,
    val glowIntensityPct: Int = 60,
    val glowColor: Int = 0,
    val artShape: ArtShape = ArtShape.ROUNDED,

    // ---- Kapsul ringkas ----
    val capsuleWidthDp: Int = 190,
    val capsuleHeightDp: Int = 38,
    val positionMode: IslandPosition = IslandPosition.FLOATING,
    val content: CapsuleContent = CapsuleContent.ARTWORK_EQ,
    val lyricsFitCamera: Boolean = false,
    val cameraGapDp: Int = 36,
    val eqStyle: EqStyle = EqStyle.BARS,
    val eqColor: Int = 0,

    // ---- Kartu diperluas ----
    val cardLayout: CardLayout = CardLayout.CARD,
    val cardWidthDp: Int = 344,
    val cardSameCorner: Boolean = true,
    val artSizePct: Int = 100,
    val textSizePct: Int = 100,
    val showArtist: Boolean = true,
    val showProgress: Boolean = true,
    val showLyrics: Boolean = true,
    val showButtons: Boolean = true,
    val buttonStyle: ButtonStyle = ButtonStyle.FILLED,

    // ---- Perilaku ----
    /** 0 = tidak pernah ciut sendiri. */
    val autoCollapseSec: Int = 4,
    val tapAction: TapAction = TapAction.EXPAND,
    val longPressAction: LongPressAction = LongPressAction.DRAG,
    val haptics: Boolean = true,

    // ---- Posisi dan ukuran ----
    /** Pusat kapsul sebagai pecahan lebar layar, 0..1. */
    val horizontal: Float = 0.5f,
    val nudgeDp: Int = 0,
    /** Jarak dari bawah bilah status. Boleh negatif supaya bisa menimpa lubang kamera. */
    val topGapDp: Int = 6,
    val sizePct: Int = 100,
) {
    /** Preset ini tidak mengubah on/off, posisi, atau perilaku, hanya penampilan. */
    fun withPreset(p: IslandPreset): IslandConfig {
        val base = copy(
            preset = p,
            style = IslandStyle.KLASIK,
            cornerPct = 100,
            opacityPct = 100,
            textColor = 0,
            accentColor = 0,
            borderWidthTenthDp = 0,
            borderColor = 0,
            glow = false,
            glowIntensityPct = 60,
            glowColor = 0,
            artShape = ArtShape.ROUNDED,
            capsuleWidthDp = 190,
            capsuleHeightDp = 38,
            content = CapsuleContent.ARTWORK_EQ,
            eqStyle = EqStyle.BARS,
            eqColor = 0,
            cardLayout = CardLayout.CARD,
            cardSameCorner = true,
            showArtist = true,
            showProgress = true,
            showLyrics = true,
            showButtons = true,
            buttonStyle = ButtonStyle.FILLED,
        )
        return when (p) {
            IslandPreset.IPHONE -> base
            IslandPreset.KACA -> base.copy(
                style = IslandStyle.KACA,
                opacityPct = 78,
                glow = false,
                borderWidthTenthDp = 8,
                borderColor = 0x4DFFFFFF,
                cornerPct = 85,
            )
            IslandPreset.BERWARNA -> base.copy(
                glow = true,
                style = IslandStyle.BERWARNA,
                glowIntensityPct = 70,
                cornerPct = 90,
            )
            IslandPreset.MINIMALIS -> base.copy(
                capsuleWidthDp = 140,
                capsuleHeightDp = 32,
                content = CapsuleContent.ARTWORK,
                glow = false,
                showLyrics = false,
                showProgress = false,
                cardLayout = CardLayout.COMPACT,
                buttonStyle = ButtonStyle.OUTLINE,
                cornerPct = 70,
            )
            IslandPreset.CAIR -> base.copy(
                glow = true,
                style = IslandStyle.KACA,
                opacityPct = 85,
                cornerPct = 100,
                glowIntensityPct = 90,
                artShape = ArtShape.CIRCLE,
                eqStyle = EqStyle.WAVE,
            )
            IslandPreset.NEON -> base.copy(
                glow = true,
                borderWidthTenthDp = 20,
                borderColor = 0xFF00E5FF.toInt(),
                glowIntensityPct = 100,
                glowColor = 0xFF00E5FF.toInt(),
                accentColor = 0xFF00E5FF.toInt(),
                eqStyle = EqStyle.WAVE,
                eqColor = 0xFF00E5FF.toInt(),
                cornerPct = 60,
                buttonStyle = ButtonStyle.OUTLINE,
            )
        }
    }
}

/**
 * Penyimpanan pengaturan Dynamic Island.
 *
 * Satu SharedPreferences, satu StateFlow. Dibaca oleh halaman pengaturan (untuk
 * pratinjau langsung) dan oleh [IslandController] (untuk overlay yang sebenarnya),
 * jadi mengubah slider langsung terlihat di layar.
 */
object IslandStore {

    private const val FILE = "jemci_island"

    private var prefs: SharedPreferences? = null
    private val _config = MutableStateFlow(IslandConfig())
    val config: StateFlow<IslandConfig> = _config.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        prefs = p
        // Sekali saja: pindahkan pengaturan lama ke tampilan hitam AMOLED yang baru.
        if (p.getInt("designVersion", 1) < 2) {
            val amoled = read(p).withPreset(IslandPreset.IPHONE)
            write(p, amoled)
            p.edit().putInt("designVersion", 2).apply()
        }
        if (p.getInt("designVersion", 1) < 3) {
            write(p, read(p).copy(cardWidthDp = 344, sizePct = 100, textSizePct = 100, artSizePct = 100, cornerPct = 100, cardLayout = CardLayout.CARD))
            p.edit().putInt("designVersion", 3).apply()
        }
        _config.value = read(p)
    }

    @Synchronized
    fun update(context: Context, change: (IslandConfig) -> IslandConfig) {
        init(context)
        val next = change(_config.value)
        if (next == _config.value) return
        _config.value = next
        write(prefs!!, next)
    }

    @Synchronized
    fun reset(context: Context) {
        init(context)
        val keepEnabled = _config.value.enabled
        val next = IslandConfig(enabled = keepEnabled)
        _config.value = next
        write(prefs!!, next)
    }

    // ---- baca / tulis ----

    private inline fun <reified E : Enum<E>> SharedPreferences.enum(key: String, default: E): E =
        getString(key, null)?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default

    private fun read(p: SharedPreferences): IslandConfig {
        val d = IslandConfig()
        return IslandConfig(
            enabled = p.getBoolean("enabled", d.enabled),
            preset = p.enum("preset", d.preset),
            style = p.enum("style", d.style),
            cornerPct = p.getInt("cornerPct", d.cornerPct),
            opacityPct = p.getInt("opacityPct", d.opacityPct),
            textColor = p.getInt("textColor", d.textColor),
            accentColor = p.getInt("accentColor", d.accentColor),
            borderWidthTenthDp = p.getInt("borderWidthTenthDp", d.borderWidthTenthDp),
            borderColor = p.getInt("borderColor", d.borderColor),
            glow = p.getBoolean("glow", d.glow),
            glowIntensityPct = p.getInt("glowIntensityPct", d.glowIntensityPct),
            glowColor = p.getInt("glowColor", d.glowColor),
            artShape = p.enum("artShape", d.artShape),
            capsuleWidthDp = p.getInt("capsuleWidthDp", d.capsuleWidthDp),
            capsuleHeightDp = p.getInt("capsuleHeightDp", d.capsuleHeightDp),
            positionMode = p.enum("positionMode", d.positionMode),
            content = p.enum("content", d.content),
            lyricsFitCamera = p.getBoolean("lyricsFitCamera", d.lyricsFitCamera),
            cameraGapDp = p.getInt("cameraGapDp", d.cameraGapDp),
            eqStyle = p.enum("eqStyle", d.eqStyle),
            eqColor = p.getInt("eqColor", d.eqColor),
            cardLayout = p.enum("cardLayout", d.cardLayout),
            cardWidthDp = p.getInt("cardWidthDp", d.cardWidthDp),
            cardSameCorner = p.getBoolean("cardSameCorner", d.cardSameCorner),
            artSizePct = p.getInt("artSizePct", d.artSizePct),
            textSizePct = p.getInt("textSizePct", d.textSizePct),
            showArtist = p.getBoolean("showArtist", d.showArtist),
            showProgress = p.getBoolean("showProgress", d.showProgress),
            showLyrics = p.getBoolean("showLyrics", d.showLyrics),
            showButtons = p.getBoolean("showButtons", d.showButtons),
            buttonStyle = p.enum("buttonStyle", d.buttonStyle),
            autoCollapseSec = p.getInt("autoCollapseSec", d.autoCollapseSec),
            tapAction = p.enum("tapAction", d.tapAction),
            longPressAction = p.enum("longPressAction", d.longPressAction),
            haptics = p.getBoolean("haptics", d.haptics),
            horizontal = p.getFloat("horizontal", d.horizontal),
            nudgeDp = p.getInt("nudgeDp", d.nudgeDp),
            topGapDp = p.getInt("topGapDp", d.topGapDp),
            sizePct = p.getInt("sizePct", d.sizePct),
        )
    }

    private fun write(p: SharedPreferences, c: IslandConfig) {
        p.edit()
            .putBoolean("enabled", c.enabled)
            .putString("preset", c.preset.name)
            .putString("style", c.style.name)
            .putInt("cornerPct", c.cornerPct)
            .putInt("opacityPct", c.opacityPct)
            .putInt("textColor", c.textColor)
            .putInt("accentColor", c.accentColor)
            .putInt("borderWidthTenthDp", c.borderWidthTenthDp)
            .putInt("borderColor", c.borderColor)
            .putBoolean("glow", c.glow)
            .putInt("glowIntensityPct", c.glowIntensityPct)
            .putInt("glowColor", c.glowColor)
            .putString("artShape", c.artShape.name)
            .putInt("capsuleWidthDp", c.capsuleWidthDp)
            .putInt("capsuleHeightDp", c.capsuleHeightDp)
            .putString("positionMode", c.positionMode.name)
            .putString("content", c.content.name)
            .putBoolean("lyricsFitCamera", c.lyricsFitCamera)
            .putInt("cameraGapDp", c.cameraGapDp)
            .putString("eqStyle", c.eqStyle.name)
            .putInt("eqColor", c.eqColor)
            .putString("cardLayout", c.cardLayout.name)
            .putInt("cardWidthDp", c.cardWidthDp)
            .putBoolean("cardSameCorner", c.cardSameCorner)
            .putInt("artSizePct", c.artSizePct)
            .putInt("textSizePct", c.textSizePct)
            .putBoolean("showArtist", c.showArtist)
            .putBoolean("showProgress", c.showProgress)
            .putBoolean("showLyrics", c.showLyrics)
            .putBoolean("showButtons", c.showButtons)
            .putString("buttonStyle", c.buttonStyle.name)
            .putInt("autoCollapseSec", c.autoCollapseSec)
            .putString("tapAction", c.tapAction.name)
            .putString("longPressAction", c.longPressAction.name)
            .putBoolean("haptics", c.haptics)
            .putFloat("horizontal", c.horizontal)
            .putInt("nudgeDp", c.nudgeDp)
            .putInt("topGapDp", c.topGapDp)
            .putInt("sizePct", c.sizePct)
            .apply()
    }
}
