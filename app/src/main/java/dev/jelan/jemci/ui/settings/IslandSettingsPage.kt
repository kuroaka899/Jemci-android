package dev.jelan.jemci.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jelan.jemci.island.ArtShape
import dev.jelan.jemci.island.ButtonStyle
import dev.jelan.jemci.island.CapsuleContent
import dev.jelan.jemci.island.CardLayout
import dev.jelan.jemci.island.EqStyle
import dev.jelan.jemci.island.IslandActions
import dev.jelan.jemci.island.IslandBridge
import dev.jelan.jemci.island.IslandConfig
import dev.jelan.jemci.island.IslandHost
import dev.jelan.jemci.island.IslandNow
import dev.jelan.jemci.island.IslandPosition
import dev.jelan.jemci.island.IslandPreset
import dev.jelan.jemci.island.IslandStore
import dev.jelan.jemci.island.IslandStyle
import dev.jelan.jemci.island.IslandSurface
import dev.jelan.jemci.island.LongPressAction
import dev.jelan.jemci.island.TapAction
import dev.jelan.jemci.ui.theme.Ink
import dev.jelan.jemci.ui.theme.InkDim
import kotlin.math.roundToInt

/**
 * Halaman "Dynamic Island": kapsul musik yang melayang di atas aplikasi lain.
 *
 * Semua pilihan ditulis ke [IslandStore], yang juga dibaca overlay yang sebenarnya
 * dan dua pratinjau di halaman ini, jadi setiap geseran langsung terlihat.
 */
