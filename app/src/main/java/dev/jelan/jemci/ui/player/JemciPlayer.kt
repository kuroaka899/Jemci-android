package dev.jelan.jemci.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jelan.jemci.data.JemciAudio
import dev.jelan.jemci.data.JemciPrefs
import dev.jelan.jemci.data.LyricLine
import dev.jelan.jemci.data.Lyrics
import dev.jelan.jemci.data.PreferencesStore
import dev.jelan.jemci.data.rememberJemci
import dev.jelan.jemci.ui.components.Artwork
import dev.jelan.jemci.ui.glass.pressable
import dev.jelan.jemci.ui.jemci.jemciAppear
import dev.jelan.jemci.ui.jemci.jemciContext
import dev.jelan.jemci.ui.jemci.rememberJemciTick
import dev.jelan.jemci.ui.theme.Ink
import dev.jelan.jemci.ui.theme.InkDim
import dev.jelan.jemci.ui.theme.rememberArtworkColor

private fun clock(ms: Long): String {
    val total = (ms.coerceAtLeast(0) / 1000).toInt()
    return "%d:%02d".format(total / 60, total % 60)
}

/** Indeks baris lirik yang sedang dinyanyikan pada [posMs]; -1 sebelum baris pertama. */
private fun activeIndex(lines: List<LyricLine>, posMs: Long): Int {
    var lo = 0
    var hi = lines.lastIndex
    var answer = -1
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        val at = lines[mid].startTimeMs ?: Long.MAX_VALUE
        if (at <= posMs) { answer = mid; lo = mid + 1 } else hi = mid - 1
    }
    return answer
}

private const val LYRIC_LEAD_MS = 350L

/**
 * Pemutar Jemci, sesuai desain: cover, judul, slider pil, kontrol, deret tombol
 * (hati, titik tiga, HD, Lirik, kecepatan), kartu lirik dua baris, dan daftar
 * "Antrean otomatis" dengan Acak dan Tambah.
 */
