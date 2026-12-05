package dev.jelan.jemci.island

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.TextUnit
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.jelan.jemci.R
import dev.jelan.jemci.data.LyricLine
import dev.jelan.jemci.playback.AudioLevel
import dev.jelan.jemci.ui.theme.rememberArtworkColor
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Apa yang sedang diputar, sejauh yang digambar Dynamic Island. */
@Immutable
data class IslandNow(
    val hasItem: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val artworkUrl: String? = null,
    val playing: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    /** Baris lirik yang sedang dinyanyikan, bila ada. */
    val lyric: LyricLine? = null,
    /** Perkiraan akhir baris, untuk sapuan lirik yang tak punya waktu per kata. */
    val lyricEndMs: Long = 0,
    /** Lagu contoh di pengaturan; hanya ini yang memakai foto bawaan. */
    val isSample: Boolean = false,
) {
    companion object {
        /** Contoh untuk pratinjau di halaman pengaturan. */
        val Sample = IslandNow(
            hasItem = true,
            isSample = true,
            title = "Judul lagu",
            artist = "Artis",
            artworkUrl = null,
            playing = true,
            positionMs = 42_000,
            durationMs = 180_000,
            lyric = LyricLine(startTimeMs = 0, text = "Contoh lirik yang menyala pelan"),
            lyricEndMs = 46_000,
        )
    }
}

class IslandActions(
    val onPrevious: () -> Unit = {},
    val onToggle: () -> Unit = {},
    val onNext: () -> Unit = {},
    /** Pecahan 0..1 dari durasi. */
    val onSeek: (Float) -> Unit = {},
)

private val OpenEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val CloseEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

/** Batas kemajuan animasi per frame; frame yang tersendat tidak membuat animasi meloncat. */
private const val MAX_FRAME_STEP_MS = 24f

/** Pinggiran transparan di sekeliling kapsul tempat pendar digambar. */
fun islandGlowPadDp(config: IslandConfig): Float =
    if (config.glow) 6f + 22f * (config.glowIntensityPct / 100f) else 8f

