package dev.jelan.jemci.ui.jemci

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.jelan.jemci.data.CatalogTrack
import dev.jelan.jemci.data.JemciPrefs
import dev.jelan.jemci.data.rememberJemci
import dev.jelan.jemci.ui.components.Artwork
import dev.jelan.jemci.ui.glass.pressable
import dev.jelan.jemci.ui.theme.Ink
import dev.jelan.jemci.ui.theme.InkDim
import kotlinx.coroutines.delay

/** Muncul pelan dari bawah, berurutan menurut [index]; mati bila toggle "Animasi halus" off. */
@Composable
fun Modifier.jemciAppear(index: Int): Modifier {
    val enabled by rememberJemci(JemciPrefs.ANIMATIONS)
    if (!enabled) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((index.coerceIn(0, 8) * 12).toLong())
        progress.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 22.dp.toPx()
    }
}

/** Getar kecil bila toggle "Getar halus" menyala. */
@Composable
fun rememberJemciTick(): () -> Unit {
    val on by rememberJemci(JemciPrefs.HAPTICS)
    val haptic = LocalHapticFeedback.current
    return remember(on, haptic) { { if (on) haptic.performHapticFeedback(HapticFeedbackType.LongPress) } }
}

/**
 * Satu baris lagu bergaya "Global Top 20": angka peringkat, cover, judul, artis,
 * hati, titik tiga. Tanpa garis pemisah, jarak longgar.
 */
@Composable
fun JemciTrackRow(
    track: CatalogTrack,
    rank: Int?,
    thumb: Dp,
    liked: Boolean,
    onLike: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val compact by rememberJemci(JemciPrefs.COMPACT_ROWS)
    val numbers by rememberJemci(JemciPrefs.RANK_NUMBERS)
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .pressable(onClick, pressedScale = 0.985f)
            .padding(horizontal = 14.dp, vertical = if (compact) 5.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rank != null && numbers) {
            Text(
                "$rank",
                modifier = Modifier.width(30.dp),
                textAlign = TextAlign.Center,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
                maxLines = 1,
            )
            Box(Modifier.width(8.dp))
        }
        Artwork(
            url = track.artworkUrl,
            title = track.name,
            modifier = Modifier.size(thumb),
            corner = 12.dp,
            decodeSize = thumb,
        )
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(track.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, fontSize = 12.sp, color = InkDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onLike) {
            Icon(
                if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = "Suka",
                tint = if (liked) Color(0xFFFF5C8A) else InkDim,
            )
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Lainnya", tint = InkDim)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Putar") }, onClick = { menu = false; onClick() })
                DropdownMenuItem(
                    text = { Text(if (liked) "Hapus dari Suka" else "Tambah ke Suka") },
                    onClick = { menu = false; onLike() },
                )
            }
        }
    }
}

/** Judul bagian: besar, tebal, rapat ke kiri. */
@Composable
fun JemciHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 12.dp),
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
        color = Ink,
        maxLines = 1,
    )
}

/** Dipakai bersama: dua kolom kartu pendek, dipotong menurut [Arrangement]. */
val JemciGap = Arrangement.spacedBy(10.dp)

@Composable
fun jemciContext() = LocalContext.current.applicationContext as dev.jelan.jemci.JemciApplication