@Composable
internal fun IslandSettingsPage(
    contentPadding: PaddingValues,
    header: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val config by IslandStore.config.collectAsStateWithLifecycle()
    val set: ((IslandConfig) -> IslandConfig) -> Unit = { change -> IslandStore.update(context, change) }

    // Izin dibaca ulang tiap kembali dari layar izin sistem.
    var allowed by remember { mutableStateOf(IslandHost.canDraw(context)) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) allowed = IslandHost.canDraw(context)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val askPermission: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
            )
        }
    }

    var previewOpen by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    val close = { dialog = null }

    fun <T> pick(title: String, options: List<Pair<String, T>>, current: T, apply: (T) -> Unit) {
        dialog = {
            PickerDialog(title, options, current, { apply(it); close() }, close)
        }
    }

    fun color(title: String, current: Int, autoLabel: String, apply: (Int) -> Unit) {
        dialog = {
            ColorDialog(title, current, autoLabel, { apply(it); close() }, close)
        }
    }

    fun colorName(value: Int, auto: String) = if (value == 0) auto else "Kustom"

    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 32.dp,
        ),
    ) {
        item("head") { header() }

        // ---- Dynamic Island ----
        item("island") {
            Section("Dynamic Island") {
                SwitchRow(
                    Icons.Outlined.Smartphone, "Tampilkan Dynamic Island",
                    "Musik tetap terlihat saat kamu di aplikasi lain", config.enabled,
                ) { on ->
                    set { it.copy(enabled = on) }
                    if (on && !allowed) askPermission()
                }
                ValueRow(
                    if (allowed) Icons.Filled.Check else Icons.Outlined.TouchApp,
                    "Tampilkan di atas aplikasi lain",
                    if (allowed) "Diizinkan" else "Belum diizinkan, ketuk untuk mengizinkan",
                    askPermission, last = true,
                )
            }
        }

        // ---- Preset ----
        item("preset") {
            Section("Preset") {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Text(config.preset.label, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text("Ketuk untuk menerapkan", color = InkDim, fontSize = 13.sp)
                    Row(
                        Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        IslandPreset.entries.forEach { preset ->
                            val on = preset == config.preset
                            Text(
                                preset.label,
                                color = if (on) Color.Black else Ink,
                                fontSize = 15.sp,
                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (on) Color.White else Color.White.copy(alpha = 0.1f))
                                    .clickable { set { it.withPreset(preset) } }
                                    .padding(horizontal = 22.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }
        }

        // ---- Pratinjau ----
        item("preview") {
            Label("Di layar")
            PreviewBox(Modifier.height(230.dp)) { widthDp ->
                IslandSurface(
                    config = config,
                    now = IslandNow.Sample,
                    expanded = previewOpen,
                    actions = IslandActions(),
                    maxWidthDp = widthDp,
                    modifier = Modifier.clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {
                        previewOpen = !previewOpen
                    },
                )
            }
            Label("Kartu diperluas")
            PreviewBox(Modifier) { widthDp ->
                IslandSurface(
                    config = config,
                    now = IslandNow.Sample,
                    expanded = true,
                    actions = IslandActions(),
                    maxWidthDp = widthDp,
                )
            }
        }

        // ---- Tampilan ----
        item("look") {
            Section("Tampilan") {
                ValueRow(Icons.Outlined.Palette, "Gaya", config.style.label, {
                    pick("Gaya", IslandStyle.entries.map { it.label to it }, config.style) { v -> set { it.copy(style = v) } }
                })
                SliderRow(Icons.Outlined.Crop, "Kelengkungan sudut", "${config.cornerPct}%", config.cornerPct, 0..100) { v -> set { it.copy(cornerPct = v) } }
                SliderRow(Icons.Outlined.Opacity, "Opasitas", "${config.opacityPct}%", config.opacityPct, 20..100) { v -> set { it.copy(opacityPct = v) } }
                ValueRow(Icons.Outlined.Palette, "Warna teks", colorName(config.textColor, "Otomatis"), {
                    color("Warna teks", config.textColor, "Otomatis") { v -> set { it.copy(textColor = v) } }
                })
                ValueRow(Icons.Outlined.Palette, "Warna aksen", colorName(config.accentColor, "Otomatis") + " \u00B7 Equalizer, bilah progres, dan pendar", {
                    color("Warna aksen", config.accentColor, "Otomatis") { v -> set { it.copy(accentColor = v) } }
                })
                SliderRow(
                    Icons.Outlined.Crop, "Tebal garis tepi",
                    if (config.borderWidthTenthDp == 0) "Otomatis" else "%.1f dp".format(config.borderWidthTenthDp / 10f),
                    config.borderWidthTenthDp, 0..40,
                ) { v -> set { it.copy(borderWidthTenthDp = v) } }
                ValueRow(Icons.Outlined.Palette, "Warna garis tepi", colorName(config.borderColor, "Otomatis"), {
                    color("Warna garis tepi", config.borderColor, "Otomatis") { v -> set { it.copy(borderColor = v) } }
                })
                SwitchRow(Icons.Outlined.Opacity, "Pendar", "Cahaya lembut di sekitar kartu", config.glow) { v -> set { it.copy(glow = v) } }
                SliderRow(Icons.Outlined.Tune, "Intensitas pendar", "${config.glowIntensityPct}%", config.glowIntensityPct, 0..100) { v -> set { it.copy(glowIntensityPct = v) } }
                ValueRow(Icons.Outlined.Palette, "Warna pendar", colorName(config.glowColor, "Warna sampul"), {
                    color("Warna pendar", config.glowColor, "Warna sampul") { v -> set { it.copy(glowColor = v) } }
                })
                ValueRow(Icons.Outlined.Album, "Bentuk sampul", config.artShape.label, {
                    pick("Bentuk sampul", ArtShape.entries.map { it.label to it }, config.artShape) { v -> set { it.copy(artShape = v) } }
                }, last = true)
            }
        }

        // ---- Kapsul ringkas ----
        item("capsule") {
            Section("Kapsul ringkas") {
                SliderRow(Icons.Outlined.OpenInFull, "Lebar", "${config.capsuleWidthDp} dp", config.capsuleWidthDp, 100..280) { v -> set { it.copy(capsuleWidthDp = v) } }
                SliderRow(Icons.Outlined.Tune, "Tinggi", "${config.capsuleHeightDp} dp", config.capsuleHeightDp, 28..64) { v -> set { it.copy(capsuleHeightDp = v) } }
                ValueRow(Icons.Outlined.CenterFocusStrong, "Posisi", config.positionMode.label, {
                    pick("Posisi", IslandPosition.entries.map { it.label to it }, config.positionMode) { v -> set { it.copy(positionMode = v) } }
                })
                ValueRow(Icons.Outlined.ChatBubbleOutline, "Isi", config.content.label, {
                    pick("Isi", CapsuleContent.entries.map { it.label to it }, config.content) { v -> set { it.copy(content = v) } }
                })
                SwitchRow(Icons.Outlined.ChatBubbleOutline, "Sesuaikan lirik dengan kamera", null, config.lyricsFitCamera) { v -> set { it.copy(lyricsFitCamera = v) } }
                SliderRow(Icons.Outlined.Tune, "Lebar celah kamera", "${config.cameraGapDp} dp", config.cameraGapDp, 12..90) { v -> set { it.copy(cameraGapDp = v) } }
                ValueRow(Icons.Outlined.GraphicEq, "Gaya equalizer", config.eqStyle.label, {
                    pick("Gaya equalizer", EqStyle.entries.map { it.label to it }, config.eqStyle) { v -> set { it.copy(eqStyle = v) } }
                })
                ValueRow(Icons.Outlined.Tune, "Warna equalizer", colorName(config.eqColor, "Warna sampul"), {
                    color("Warna equalizer", config.eqColor, "Warna sampul") { v -> set { it.copy(eqColor = v) } }
                }, last = true)
            }
        }

        // ---- Kartu diperluas ----
        item("card") {
            Section("Kartu diperluas") {
                ValueRow(Icons.Outlined.GridView, "Tata letak", config.cardLayout.label, {
                    pick("Tata letak", CardLayout.entries.map { it.label to it }, config.cardLayout) { v -> set { it.copy(cardLayout = v) } }
                })
                SliderRow(Icons.Outlined.OpenInFull, "Lebar kartu", "${config.cardWidthDp} dp", config.cardWidthDp, 260..400) { v -> set { it.copy(cardWidthDp = v) } }
                SwitchRow(Icons.Outlined.Crop, "Sudut sama dengan kapsul", null, config.cardSameCorner) { v -> set { it.copy(cardSameCorner = v) } }
                SliderRow(Icons.Outlined.Album, "Ukuran sampul", "${config.artSizePct}%", config.artSizePct, 60..140) { v -> set { it.copy(artSizePct = v) } }
                SliderRow(Icons.Outlined.ChatBubbleOutline, "Ukuran teks", "${config.textSizePct}%", config.textSizePct, 80..130) { v -> set { it.copy(textSizePct = v) } }
                SwitchRow(Icons.Outlined.MusicNote, "Tampilkan artis", null, config.showArtist) { v -> set { it.copy(showArtist = v) } }
                SwitchRow(Icons.Outlined.Tune, "Tampilkan bilah progres", "Dengan waktu berjalan dan sisa waktu", config.showProgress) { v -> set { it.copy(showProgress = v) } }
                SwitchRow(Icons.Outlined.ChatBubbleOutline, "Tampilkan lirik", null, config.showLyrics) { v -> set { it.copy(showLyrics = v) } }
                SwitchRow(Icons.Outlined.PlayArrow, "Tampilkan tombol", null, config.showButtons) { v -> set { it.copy(showButtons = v) } }
                ValueRow(Icons.Outlined.PlayArrow, "Gaya tombol", config.buttonStyle.label, {
                    pick("Gaya tombol", ButtonStyle.entries.map { it.label to it }, config.buttonStyle) { v -> set { it.copy(buttonStyle = v) } }
                }, last = true)
            }
        }

        // ---- Perilaku ----
        item("behaviour") {
            Section("Perilaku") {
                SliderRow(
                    Icons.Outlined.Timer, "Ciutkan setelah",
                    if (config.autoCollapseSec == 0) "Tidak pernah" else "${config.autoCollapseSec} dtk",
                    config.autoCollapseSec, 0..15,
                ) { v -> set { it.copy(autoCollapseSec = v) } }
                ValueRow(Icons.Outlined.Smartphone, "Ketuk kapsul", config.tapAction.label, {
                    pick("Ketuk kapsul", TapAction.entries.map { it.label to it }, config.tapAction) { v -> set { it.copy(tapAction = v) } }
                })
                ValueRow(Icons.Outlined.OpenWith, "Tekan lama kapsul", config.longPressAction.label, {
                    pick("Tekan lama kapsul", LongPressAction.entries.map { it.label to it }, config.longPressAction) { v -> set { it.copy(longPressAction = v) } }
                })
                SwitchRow(Icons.Outlined.Vibration, "Umpan balik getar", null, config.haptics, last = true) { v -> set { it.copy(haptics = v) } }
            }
        }

        // ---- Posisi dan ukuran ----
        item("position") {
            val view = LocalView.current
            Section("Posisi dan ukuran") {
                ValueRow(Icons.Outlined.Smartphone, "Atur di layar", "Seret ke tempat yang kamu mau", {
                    if (!allowed) {
                        askPermission()
                    } else {
                        set { it.copy(enabled = true) }
                        IslandBridge.placement.value = true
                        Toast.makeText(context, "Seret kapsul di layar, lalu ketuk Selesai", Toast.LENGTH_LONG).show()
                    }
                })
                val h = (config.horizontal * 100).roundToInt()
                SliderRow(Icons.Outlined.OpenWith, "Posisi horizontal", if (h in 48..52) "Tengah" else "$h%", h, 0..100) { v ->
                    set { it.copy(horizontal = v / 100f, positionMode = IslandPosition.FLOATING) }
                }
                SliderRow(Icons.Outlined.OpenWith, "Geser halus ke samping", "${config.nudgeDp} dp", config.nudgeDp, -100..100) { v -> set { it.copy(nudgeDp = v) } }
                SliderRow(Icons.Outlined.Tune, "Jarak dari bilah status", "${config.topGapDp} dp", config.topGapDp.coerceIn(0, 60), 0..60) { v -> set { it.copy(topGapDp = v, positionMode = IslandPosition.FLOATING) } }
                SliderRow(
                    Icons.Outlined.Smartphone, "Ukuran",
                    when { config.sizePct < 90 -> "Kecil"; config.sizePct <= 110 -> "Normal"; else -> "Besar" },
                    config.sizePct, 70..150,
                ) { v -> set { it.copy(sizePct = if (v in 95..105) 100 else v) } }
                ValueRow(Icons.Outlined.CenterFocusStrong, "Pas ke kamera depan", "Menempatkannya tepat di lubang kamera", {
                    val hasCutout = Build.VERSION.SDK_INT >= 28 &&
                        view.rootWindowInsets?.displayCutout?.boundingRects?.any { it.top <= 4 } == true
                    if (hasCutout) {
                        set { it.copy(positionMode = IslandPosition.CAMERA) }
                    } else {
                        Toast.makeText(context, "Ponsel ini tidak melaporkan lubang kamera di layar", Toast.LENGTH_LONG).show()
                    }
                })
                ValueRow(Icons.Outlined.RestartAlt, "Atur ulang posisi", "Kembali ke tengah, di bawah bilah status", {
                    set { it.copy(horizontal = 0.5f, nudgeDp = 0, topGapDp = 6, positionMode = IslandPosition.FLOATING) }
                }, last = true)
            }
        }

        item("reset") {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Pulihkan semua ke bawaan",
                    color = Ink,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Ink.copy(alpha = 0.1f))
                        .clickable { IslandStore.reset(context) }
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                )
            }
        }
    }

    dialog?.invoke()
}