/**
 * Kapsul dan kartu Dynamic Island.
 *
 * Dipakai persis sama oleh overlay sungguhan dan oleh pratinjau di halaman
 * pengaturan, supaya yang terlihat di pengaturan adalah yang muncul di layar.
 *
 * @param maxWidthDp lebar yang tersedia; kosong berarti lebar layar.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IslandSurface(
    config: IslandConfig,
    now: IslandNow,
    expanded: Boolean,
    actions: IslandActions,
    modifier: Modifier = Modifier,
    gestures: Modifier = Modifier,
    maxWidthDp: Float? = null,
    showLyricsToggle: Boolean = true,
) {
    val outer = LocalDensity.current
    val scale = (config.sizePct / 100f).coerceIn(0.5f, 2f)
    CompositionLocalProvider(LocalDensity provides Density(outer.density * scale, 1f)) {
        val pad = islandGlowPadDp(config)
        val screenDp = LocalConfiguration.current.screenWidthDp / scale
        val available = (maxWidthDp?.div(scale) ?: screenDp) - 2 * pad

        val artworkColor by rememberArtworkColor(now.artworkUrl)
        val auto = artworkColor?.let { lerp(it, Color.White, 0.18f) } ?: Color(0xFFB48CFF)
        val accent = if (config.accentColor != 0) Color(config.accentColor) else auto
        val eqColor = if (config.eqColor != 0) Color(config.eqColor) else Color.White.copy(alpha = 0.72f)
        val glowColor = if (config.glowColor != 0) Color(config.glowColor) else accent
        val textColor = if (config.textColor != 0) Color(config.textColor) else Color.White

        val capsuleH = config.capsuleHeightDp.toFloat()
        val capsuleW = min(config.capsuleWidthDp.toFloat(), available).coerceAtLeast(capsuleH * 2)
        val cardW = min(config.cardWidthDp.toFloat(), available)

        val corner = config.cornerPct / 100f
        val capsuleRadius = max(6f, capsuleH / 2f * corner)
        val cardRadius = if (config.cardSameCorner) max(10f, 40f * corner) else 28f
        // Satu angka menggerakkan ukuran, sudut, dan isi sekaligus: 0 kapsul, 1 kartu.
        val progress = remember { Animatable(if (expanded) 1f else 0f) }
        LaunchedEffect(expanded) {
            val from = progress.value
            val target = if (expanded) 1f else 0f
            if (from == target) return@LaunchedEffect
            val easing = if (expanded) OpenEasing else CloseEasing
            val full = if (expanded) 480f else 420f
            val duration = (full * kotlin.math.abs(target - from)).coerceAtLeast(1f)
            // Waktu animasi dihitung sendiri per frame dan selisih antarframe dibatasi.
            // Kalau satu frame tersendat (jendela berubah ukuran, getar, GC), animasi
            // cuma tertunda sedikit, bukan melompat ke tengah jalan.
            var last = withFrameNanos { it }
            var t = 0f
            while (t < 1f) {
                val now = withFrameNanos { it }
                val dt = ((now - last) / 1_000_000f).coerceIn(0f, MAX_FRAME_STEP_MS)
                last = now
                t = (t + dt / duration).coerceAtMost(1f)
                progress.snapTo(from + (target - from) * easing.transform(t))
            }
        }
        val sizes = remember { CardSize() }
        fun radiusDp(): Float = capsuleRadius + (cardRadius - capsuleRadius) * progress.value.coerceIn(0f, 1f)

        // Kilau diagonal sekali lewat tiap kartu dibuka.
        val shine = remember { Animatable(1f) }
        LaunchedEffect(expanded) {
            if (expanded) {
                shine.snapTo(0f)
                delay(220)
                shine.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
            } else {
                shine.snapTo(1f)
            }
        }
        val position = rememberSmoothPosition(now)

        val opacity = config.opacityPct / 100f
        val base = when (config.style) {
            IslandStyle.KLASIK -> Color.Black.copy(alpha = opacity)
            IslandStyle.KACA -> Color(0xFF14161C).copy(alpha = opacity * 0.9f)
            IslandStyle.BERWARNA -> lerp(artworkColor ?: Color(0xFF3A2A66), Color.Black, 0.55f).copy(alpha = opacity)
        }
        val sheen: Brush? = when (config.style) {
            IslandStyle.KACA -> Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.17f * opacity), Color.White.copy(alpha = 0.04f * opacity)),
            )
            IslandStyle.BERWARNA -> Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.10f * opacity), Color.Black.copy(alpha = 0.22f * opacity)),
            )
            else -> null
        }
        val borderDp = if (config.borderWidthTenthDp > 0) {
            config.borderWidthTenthDp / 10f
        } else if (config.style == IslandStyle.KACA) 0.75f else 0f
        val borderColor = when {
            config.borderColor != 0 -> Color(config.borderColor)
            config.style == IslandStyle.KACA -> Color.White.copy(alpha = 0.28f)
            else -> Color.White.copy(alpha = 0.12f)
        }

        val glowStrength = config.glowIntensityPct / 100f

        // Selama terbuka jendela langsung seukuran kartu, jadi tidak diubah ukurannya tiap frame.
        val reserve = Modifier.layout { measurable, constraints ->
            val placed = measurable.measure(constraints)
            val open = expanded || progress.value > 0.001f
            val edge = (pad.dp.toPx() * 2).toInt()
            val w = if (open) max(placed.width, min(sizes.width + edge, constraints.maxWidth)) else placed.width
            val h = if (open) max(placed.height, sizes.height + edge) else placed.height
            layout(w, h) { placed.place((w - placed.width) / 2, 0) }
        }

        Box(modifier.then(reserve).padding(pad.dp)) {
            Box(
                Modifier
                    .drawBehind {
                        val r = radiusDp().dp.toPx()
                        if (config.glow) drawGlow(glowColor, glowStrength, r, pad.dp.toPx())
                        else drawGlow(Color.Black, 0.9f, r, pad.dp.toPx())
                    }
                    .graphicsLayer {
                        this.shape = RoundedCornerShape(radiusDp().dp)
                        clip = true
                    }
                    .background(base)
                    .then(if (sheen != null) Modifier.background(sheen) else Modifier)
                    .drawWithContent {
                        drawContent()
                        if (borderDp > 0f) {
                            val r = radiusDp().dp.toPx()
                            drawRoundRect(borderColor, cornerRadius = CornerRadius(r, r), style = Stroke(borderDp.dp.toPx()))
                        }
                    }
                    .drawWithContent {
                        drawContent()
                        val p = shine.value
                        if (p > 0f && p < 1f) {
                            val band = size.width * 0.28f
                            val x = -band * 2 + (size.width + band * 4) * p
                            drawRect(
                                Brush.linearGradient(
                                    listOf(Color.Transparent, Color.White.copy(alpha = 0.14f), Color.Transparent),
                                    start = Offset(x - band, 0f),
                                    end = Offset(x + band, band * 0.7f),
                                ),
                            )
                        }
                    }
                    .then(gestures),
            ) {
                IslandMorph(
                    progress = { progress.value },
                    sizes = sizes,
                    capsule = { Capsule(config, now, capsuleW, capsuleH, textColor, eqColor) },
                    card = { ExpandedCard(config, now, { position.longValue }, actions, cardW, textColor, accent, eqColor, showLyricsToggle) },
                )
            }
        }
    }
}

private class CardSize {
    var width = 0
    var height = 0
}

/**
 * Kapsul dan kartu diukur utuh sejak awal; yang berubah hanya skala dan
 * transparansinya, sehingga seluruh isi muncul bersamaan.
 */