@Composable
internal fun JemciPlayerBody(
    state: PlaybackState,
    positionMs: State<Long>,
    onCollapse: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    queue: List<QueueEntry>,
    lyrics: Lyrics?,
    lyricsLoading: Boolean,
    queueActions: QueueActions,
    onPlayQueueItem: (Int) -> Unit,
    onSpeed: (Float) -> Unit,
    inLikedSongs: Boolean,
    onToggleLike: (() -> Unit)?,
    onAddToPlaylist: () -> Unit,
    onRadio: (() -> Unit)?,
    onOpenAlbum: (() -> Unit)?,
) {
    val app = jemciContext()
    val tick = rememberJemciTick()
    val liked by app.likedStore.likedTracks.collectAsStateWithLifecycle()
    val quality by app.preferences.youtubeQuality.collectAsStateWithLifecycle()
    val hdOn = quality == PreferencesStore.YouTubeQuality.HIGH

    val lyricsAllowed by rememberJemci(JemciPrefs.LYRICS_CARD)
    val showQueue by rememberJemci(JemciPrefs.SHOW_QUEUE)
    val gradient by rememberJemci(JemciPrefs.PLAYER_GRADIENT)
    val keepOn by rememberJemci(JemciPrefs.KEEP_SCREEN_ON)
    val hdPill by rememberJemci(JemciPrefs.HD_PILL)
    val speedPill by rememberJemci(JemciPrefs.SPEED_PILL)

    var lyricsOn by remember { mutableStateOf(true) }
    var fullLyrics by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    val view = LocalView.current
    DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }
    BackHandler(enabled = fullLyrics) { fullLyrics = false }

    val tone by rememberArtworkColor(state.artworkUrl)
    val upcoming = remember(queue) { queue.filter { !it.played && !it.isCurrent } }
    val coverScale by animateFloatAsState(if (state.wantsPlay || state.isPlaying) 1f else 0.9f, tween(450, easing = FastOutSlowInEasing), label = "coverScale")
    val playing = state.wantsPlay || state.isPlaying
    val currentLiked = inLikedSongs || (state.mediaId != null && state.mediaId in liked)

    Box(Modifier.fillMaxSize()) {
        if (gradient) {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to (tone ?: Color(0xFF3A1D6E)).copy(alpha = 0.55f),
                        0.6f to Color.Transparent,
                    ),
                ),
            )
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 40.dp),
        ) {
            item("top") {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCollapse) { Icon(Icons.Filled.KeyboardArrowDown, "Tutup", tint = Ink, modifier = Modifier.size(30.dp)) }
                    Text("Sedang diputar", color = InkDim, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1)
                }
            }
            item("cover") {
                Box(Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                    Artwork(
                        url = state.artworkUrl,
                        title = state.title,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer { scaleX = coverScale; scaleY = coverScale },
                        corner = 28.dp,
                        decodeSize = 360.dp,
                    )
                }
            }
            item("title") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 26.dp, vertical = 14.dp)) {
                    Text(
                        state.title,
                        color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = if (onOpenAlbum != null) Modifier.clickable { onOpenAlbum() } else Modifier,
                    )
                    Text(state.artist, color = InkDim, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            item("seek") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 26.dp)) {
                    JemciSeekBar(positionMs, state.durationMs, onSeek)
                    Spacer(Modifier.height(6.dp))
                    TimeRow(positionMs, state.durationMs)
                }
            }
            item("controls") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    IconButton(onClick = { tick(); onToggleShuffle() }) {
                        Icon(Icons.Filled.Shuffle, "Acak", tint = if (state.shuffleEnabled) Ink else InkDim, modifier = Modifier.size(26.dp))
                    }
                    IconButton(onClick = { tick(); onPrevious() }, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Filled.SkipPrevious, "Sebelumnya", tint = Ink, modifier = Modifier.size(36.dp))
                    }
                    Box(
                        Modifier.size(84.dp).clip(CircleShape).background(Color.White).pressable({ tick(); onTogglePlay() }, pressedScale = 0.92f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Jeda" else "Putar", tint = Color.Black, modifier = Modifier.size(42.dp))
                    }
                    IconButton(onClick = { tick(); onNext() }, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Filled.SkipNext, "Berikutnya", tint = Ink, modifier = Modifier.size(36.dp))
                    }
                    IconButton(onClick = { tick(); onCycleRepeat() }) {
                        Icon(
                            if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                            "Ulangi",
                            tint = if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_OFF) InkDim else Ink,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }
            item("pills") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IconButton(onClick = { tick(); onToggleLike?.invoke() ?: state.mediaId?.let { app.likedStore.toggle(it) } }) {
                        Icon(if (currentLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, "Suka", tint = if (currentLiked) Color(0xFFFF5C8A) else Ink)
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Lainnya", tint = Ink) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Tambah ke playlist") }, onClick = { menu = false; onAddToPlaylist() })
                            if (onRadio != null) DropdownMenuItem(text = { Text("Mulai radio dari lagu ini") }, onClick = { menu = false; onRadio() })
                            if (onOpenAlbum != null) DropdownMenuItem(text = { Text("Buka album") }, onClick = { menu = false; onOpenAlbum() })
                        }
                    }
                    if (hdPill) Pill("HD", active = hdOn) { tick(); JemciAudio.setHd(app, !hdOn) }
                    if (lyricsAllowed) Pill("Lirik", active = lyricsOn) { tick(); lyricsOn = !lyricsOn }
                    if (speedPill) Pill(speedLabel(state.speed), active = state.speed != 1f) {
                        tick(); onSpeed(nextSpeedStep(state.speed))
                    }
                }
            }
            if (lyricsAllowed && lyricsOn) item("lyrics") {
                LyricsCard(lyrics, lyricsLoading, positionMs, onOpen = { fullLyrics = true })
            }
            if (showQueue) {
                item("queue-head") {
                    Row(Modifier.fillMaxWidth().padding(start = 26.dp, end = 22.dp, top = 22.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Antrean otomatis", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("  ${upcoming.size} lagu", color = InkDim, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Pill("Acak", active = state.shuffleEnabled) { tick(); onToggleShuffle() }
                        Spacer(Modifier.width(8.dp))
                        Pill("Tambah", active = false) { tick(); (onRadio ?: onAddToPlaylist)() }
                    }
                }
                itemsIndexed(upcoming, key = { i, e -> "q-" + e.uri + "-" + e.index }) { i, entry ->
                    QueueRow(
                        entry = entry,
                        liked = entry.uri in liked,
                        editable = queueActions.editable,
                        onPlay = { tick(); onPlayQueueItem(entry.index) },
                        onLike = { app.likedStore.toggle(entry.uri) },
                        onRemove = { queueActions.onRemove(listOf(entry.index)) },
                        onPlayNext = { queueActions.onPlayNext(listOf(entry.index)) },
                        modifier = Modifier.jemciAppear(i),
                    )
                }
            }
        }
        if (fullLyrics) FullLyrics(lyrics, state, positionMs, onClose = { fullLyrics = false })
    }
}

