package dev.jelan.jemci.ui.player

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import dev.jelan.jemci.playback.SleepTimer
import dev.jelan.jemci.ui.glass.pressable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Layar tetap menyala selama pemutar dipakai. Disimpan di sini, bukan di menu,
 * supaya pilihannya masih benar saat menu dibuka lagi.
 */
internal object JemciAwake {
    var on by mutableStateOf(false)
}

private val SheetBg = Color(0xFF0A0A0A)
private val Line = Color.White.copy(alpha = 0.12f)
private val Dim = Color(0xFFA8A8A8)

/** Alamat web sebuah lagu menurut id-nya, atau null bila tidak dikenal. */
private fun trackLink(mediaId: String?): String? {
    val id = mediaId?.takeIf { it.isNotBlank() } ?: return null
    return when {
        id.startsWith("http") -> id
        id.startsWith("ytmusic:") -> "https://music.youtube.com/watch?v=${id.substringAfterLast(':')}"
        id.startsWith("spotify:track:") -> "https://open.spotify.com/track/${id.substringAfterLast(':')}"
        else -> null
    }
}

private fun Context.activity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

private fun toast(context: Context, text: String) =
    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

/**
 * Menu titik tiga pemutar, sebagai lembar dari bawah: hitam putih, dengan
 * tombol cepat di atas dan daftar pilihan di bawahnya.
 *
 * Pilihan yang punya beberapa nilai (timer tidur, kecepatan, nada) membuka
 * barisnya sendiri di tempat, jadi tidak perlu pindah layar.
 */