@Composable
private fun IslandMorph(
    progress: () -> Float,
    sizes: CardSize,
    capsule: @Composable () -> Unit,
    card: @Composable () -> Unit,
) {
    Layout(content = { Box { capsule() }; Box { card() } }) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val small = measurables[0].measure(loose)
        val big = measurables[1].measure(loose)
        sizes.width = big.width
        sizes.height = big.height
        val p = progress()
        val w = (small.width + (big.width - small.width) * p).toInt().coerceIn(0, constraints.maxWidth)
        val h = (small.height + (big.height - small.height) * p).toInt().coerceAtLeast(0)
        layout(w, h) {
            // Yang tidak terlihat tidak ditaruh, supaya tidak menangkap sentuhan.
            if (p < 0.5f) {
                small.placeWithLayer((w - small.width) / 2, 0) {
                    alpha = (1f - p / 0.45f).coerceIn(0f, 1f)
                }
            }
            if (p > 0.001f) {
                big.placeWithLayer((w - big.width) / 2, 0) {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    // Skala seragam: isi tidak pernah terlihat gepeng.
                    // Mengikuti lebar wadah; bagian bawahnya terpotong sambil memudar.
                    val k = w / big.width.coerceAtLeast(1).toFloat()
                    scaleX = k
                    scaleY = k
                    alpha = ((p - 0.25f) / 0.65f).coerceIn(0f, 1f)
                }
            }
        }
    }
}

/** Posisi yang maju tiap frame; selisih dengan laporan pemutar dikoreksi pelan supaya tidak tersendat. */
@Composable
private fun rememberSmoothPosition(now: IslandNow): MutableLongState {
    val position = remember { mutableLongStateOf(now.positionMs) }
    val latest by rememberUpdatedState(now)
    LaunchedEffect(now.playing, if (now.playing) 0L else now.positionMs) {
        if (!latest.playing) {
            position.longValue = latest.positionMs
            return@LaunchedEffect
        }
        var report = latest.positionMs
        var last = withFrameNanos { it }
        var reportAt = last
        var value = report.toDouble()
        while (true) {
            val t = withFrameNanos { it }
            val dt = (t - last) / 1_000_000.0
            last = t
            if (latest.positionMs != report) {
                report = latest.positionMs
                reportAt = t
            }
            val target = report + minOf((t - reportAt) / 1_000_000.0, 1_200.0)
            val gap = target - value
            value = if (kotlin.math.abs(gap) > 700) target else value + maxOf(0.0, dt + gap * minOf(dt / 400.0, 1.0))
            position.longValue = value.toLong()
        }
    }
    return position
}