private val SPEED_LIST = listOf(1f, 1.25f, 1.5f, 0.75f)

private fun nextSpeedStep(current: Float): Float {
    val i = SPEED_LIST.indexOfFirst { kotlin.math.abs(it - current) < 0.01f }
    return SPEED_LIST[(i + 1).mod(SPEED_LIST.size)]
}

private fun speedLabel(speed: Float): String =
    if (speed == speed.toInt().toFloat()) "${speed.toInt()}x" else "${speed}x"

@Composable
private fun Pill(label: String, active: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Text(
        label,
        color = Ink,
        fontSize = 15.sp,
        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier
            .clip(shape)
            .background(Color.White.copy(alpha = if (active) 0.22f else 0.10f))
            .border(0.75.dp, Color.White.copy(alpha = if (active) 0.5f else 0.18f), shape)
            .pressable(onClick, pressedScale = 0.94f)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        maxLines = 1,
    )
}

/** Slider pil: jalur tipis dan gagang pil putih; posisi dibaca hanya saat menggambar. */
@Composable
private fun JemciSeekBar(positionMs: State<Long>, durationMs: Long, onSeek: (Long) -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(32.dp)
            .pointerInput(durationMs) {
                detectTapGestures { offset ->
                    if (durationMs > 0) onSeek(((offset.x / size.width).coerceIn(0f, 1f) * durationMs).toLong())
                }
            }
            .pointerInput(durationMs) {
                detectDragGestures(
                    onDragStart = { drag = (it.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = {
                        val f = drag
                        drag = null
                        if (f != null && durationMs > 0) onSeek((f * durationMs).toLong())
                    },
                    onDragCancel = { drag = null },
                    onDrag = { change, _ ->
                        change.consume()
                        drag = (change.position.x / size.width).coerceIn(0f, 1f)
                    },
                )
            },
    ) {
        val fraction = drag ?: if (durationMs > 0) (positionMs.value.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
        val trackH = 6.dp.toPx()
        val cy = size.height / 2f
        drawRoundRect(Color.White.copy(alpha = 0.2f), Offset(0f, cy - trackH / 2), Size(size.width, trackH), CornerRadius(trackH / 2))
        val thumbW = 30.dp.toPx()
        val thumbH = 20.dp.toPx()
        val x = fraction * (size.width - thumbW)
        drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(0f, cy - trackH / 2), Size(x + thumbW / 2, trackH), CornerRadius(trackH / 2))
        drawRoundRect(Color.White, Offset(x, cy - thumbH / 2), Size(thumbW, thumbH), CornerRadius(thumbH / 2))
    }
}

/** Dua baris lirik yang bergeser halus; ketuk untuk membuka lirik penuh. */
@Composable
private fun LyricsCard(lyrics: Lyrics?, loading: Boolean, positionMs: State<Long>, onOpen: () -> Unit) {
    val smooth by rememberJemci(JemciPrefs.LYRICS_SMOOTH)
    val early by rememberJemci(JemciPrefs.LYRICS_EARLY)
    val lead = if (early) LYRIC_LEAD_MS else 0L
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 18.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.09f))
            .border(0.75.dp, Color.White.copy(alpha = 0.16f), shape)
            .clickable(onClick = onOpen)
            .padding(horizontal = 22.dp, vertical = 18.dp),
    ) {
        val lines = lyrics?.lines.orEmpty()
        when {
            lyrics == null && loading -> Text("Memuat lirik…", color = InkDim, fontSize = 17.sp)
            lyrics == null || lines.isEmpty() -> Text("Lirik belum tersedia untuk lagu ini", color = InkDim, fontSize = 17.sp)
            !lyrics.synced -> Column {
                Text(lines.first().text.ifBlank { "♪" }, color = Ink, fontSize = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Ketuk untuk membaca selengkapnya", color = InkDim, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
            }
            else -> {
                val index by remember(lines, lead) { derivedStateOf { activeIndex(lines, positionMs.value + lead) } }
                if (smooth) {
                    AnimatedContent(
                        targetState = index,
                        transitionSpec = {
                            (slideInVertically(tween(480, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(480))) togetherWith
                                (slideOutVertically(tween(380, easing = FastOutSlowInEasing)) { -it / 2 } + fadeOut(tween(260)))
                        },
                        label = "lyricLine",
                    ) { i -> LinePair(lines, i) }
                } else {
                    LinePair(lines, index)
                }
            }
        }
    }
}

@Composable
private fun LinePair(lines: List<LyricLine>, i: Int) {
    Column {
        Text(
            (lines.getOrNull(i)?.text ?: "").ifBlank { "♪" },
            color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Text(
            (lines.getOrNull(i + 1)?.text ?: "").ifBlank { " " },
            color = InkDim.copy(alpha = 0.7f), fontSize = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Lirik layar penuh: baris aktif besar dan terang, lainnya redup; menggulir mulus. */
@Composable
private fun FullLyrics(lyrics: Lyrics?, state: PlaybackState, positionMs: State<Long>, onClose: () -> Unit) {
    val early by rememberJemci(JemciPrefs.LYRICS_EARLY)
    val smooth by rememberJemci(JemciPrefs.LYRICS_SMOOTH)
    val lead = if (early) LYRIC_LEAD_MS else 0L
    val lines = lyrics?.lines.orEmpty()
    val synced = lyrics?.synced == true
    val listState = rememberLazyListState()
    val index by remember(lines, lead) { derivedStateOf { if (synced) activeIndex(lines, positionMs.value + lead) else -1 } }
    LaunchedEffect(index) {
        if (index >= 0) {
            if (smooth) listState.animateScrollToItem(index, scrollOffset = -260) else listState.scrollToItem(index, scrollOffset = -260)
        }
    }
    Box(Modifier.fillMaxSize().background(Color(0xE6000000)).clickable(onClick = onClose)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(state.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(state.artist, color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onClose) { Icon(Icons.Filled.KeyboardArrowDown, "Tutup", tint = Color.White) }
            }
            if (lines.isEmpty()) {
                Text("Lirik belum tersedia", color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(24.dp))
            } else {
                LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(start = 26.dp, end = 26.dp, top = 80.dp, bottom = 320.dp)) {
                    itemsIndexed(lines) { i, line ->
                        val active = !synced || i == index
                        val alpha by animateFloatAsState(if (active) 1f else 0.35f, tween(if (smooth) 380 else 0), label = "lineAlpha")
                        val scale by animateFloatAsState(if (synced && i == index) 1f else 0.9f, tween(if (smooth) 380 else 0), label = "lineScale")
                        Text(
                            line.text.ifBlank { "♪" },
                            color = Color.White,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 34.sp,
                            modifier = Modifier
                                .padding(vertical = 10.dp)
                                .graphicsLayer {
                                    this.alpha = alpha
                                    scaleX = scale
                                    scaleY = scale
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueRow(
    entry: QueueEntry,
    liked: Boolean,
    editable: Boolean,
    onPlay: () -> Unit,
    onLike: () -> Unit,
    onRemove: () -> Unit,
    onPlayNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier.fillMaxWidth().pressable(onPlay, pressedScale = 0.985f).padding(start = 26.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(url = entry.artworkUrl, title = entry.title, modifier = Modifier.size(56.dp), corner = 12.dp, decodeSize = 56.dp)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(entry.title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(entry.artist, color = InkDim, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onLike) {
            Icon(if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, "Suka", tint = if (liked) Color(0xFFFF5C8A) else InkDim)
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Lainnya", tint = InkDim) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Putar sekarang") }, onClick = { menu = false; onPlay() })
                if (editable) {
                    DropdownMenuItem(text = { Text("Putar berikutnya") }, onClick = { menu = false; onPlayNext() })
                    DropdownMenuItem(text = { Text("Hapus dari antrean") }, onClick = { menu = false; onRemove() })
                }
            }
        }
    }
}