// ---------------------------------------------------------------------------
// Potongan halaman
// ---------------------------------------------------------------------------

@Composable
private fun Label(text: String) {
    Text(text, color = InkDim, fontSize = 13.sp, modifier = Modifier.padding(start = 34.dp, top = 14.dp, bottom = 6.dp))
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Label(title)
    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF1C1C1E))
            .animateContentSize(),
    ) { content() }
}

private val TileColors = listOf(
    Color(0xFF0A84FF), Color(0xFF30D158), Color(0xFFFF9F0A),
    Color(0xFFFF375F), Color(0xFFBF5AF2), Color(0xFF5E5CE6),
)

@Composable
private fun PreviewBox(modifier: Modifier, content: @Composable (widthDp: Float) -> Unit) {
    val shape = RoundedCornerShape(30.dp)
    BoxWithConstraints(
        modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF7B6CFF), Color(0xFFC64BE8), Color(0xFF2A0A8F))))
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        content(maxWidth.value)
    }
}

@Composable
private fun RowShell(icon: ImageVector, last: Boolean, onClick: (() -> Unit)?, content: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(TileColors[(icon.name.hashCode() and Int.MAX_VALUE) % TileColors.size]),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(19.dp)) }
        Box(Modifier.weight(1f).padding(start = 13.dp)) { content() }
    }
    if (!last) Box(Modifier.padding(start = 59.dp).fillMaxWidth().height(0.75.dp).background(Ink.copy(alpha = 0.08f)))
}