// ---------------------------------------------------------------------------
// Kapsul ringkas
// ---------------------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Capsule(
    config: IslandConfig,
    now: IslandNow,
    width: Float,
    height: Float,
    textColor: Color,
    eqColor: Color,
) {
    val inner = 4f
    val art = height - inner * 2
    val textSize = (12f * config.textSizePct / 100f).sp
    Row(
        Modifier
            .width(width.dp)
            .height(height.dp)
            .padding(horizontal = (inner + 2).dp, vertical = inner.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val wantsArt = config.content != CapsuleContent.EQ
        val wantsEq = config.content == CapsuleContent.ARTWORK_EQ || config.content == CapsuleContent.EQ
        if (wantsArt) Artwork(now, art.dp, config.artShape)

        when (config.content) {
            CapsuleContent.ARTWORK_TITLE -> {
                Text(
                    now.title,
                    color = textColor,
                    fontSize = textSize,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
            }
            CapsuleContent.ARTWORK_LYRICS -> {
                val line = now.lyric?.text?.takeIf { it.isNotBlank() }
                if (config.lyricsFitCamera && line != null) {
                    val words = line.trim().split(Regex("\\s+"))
                    val cut = (words.size + 1) / 2
                    val left = words.take(cut).joinToString(" ")
                    val right = words.drop(cut).joinToString(" ")
                    Text(
                        left,
                        color = textColor,
                        fontSize = textSize,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f).padding(start = 6.dp),
                    )
                    Spacer(Modifier.width(config.cameraGapDp.dp))
                    Text(
                        right,
                        color = textColor,
                        fontSize = textSize,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 6.dp),
                    )
                } else {
                    Text(
                        line ?: now.title,
                        color = textColor,
                        fontSize = textSize,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp).basicMarquee(),
                    )
                }
            }
            else -> Spacer(Modifier.weight(1f))
        }

        if (wantsEq) {
            IslandEqualizer(config.eqStyle, eqColor, now.playing, Modifier.padding(end = 4.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// Kartu diperluas
// ---------------------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExpandedCard(
    config: IslandConfig,
    now: IslandNow,
    position: () -> Long,
    actions: IslandActions,
    width: Float,
    textColor: Color,
    accent: Color,
    eqColor: Color,
    showLyricsToggle: Boolean,
) {
    val t = config.textSizePct / 100f
    val dim = textColor.copy(alpha = 0.6f)
    var lyricsOn by remember { mutableStateOf(true) }
    val compact = config.cardLayout == CardLayout.COMPACT
    // Putih selama aksen otomatis; aksen yang dipilih sendiri mewarnai bilah progres.
    val fill = if (config.accentColor != 0) accent else textColor

    val lyricsShown = config.showLyrics && lyricsOn && now.lyric?.text?.isNotBlank() == true

    if (compact) {
        Column(Modifier.width(width.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Artwork(now, (44f * config.artSizePct / 100f).dp, config.artShape)
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(
                        now.title,
                        color = textColor,
                        fontSize = (15f * t).sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (lyricsShown) {
                        LyricText(now, position, textColor, (12.5f * t).sp, Modifier.fillMaxWidth())
                    } else if (config.showArtist) {
                        Text(
                            now.artist,
                            color = dim,
                            fontSize = (12.5f * t).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (config.showButtons) {
                    ControlButton(prevIcon(config), 26.dp, textColor, config, actions.onPrevious)
                    ControlButton(toggleIcon(config, now.playing), 32.dp, textColor, config, actions.onToggle)
                    ControlButton(nextIcon(config), 26.dp, textColor, config, actions.onNext)
                } else {
                    IslandEqualizer(config.eqStyle, eqColor, now.playing)
                }
            }
            if (config.showProgress) {
                ProgressRow(now, position, textColor, dim, fill, actions, withTimes = false)
                Spacer(Modifier.height(8.dp))
            }
        }
        return
    }

    Column(
        Modifier
            .width(width.dp)
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 18.dp),
    ) {
        Row(Modifier.height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            Artwork(now, (52f * config.artSizePct / 100f).dp, config.artShape)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(now.title, color = textColor, fontSize = (16f * t).sp, lineHeight = (19f * t).sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (config.showArtist) {
                    Text(now.artist, color = dim, fontSize = (13f * t).sp, lineHeight = (18f * t).sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (config.showLyrics && lyricsOn) {
                    Box(Modifier.fillMaxWidth().height((18f * t).dp)) {
                        if (lyricsShown) LyricText(now, position, textColor, (12.5f * t).sp, Modifier.fillMaxWidth())
                    }
                }
            }
            IslandEqualizer(config.eqStyle, eqColor, now.playing)
        }

        if (config.showProgress) {
            Spacer(Modifier.height(4.dp))
            ProgressRow(now, position, textColor, dim, fill, actions, withTimes = true)
        }

        if (config.showButtons) {
            Box(Modifier.fillMaxWidth().height(40.dp)) {
                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ControlButton(prevIcon(config), 28.dp, textColor, config, actions.onPrevious)
                    ControlButton(toggleIcon(config, now.playing), 34.dp, textColor, config, actions.onToggle)
                    ControlButton(nextIcon(config), 28.dp, textColor, config, actions.onNext)
                }
                if (showLyricsToggle && config.showLyrics) {
                    Box(Modifier.align(Alignment.CenterEnd)) {
                        ControlButton(Icons.Outlined.Chat, 21.dp, if (lyricsOn) dim else textColor.copy(alpha = 0.3f), config) {
                            lyricsOn = !lyricsOn
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricText(now: IslandNow, position: () -> Long, textColor: Color, size: TextUnit, modifier: Modifier) {
    AnimatedContent(
        targetState = now.lyric,
        modifier = modifier,
        contentKey = { it?.startTimeMs to it?.text },
        transitionSpec = {
            val ease = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
            (fadeIn(tween(420, delayMillis = 60)) + slideInVertically(tween(480, easing = ease)) { it / 2 })
                .togetherWith(fadeOut(tween(220)) + slideOutVertically(tween(420, easing = ease)) { -it / 2 })
        },
        label = "islandLyric",
    ) { line ->
        if (line != null) {
            val current = now.lyric?.startTimeMs == line.startTimeMs && now.lyric?.text == line.text
            SweepLine(line, current, now.lyricEndMs, position, textColor, size)
        }
    }
}

/**
 * Teks redup dengan teks terang di atasnya, dibuka oleh topeng bergradasi. Teksnya
 * hanya ditata sekali; tiap frame cukup menggambar ulang.
 */
@Composable
private fun SweepLine(
    line: LyricLine,
    current: Boolean,
    endMs: Long,
    position: () -> Long,
    textColor: Color,
    size: TextUnit,
) {
    var layout by remember(line) { mutableStateOf<TextLayoutResult?>(null) }
    var boxWidth by remember { mutableIntStateOf(0) }
    val end by rememberUpdatedState(endMs)
    val isCurrent by rememberUpdatedState(current)

    fun headX(l: TextLayoutResult): Float {
        val length = l.layoutInput.text.length
        if (!isCurrent || length == 0) return l.size.width.toFloat()
        val head = sungChars(line, position(), end).coerceIn(0f, length.toFloat())
        val i = head.toInt().coerceAtMost(length - 1)
        val from = l.getHorizontalPosition(i, true)
        val to = if (i + 1 < length) l.getHorizontalPosition(i + 1, true) else l.getLineRight(0)
        return from + (to - from) * (head - i)
    }

    val scroll = Modifier
        .wrapContentWidth(Alignment.Start, unbounded = true)
        .graphicsLayer {
            val l = layout ?: return@graphicsLayer
            val overflow = (l.size.width - boxWidth).coerceAtLeast(0)
            if (overflow > 0) translationX = -(headX(l) - boxWidth * 0.6f).coerceIn(0f, overflow.toFloat())
        }

    Box(Modifier.fillMaxWidth().clipToBounds().onSizeChanged { boxWidth = it.width }) {
        Text(
            line.text, color = textColor.copy(alpha = 0.4f), fontSize = size, fontWeight = FontWeight.Bold,
            maxLines = 1, softWrap = false, onTextLayout = { layout = it }, modifier = scroll,
        )
        Text(
            line.text, color = textColor, fontSize = size, fontWeight = FontWeight.Bold,
            maxLines = 1, softWrap = false,
            modifier = scroll
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val l = layout ?: return@drawWithContent
                    val soft = 12.dp.toPx()
                    val done = (headX(l) / l.size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val x = headX(l) + soft * (2f * done - 1f)
                    drawRect(
                        Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = x - soft, endX = x + soft),
                        blendMode = BlendMode.DstIn,
                    )
                },
        )
    }
}

/** Berapa huruf yang sudah dinyanyikan, berupa pecahan. */
private fun sungChars(line: LyricLine, positionMs: Long, endMs: Long): Float {
    val words = line.words
    if (words.isNotEmpty() && words.joinToString("") { it.text }.trim() == line.text.trim()) {
        var done = 0f
        for (w in words) {
            if (positionMs < w.startMs) break
            val span = (w.endMs - w.startMs).coerceAtLeast(1L)
            done += w.text.length * ((positionMs - w.startMs).toFloat() / span).coerceIn(0f, 1f)
        }
        return done
    }
    val start = line.startTimeMs ?: return line.text.length.toFloat()
    val span = (endMs - start).coerceAtLeast(600L)
    return line.text.length * ((positionMs - start).toFloat() / span).coerceIn(0f, 1f)
}

@Composable
private fun ProgressRow(
    now: IslandNow,
    position: () -> Long,
    textColor: Color,
    dim: Color,
    fill: Color,
    actions: IslandActions,
    withTimes: Boolean,
) {
    val second by remember { derivedStateOf { position() / 1000 * 1000 } }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = if (withTimes) 0.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (withTimes) {
            Text(clock(second), color = dim, fontSize = 12.sp, modifier = Modifier.width(38.dp))
        }
        var barWidth by remember { mutableFloatStateOf(1f) }
        var dragging by remember { mutableStateOf(false) }
        val thick by animateDpAsState(if (dragging) 9.dp else 5.dp, tween(150), label = "bar")
        Box(
            Modifier
                .weight(1f)
                .height(22.dp)
                .onSizeChanged { barWidth = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectTapGestures { offset -> actions.onSeek((offset.x / barWidth).coerceIn(0f, 1f)) }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, _ ->
                        change.consume()
                        actions.onSeek((change.position.x / barWidth).coerceIn(0f, 1f))
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth().height(thick).clip(CircleShape).background(textColor.copy(alpha = 0.22f)))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(thick)
                    .clip(CircleShape)
                    .drawBehind {
                        val f = if (now.durationMs > 0) (position().toFloat() / now.durationMs).coerceIn(0f, 1f) else 0f
                        val w = this.size.width * f
                        drawRoundRect(fill, size = Size(w, this.size.height), cornerRadius = CornerRadius(this.size.height / 2f))
                    },
            )
        }
        if (withTimes) {
            Text(
                "-" + clock((now.durationMs - second).coerceAtLeast(0)),
                color = dim,
                fontSize = 12.sp,
                textAlign = TextAlign.End,
                modifier = Modifier.width(44.dp),
            )
        }
    }
}

private fun clock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}

private fun prevIcon(c: IslandConfig): ImageVector =
    if (c.buttonStyle == ButtonStyle.FILLED) Icons.Rounded.SkipPrevious else Icons.Outlined.SkipPrevious

private fun nextIcon(c: IslandConfig): ImageVector =
    if (c.buttonStyle == ButtonStyle.FILLED) Icons.Rounded.SkipNext else Icons.Outlined.SkipNext

private fun toggleIcon(c: IslandConfig, playing: Boolean): ImageVector = when {
    c.buttonStyle == ButtonStyle.FILLED && playing -> Icons.Rounded.Pause
    c.buttonStyle == ButtonStyle.FILLED -> Icons.Rounded.PlayArrow
    playing -> Icons.Outlined.Pause
    else -> Icons.Outlined.PlayArrow
}

@Composable
private fun ControlButton(icon: ImageVector, size: Dp, tint: Color, config: IslandConfig, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.78f else 1f, tween(120), label = "press")
    Box(
        Modifier
            .size(minOf(size + 8.dp, 40.dp))
            .graphicsLayer { scaleX = press; scaleY = press }
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (pressed) 0.14f else 0f))
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size))
    }
}

// ---------------------------------------------------------------------------
// Sampul, equalizer, pendar
// ---------------------------------------------------------------------------

@Composable
private fun Artwork(now: IslandNow, size: Dp, shape: ArtShape) {
    val clip = when (shape) {
        ArtShape.ROUNDED -> RoundedCornerShape(size * 0.3f)
        ArtShape.CIRCLE -> CircleShape
        ArtShape.SQUARE -> RoundedCornerShape(size * 0.04f)
    }
    val frame = Modifier.size(size).clip(clip).border(0.6.dp, Color.White.copy(alpha = 0.18f), clip)
    if (now.isSample) {
        Image(
            painter = painterResource(R.drawable.island_art),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = frame,
        )
    } else {
        val placeholder = Brush.linearGradient(listOf(Color(0xFFFF5FA2), Color(0xFF8E6BFF), Color(0xFF3FA9FF)))
        Box(frame.background(placeholder)) {
            if (now.artworkUrl != null) {
                AsyncImage(
                    model = now.artworkUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(size),
                )
            }
        }
    }
}

/** Equalizer kecil yang bergerak mengikuti level audio, atau gerak palsu bila levelnya tak tersedia. */
@Composable
fun IslandEqualizer(style: EqStyle, color: Color, playing: Boolean, modifier: Modifier = Modifier) {
    val level = remember { mutableFloatStateOf(0.15f) }
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        var last = withFrameMillis { it }
        // Saat dijeda, batang turun pelan lalu animasi berhenti.
        while (playing || level.floatValue > 0.01f) {
            val t = withFrameMillis { it }
            val dt = (t - last).coerceIn(0L, 50L) / 1000f
            last = t
            val real = AudioLevel.now()
            val target = when {
                !playing -> 0f
                real > 0.02f -> (real * 1.6f).coerceIn(0.3f, 1f)
                else -> 0.7f
            }
            level.floatValue += (target - level.floatValue) * (dt * 10f).coerceAtMost(1f)
            if (playing) phase.floatValue += dt * 8f
        }
    }
    Canvas(modifier.size(width = 22.dp, height = 18.dp)) {
        val l = level.floatValue
        val ph = phase.floatValue
        val w = size.width
        val h = size.height
        when (style) {
            EqStyle.BARS -> {
                val count = 5
                val barW = w / (count * 2 - 1)
                val speed = floatArrayOf(1.0f, 1.37f, 0.83f, 1.21f, 0.94f)
                for (i in 0 until count) {
                    val wobble = abs(sin(ph * speed[i] + i * 1.7f))
                    val bar = (h * (0.15f + 0.85f * l * wobble)).coerceIn(barW, h)
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(i * 2 * barW, (h - bar) / 2f),
                        size = Size(barW, bar),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                    )
                }
            }
            EqStyle.WAVE -> {
                val path = Path()
                val amp = h * 0.42f * (0.25f + 0.75f * l)
                var x = 0f
                path.moveTo(0f, h / 2f)
                while (x <= w) {
                    val y = h / 2f + amp * sin(x / w * 2f * PI.toFloat() * 1.5f + ph)
                    path.lineTo(x, y)
                    x += 2f
                }
                drawPath(path, color, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
            }
            EqStyle.DOTS -> {
                val count = 5
                val r = w / (count * 2f + 1)
                for (i in 0 until count) {
                    val dy = (h * 0.28f) * l * sin(ph + i * 0.9f)
                    drawCircle(color, r, Offset(r * 1.5f + i * r * 2.1f + r * 0.2f, h / 2f + dy))
                }
            }
        }
    }
}

/** Pendar: lapisan bundar semi-transparan yang makin tipis ke luar, digambar di belakang kapsul. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGlow(
    color: Color,
    strength: Float,
    radius: Float,
    extent: Float,
) {
    val steps = 9
    for (i in 1..steps) {
        val f = i / steps.toFloat()
        val grow = extent * f
        val alpha = (0.34f * strength) * (1f - f) * (1f - f)
        if (alpha <= 0.002f) continue
        drawRoundRect(
            color = color.copy(alpha = alpha),
            topLeft = Offset(-grow, -grow),
            size = Size(size.width + grow * 2, size.height + grow * 2),
            cornerRadius = CornerRadius(radius + grow, radius + grow),
        )
    }
}

// ---------------------------------------------------------------------------
// Gestur
// ---------------------------------------------------------------------------

/**
 * Ketuk dan tekan lama dalam satu pendeteksi.
 *
 * Menyeret tidak dikerjakan di sini: jendela overlay bergerak, dan koordinat di
 * dalam Compose ikut bergeser bersamanya. Seretan dikerjakan di tingkat View
 * dengan koordinat layar (lihat IslandHost), dan tekan lama hanya memberi tahu
 * kapan seretan boleh mulai.
 */
fun Modifier.islandGestures(
    key: Any?,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
): Modifier = pointerInput(key) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val slop = viewConfiguration.touchSlop

        // 1 = diangkat (ketuk), 2 = bergeser sebelum waktunya, null = waktunya tekan lama.
        val outcome = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            var result = 0
            while (result == 0) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null) {
                    result = 2
                } else if (change.changedToUpIgnoreConsumed()) {
                    result = 1
                } else if ((change.position - down.position).getDistance() > slop) {
                    result = 2
                }
            }
            result
        }

        when (outcome) {
            1 -> onTap()
            2 -> Unit
            else -> onLongPress()
        }
    }
}