@Composable
internal fun JemciMoreSheet(
    title: String,
    artist: String,
    artworkUrl: String?,
    mediaId: String?,
    speed: Float,
    pitch: Float,
    hdOn: Boolean,
    onToggleHd: () -> Unit,
    onRadio: (() -> Unit)?,
    downloadState: Int,
    downloadProgress: Float?,
    onToggleDownload: (() -> Unit)?,
    onAddToPlaylist: () -> Unit,
    onOpenAlbum: (() -> Unit)?,
    onQueue: () -> Unit,
    onLyrics: () -> Unit,
    onEffects: () -> Unit,
    onInfo: () -> Unit,
    /** Lirik lagu ini (null bila belum ada); menentukan apakah terjemahan/pelafalan ditawarkan. */
    lyrics: dev.jelan.jemci.data.Lyrics? = null,
    /** Audio lewat SDK resmi tidak melewati efek karaoke. */
    karaokeAvailable: Boolean = true,
    onSpeed: (Float) -> Unit,
    onPitch: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    fun close() {
        scope.launch {
            shown = false
            delay(240)
            onDismiss()
        }
    }
    /** Menjalankan pilihan, lalu menutup lembar. */
    fun act(block: () -> Unit) {
        block()
        close()
    }

    val link = trackLink(mediaId)
    val isYouTube = mediaId?.startsWith("ytmusic:") == true
    val none = remember { MutableInteractionSource() }

    Dialog(onDismissRequest = { close() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().clickable(interactionSource = none, indication = null) { close() }) {
            AnimatedVisibility(
                visible = shown,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(320)) { it } + fadeIn(tween(240)),
                exit = slideOutVertically(tween(240)) { it } + fadeOut(tween(200)),
            ) {
                val maxH = (LocalConfiguration.current.screenHeightDp * 0.84f).dp
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxH)
                        .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                        .background(SheetBg)
                        .border(
                            BorderStroke(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent))),
                            RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                        )
                        .clickable(interactionSource = none, indication = null) {}
                        .navigationBarsPadding(),
                ) {
                    Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.width(40.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)))
                    }
                    Column(
                        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Header(title, artist, artworkUrl)
                        Spacer(Modifier.height(8.dp))

                        // Tombol cepat.
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            QuickTile(
                                if (downloadState == 2) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                when (downloadState) {
                                    2 -> "Tersimpan"
                                    1 -> downloadProgress?.let { "${(it * 100).toInt()}%" } ?: "Mengunduh"
                                    else -> "Download"
                                },
                                Modifier.weight(1f),
                                enabled = onToggleDownload != null,
                            ) {
                                act {
                                    onToggleDownload?.invoke()
                                    toast(
                                        context,
                                        if (downloadState == 0) "Diunduh ke Unduhan offline" else "Dihapus dari Unduhan offline",
                                    )
                                }
                            }
                            QuickTile(Icons.Rounded.Radio, "Radio", Modifier.weight(1f), enabled = onRadio != null) {
                                act { onRadio?.invoke() }
                            }
                            QuickTile(Icons.Rounded.PlaylistAdd, "Playlist", Modifier.weight(1f)) { act(onAddToPlaylist) }
                            QuickTile(Icons.Rounded.Share, "Bagikan", Modifier.weight(1f)) {
                                act {
                                    val text = buildString {
                                        append(title)
                                        if (artist.isNotBlank()) append(" — $artist")
                                        link?.let { append("\n").append(it) }
                                    }
                                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                                    context.startActivity(
                                        Intent.createChooser(send, "Bagikan lagu").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Group {
                            if (onOpenAlbum != null) MenuRow(Icons.Rounded.Album, "Buka album") { act(onOpenAlbum) }
                            MenuRow(Icons.Rounded.QueueMusic, "Antrean") { act(onQueue) }
                            MenuRow(Icons.Rounded.Lyrics, "Lirik") { act(onLyrics) }
                            MenuRow(Icons.Rounded.GraphicEq, "Efek audio") { act(onEffects) }
                            MenuRow(Icons.Rounded.Info, "Info lagu") { act(onInfo) }
                        }

                        // Dipindah dari tombol bulat di panel lirik (1.0.0).
                        Group {
                            LyricsSettingsRows(lyrics, karaokeAvailable, onLyrics = { act(onLyrics) }, openSources = {
                                LyricsControls.openSources = true
                                act(onLyrics)
                            })
                        }

                        Group {
                            SleepRow()
                            SpeedRow(speed, onSpeed)
                            PitchRow(pitch, onPitch)
                        }

                        Group {
                            SwitchRow(Icons.Rounded.HighQuality, "Audio HD", "Kualitas tertinggi, lebih banyak data", hdOn) {
                                onToggleHd()
                            }
                            SwitchRow(
                                Icons.Rounded.StayCurrentPortrait,
                                "Layar tetap menyala",
                                "Layar tidak mati selama pemutar dibuka",
                                JemciAwake.on,
                            ) {
                                val next = !JemciAwake.on
                                JemciAwake.on = next
                                context.activity()?.window?.let {
                                    if (next) it.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                    else it.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                }
                            }
                        }

                        Group {
                            MenuRow(Icons.Rounded.Link, "Salin tautan", enabled = link != null) {
                                act {
                                    val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clip.setPrimaryClip(ClipData.newPlainText("Jemci link", link))
                                    toast(context, "Tautan disalin")
                                }
                            }
                            MenuRow(
                                Icons.Rounded.OpenInNew,
                                if (isYouTube) "Buka di YouTube Music" else "Buka di Spotify",
                                enabled = link != null,
                            ) {
                                act {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(link))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                }
                            }
                            MenuRow(Icons.Rounded.ContentCopy, "Salin info lagu") {
                                act {
                                    val details = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" — ")
                                    val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clip.setPrimaryClip(ClipData.newPlainText("Jemci track", details))
                                    toast(context, "Info lagu disalin")
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Bagian-bagian lembar
// ---------------------------------------------------------------------------

@Composable
private fun Header(title: String, artist: String, artworkUrl: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val shape = RoundedCornerShape(14.dp)
        Box(
            Modifier.size(58.dp).clip(shape).background(Color(0xFF1E1E1E)).border(1.dp, Line, shape),
        ) {
            if (artworkUrl != null) {
                AsyncImage(model = artworkUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
            }
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(artist, color = Dim, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun QuickTile(icon: ImageVector, label: String, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.11f), Color.White.copy(alpha = 0.04f))))
            .border(1.dp, Line, shape)
            .then(if (enabled) Modifier.pressable(onClick, pressedScale = 0.94f) else Modifier)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = Color.White.copy(alpha = if (enabled) 1f else 0.3f), modifier = Modifier.size(24.dp))
        Text(
            label,
            color = Color.White.copy(alpha = if (enabled) 0.9f else 0.3f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** Satu kotak berisi beberapa baris, dipisah garis tipis. */
@Composable
private fun Group(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = 0.05f)).border(1.dp, Line, shape),
    ) { content() }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    sub: String? = null,
    enabled: Boolean = true,
    trailing: @Composable (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = Color.White.copy(alpha = if (enabled) 1f else 0.35f)
        Icon(icon, null, tint = ink, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(label, color = ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (sub != null) Text(sub, color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 1.dp))
        }
        trailing?.invoke()
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, label: String, sub: String, on: Boolean, onToggle: () -> Unit) {
    MenuRow(
        icon, label, sub,
        trailing = {
            Switch(
                checked = on,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = Color.White,
                    checkedBorderColor = Color.White,
                    uncheckedThumbColor = Color(0xFF9A9A9A),
                    uncheckedTrackColor = Color(0xFF1C1C1C),
                    uncheckedBorderColor = Color(0xFF5A5A5A),
                ),
            )
        },
        onClick = onToggle,
    )
}

/** Baris yang membuka deretan pilihan di bawahnya. */
@Composable
private fun Expandable(
    icon: ImageVector,
    label: String,
    sub: String,
    content: @Composable () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Column {
        MenuRow(
            icon, label, sub,
            trailing = {
                Icon(
                    Icons.Rounded.ExpandMore, null, tint = Dim,
                    modifier = Modifier.size(24.dp).rotate(if (open) 180f else 0f),
                )
            },
            onClick = { open = !open },
        )
        AnimatedVisibility(open, enter = expandVertically(tween(220)) + fadeIn(), exit = shrinkVertically(tween(200)) + fadeOut()) {
            Box(Modifier.padding(start = 54.dp, end = 12.dp, bottom = 12.dp)) { content() }
        }
    }
}

@Composable
private fun Chips(options: List<Pair<String, Boolean>>, onPick: (Int) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { i, (text, selected) ->
            val shape = RoundedCornerShape(50)
            Text(
                text,
                color = if (selected) Color.Black else Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(shape)
                    .background(if (selected) Color.White else Color.Transparent)
                    .border(1.dp, if (selected) Color.White else Color.White.copy(alpha = 0.3f), shape)
                    .clickable { onPick(i) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Pilihan bernilai
// ---------------------------------------------------------------------------

@Composable
private fun SleepRow() {
    val endsAt by SleepTimer.endsAt.collectAsStateWithLifecycle()
    val chosen by SleepTimer.minutes.collectAsStateWithLifecycle()
    val atEnd by SleepTimer.atTrackEnd.collectAsStateWithLifecycle()
    var left by remember { mutableStateOf(SleepTimer.remaining()) }
    LaunchedEffect(endsAt) {
        while (endsAt != null) {
            left = SleepTimer.remaining()
            delay(1000)
        }
    }
    val sub = when {
        atEnd -> "Berhenti saat lagu selesai"
        endsAt != null -> "Berhenti ${((left ?: 0L) / 60_000L) + 1} menit lagi"
        else -> "Mati"
    }
    val lengths = listOf(15, 30, 45, 60)
    Expandable(Icons.Rounded.Bedtime, "Timer tidur", sub) {
        Chips(
            listOf("Mati" to (endsAt == null && !atEnd)) +
                lengths.map { "$it mnt" to (endsAt != null && chosen == it) } +
                listOf("Akhir lagu" to atEnd),
        ) { i ->
            when (i) {
                0 -> SleepTimer.cancel()
                lengths.size + 1 -> SleepTimer.atEndOfTrack()
                else -> SleepTimer.inMinutes(lengths[i - 1])
            }
        }
    }
}

/** Sumber lirik, terjemahan, pelafalan dan karaoke: semua yang dulu menempel di panel lirik. */
@Composable
private fun LyricsSettingsRows(
    lyrics: dev.jelan.jemci.data.Lyrics?,
    karaokeAvailable: Boolean,
    onLyrics: () -> Unit,
    openSources: () -> Unit,
) {
    val hasWords = lyrics != null
    val canRomanize = remember(lyrics) {
        dev.jelan.jemci.backend.lyrics.Romanize.available &&
            dev.jelan.jemci.backend.lyrics.Romanize.wanted(lyrics?.lines.orEmpty().map { it.text })
    }
    MenuRow(Icons.Rounded.FormatQuote, "Sumber lirik", lyrics?.source?.toString() ?: "Pilih sumber atau gaya lirik") {
        openSources()
    }
    if (hasWords) {
        SwitchRow(
            Icons.Rounded.Translate,
            "Terjemahan lirik",
            if (LyricsControls.translating) "Sedang menerjemahkan…" else "Artinya tampil di bawah tiap baris",
            LyricsControls.translated,
        ) { LyricsControls.translated = !LyricsControls.translated }
        if (canRomanize) {
            SwitchRow(
                Icons.Rounded.RecordVoiceOver,
                "Pelafalan",
                "Lafal huruf Latin di bawah tiap baris",
                LyricsControls.romanized,
            ) { LyricsControls.romanized = !LyricsControls.romanized }
        }
    }
    if (karaokeAvailable) {
        val karaoke by dev.jelan.jemci.playback.AudioEffects.karaoke.collectAsStateWithLifecycle()
        val steps = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        Expandable(
            Icons.Rounded.Mic,
            "Karaoke",
            if (karaoke <= 0f) "Mati" else "Vokal dikecilkan ${(karaoke * 100).roundToInt()}%",
        ) {
            Chips(steps.map { (if (it == 0f) "Mati" else "${(it * 100).roundToInt()}%") to (abs(it - karaoke) < 0.01f) }) {
                dev.jelan.jemci.playback.AudioEffects.setKaraoke(steps[it])
            }
        }
    }
}

@Composable
private fun SpeedRow(speed: Float, onSpeed: (Float) -> Unit) {
    val steps = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
    Expandable(Icons.Rounded.Speed, "Kecepatan", "${speed}x") {
        Chips(steps.map { "${it}x" to (abs(it - speed) < 0.01f) }) { onSpeed(steps[it]) }
    }
}

@Composable
private fun PitchRow(pitch: Float, onPitch: (Float) -> Unit) {
    val current = (12f * log2(pitch)).roundToInt()
    val steps = (-4..4).toList()
    Expandable(
        Icons.Rounded.Tune,
        "Nada",
        if (current == 0) "Asli" else (if (current > 0) "+$current" else "$current") + " nada",
    ) {
        Chips(steps.map { (if (it > 0) "+$it" else "$it") to (it == current) }) {
            onPitch(2f.pow(steps[it] / 12f))
        }
    }
}