@Composable
private fun ValueRow(icon: ImageVector, title: String, value: String, onClick: () -> Unit, last: Boolean = false) {
    RowShell(icon, last, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(value, color = InkDim, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Filled.ChevronRight, null, tint = InkDim)
        }
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    last: Boolean = false,
    onChange: (Boolean) -> Unit,
) {
    RowShell(icon, last, { onChange(!checked) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                if (subtitle != null) Text(subtitle, color = InkDim, fontSize = 13.sp)
            }
            Switch(
                checked = checked,
                onCheckedChange = onChange,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = Color(0xFF30D158),
                    checkedThumbColor = Color.White,
                    checkedBorderColor = Color.Transparent,
                    uncheckedTrackColor = Color.White.copy(alpha = 0.16f),
                    uncheckedThumbColor = Color.White.copy(alpha = 0.8f),
                    uncheckedBorderColor = Color.Transparent,
                ),
            )
        }
    }
}

@Composable
private fun SliderRow(
    icon: ImageVector,
    title: String,
    valueText: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
) {
    RowShell(icon, last = false, onClick = null) {
        Column {
            Text(title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(valueText, color = InkDim, fontSize = 13.sp)
            Slider(
                value = value.toFloat().coerceIn(range.first.toFloat(), range.last.toFloat()),
                onValueChange = { onChange(it.roundToInt()) },
                valueRange = range.first.toFloat()..range.last.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color(0xFF0A84FF),
                    inactiveTrackColor = Color.White.copy(alpha = 0.2f),
                ),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Dialog
// ---------------------------------------------------------------------------

@Composable
private fun <T> PickerDialog(
    title: String,
    options: List<Pair<String, T>>,
    current: T,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1E),
        title = { Text(title, color = Color.White) },
        text = {
            Column {
                options.forEach { (label, value) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onPick(value) }.padding(vertical = 12.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, color = Color.White, fontSize = 17.sp, modifier = Modifier.weight(1f))
                        if (value == current) Icon(Icons.Filled.Check, null, tint = Color.White)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = Color.White) } },
    )
}

private val Swatches = listOf(
    0xFFFFFFFF, 0xFF000000, 0xFFFF5252, 0xFFFF9800, 0xFFFFD740,
    0xFF69F0AE, 0xFF00E5FF, 0xFF448AFF, 0xFFB388FF, 0xFFFF80AB,
).map { it.toInt() }

@Composable
private fun ColorDialog(
    title: String,
    current: Int,
    autoLabel: String,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1E),
        title = { Text(title, color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = if (current == 0) 0.24f else 0.08f))
                        .clickable { onPick(0) }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) { Text(autoLabel, color = Color.White, fontSize = 16.sp) }
                Swatches.chunked(5).forEach { rowColors ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        rowColors.forEach { argb ->
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(if (argb == current) 3.dp else 1.dp, if (argb == current) Color(0xFF8E6BFF) else Color.White.copy(alpha = 0.3f), CircleShape)
                                    .clickable { onPick(argb) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = Color.White) } },
    )
}
