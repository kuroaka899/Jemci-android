package dev.jelan.jemci.ui.jemci

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jelan.jemci.R
import dev.jelan.jemci.backend.SearchLabels
import dev.jelan.jemci.data.CatalogTrack
import dev.jelan.jemci.data.JemciPrefs
import dev.jelan.jemci.data.JemciShelves
import dev.jelan.jemci.data.JemciTrending
import dev.jelan.jemci.data.SearchItem
import dev.jelan.jemci.data.rememberJemci
import dev.jelan.jemci.ui.components.Artwork
import dev.jelan.jemci.ui.components.ProfilePicture
import dev.jelan.jemci.ui.glass.pressable
import dev.jelan.jemci.ui.theme.Ink
import dev.jelan.jemci.ui.theme.InkDim
import dev.jelan.jemci.ui.theme.rememberArtworkColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.Calendar

private class Hero(val track: CatalogTrack, val badge: String, val list: List<CatalogTrack>, val index: Int)

private val MOODS = listOf(
    "Chill" to "chill vibes songs",
    "Focus" to "focus study music",
    "Commute" to "commute road trip songs",
    "Gaming" to "gaming music",
    "Workout" to "workout gym songs",
    "Party" to "party hits",
    "Romantis" to "romantic love songs",
    "Tidur" to "sleep calm music",
)

private fun greetingNow(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 4..10 -> "Selamat pagi"
    in 11..14 -> "Selamat siang"
    in 15..17 -> "Selamat sore"
    else -> "Selamat malam"
}

/**
 * Beranda Jemci. Mengikuti desain: sapaan + 4 ikon bulat, chip suasana, carousel hero,
 * Lanjutkan Mendengar, Mulai Cepat, Global Top 20, lalu tangga lagu tiap negara.
 */
@Composable
fun JemciHome(
    contentPadding: PaddingValues,
    spotify: Boolean,
    recent: List<CatalogTrack>,
    avatarUrl: String?,
    name: String?,
    onPlay: (List<CatalogTrack>, Int) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenArtist: (SearchItem) -> Unit = {},
) {
    val app = jemciContext()
    val scope = rememberCoroutineScope()
    val tick = rememberJemciTick()
    val liked by app.likedStore.likedTracks.collectAsStateWithLifecycle()

    val showGreeting by rememberJemci(JemciPrefs.GREETING)
    val showChips by rememberJemci(JemciPrefs.SHOW_CHIPS)
    val showRecent by rememberJemci(JemciPrefs.SHOW_RECENT)
    val showQuick by rememberJemci(JemciPrefs.SHOW_QUICK)
    val showTop by rememberJemci(JemciPrefs.SHOW_TOP20)
    val showCountries by rememberJemci(JemciPrefs.SHOW_COUNTRIES)
    val heroAuto by rememberJemci(JemciPrefs.HERO_AUTOPLAY)
    val heroGlass by rememberJemci(JemciPrefs.HERO_GLASS)
    val heroBadge by rememberJemci(JemciPrefs.HERO_BADGE)

    val charts = remember { mutableStateMapOf<String, List<CatalogTrack>>() }
    val shelves = remember { mutableStateMapOf<String, List<CatalogTrack>>() }
    val artists = remember { mutableStateMapOf<String, JemciShelves.ArtistCard>() }
    // Paling banyak tiga permintaan jaringan sekaligus; sisanya antre. Barisan
    // yang belum dekat layar bahkan belum meminta apa-apa (lihat LazyLoad).
    val gate = remember { Semaphore(3) }

    // Yang dibutuhkan paling awal: tangga lagu utama untuk kartu besar dan
    // "Mulai Cepat". Isi terakhir dari disk muncul seketika.
    LaunchedEffect(spotify) {
        JemciTrending.regions.take(3).forEach { r ->
            launch {
                gate.withPermit {
                    val list = JemciShelves.loadChart(app, r, spotify) { if (it.isNotEmpty()) charts[r.code] = it }
                    if (list.isNotEmpty()) charts[r.code] = list
                }
            }
        }
    }

    var historyDialog by remember { mutableStateOf(false) }

    val ytAvatar by app.youtubeAccount.avatarUrl.collectAsStateWithLifecycle()
    val photo = avatarUrl ?: ytAvatar

    val globalTracks = charts[JemciTrending.global.code].orEmpty().filter(JemciTrending::isSong)
    val heroes = remember(charts.toMap(), recent) {
        val fromCharts = JemciTrending.regions.mapNotNull { r ->
            val list = charts[r.code].orEmpty().filter(JemciTrending::isSong)
            list.firstOrNull()?.let { Hero(it, "#1 Trending ${r.label}", list, 0) }
        }.take(6)
        if (fromCharts.isNotEmpty()) fromCharts
        else recent.take(6).mapIndexed { i, t -> Hero(t, "Baru diputar", recent, i) }
    }
    val quick = remember(globalTracks) {
        val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        globalTracks.drop(3).shuffled(java.util.Random(day.toLong())).take(6)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
    ) {
        // ---- header ----
        item("header") {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (showGreeting) greetingNow() else "Jemci",
                    modifier = Modifier.weight(1f),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                RoundIcon({
                    val source = globalTracks.ifEmpty { recent }
                    if (source.isNotEmpty()) {
                        tick()
                        onPlay(source, kotlin.random.Random.nextInt(source.size))
                    }
                }) { Icon(Icons.Filled.Shuffle, "Putar acak", tint = Ink) }
                Spacer(Modifier.width(8.dp))
                RoundIcon({ historyDialog = true }) { Icon(Icons.Outlined.History, "Riwayat", tint = Ink) }
                Spacer(Modifier.width(10.dp))
                Box(Modifier.size(36.dp).clip(CircleShape).clickable { tick(); onOpenSettings() }) {
                    if (photo != null) {
                        ProfilePicture(url = photo, name = name, size = 36.dp, decodeSize = 36.dp)
                    } else {
                        Image(painterResource(R.drawable.jemci_logo), contentDescription = "Jemci", modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }

        // ---- chips ----
        if (showChips) item("chips") {
            LazyRow(
                Modifier.padding(top = 16.dp),
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(MOODS) { _, mood ->
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF1C1C1E).copy(alpha = 0.8f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                            .pressable({
                                tick()
                                scope.launch {
                                    val found = runCatching {
                                        app.activeBackend.search(
                                            mood.second,
                                            SearchLabels(artist = "Artis", album = "Album", playlist = "Playlist"),
                                        ).tracks
                                    }.getOrDefault(emptyList())
                                    if (found.isNotEmpty()) onPlay(found, 0)
                                }
                            })
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) { Text(mood.first, color = Color.White, fontSize = 13.sp) }
                }
            }
        }

        // ---- hero ----
        if (heroes.isNotEmpty()) item("hero") {
            val pager = rememberPagerState(pageCount = { heroes.size })
            LaunchedEffect(heroAuto, heroes.size) {
                if (!heroAuto || heroes.size < 2) return@LaunchedEffect
                while (true) {
                    delay(5500)
                    pager.animateScrollToPage((pager.currentPage + 1) % heroes.size, animationSpec = tween(700))
                }
            }
            Column(Modifier.padding(top = 18.dp)) {
                HorizontalPager(
                    state = pager,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    pageSpacing = 12.dp,
                ) { page ->
                    val hero = heroes[page]
                    HeroCard(hero, heroGlass, heroBadge) { tick(); onPlay(hero.list, hero.index) }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(heroes.size) { i ->
                        val width by animateDpAsState(if (i == pager.currentPage) 20.dp else 6.dp, tween(300), label = "dot")
                        Box(
                            Modifier.padding(horizontal = 3.dp).height(6.dp).width(width).clip(CircleShape)
                                .background(if (i == pager.currentPage) Color.White else Color.White.copy(alpha = 0.3f)),
                        )
                    }
                }
            }
        }

        // ---- lanjutkan mendengar ----
        if (showRecent && recent.isNotEmpty()) {
            item("recent-h") { JemciHeading("Lanjutkan Mendengar") }
            item("recent") {
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    itemsIndexed(recent.take(15)) { i, t -> JemciCard(t, 132) { tick(); onPlay(recent, i) } }
                }
            }
        }

        // ---- mulai cepat ----
        if (showQuick && quick.isNotEmpty()) {
            item("quick-h") { JemciHeading("Mulai Cepat") }
            item("quick") {
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    quick.chunked(2).forEachIndexed { row, pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEachIndexed { col, t ->
                                QuickCell(t, Modifier.weight(1f)) { tick(); onPlay(quick, row * 2 + col) }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // ---- rilis terbaru ----
        item("shelf-h-new") { JemciHeading(JemciShelves.shelves[0].title) }
        item("shelf-new") {
            TrackShelf(JemciShelves.shelves[0], spotify, shelves, gate) { list, i -> tick(); onPlay(list, i) }
        }

        // ---- global top 20 ----
        if (showTop) {
            item("top-h") { JemciHeading("Global Top 20") }
            val top = globalTracks.filterNot { isHiddenFromTop(it) }.distinctBy { it.uri }.take(20)
            if (top.isEmpty()) item("top-skel") { ShelfSkeleton(count = 4, size = 124) }
            itemsIndexed(top, key = { _, t -> "top-" + t.uri }) { i, t ->
                JemciTrackRow(
                    track = t,
                    rank = i + 1,
                    thumb = 50.dp,
                    liked = t.uri in liked,
                    onLike = { tick(); app.likedStore.toggle(t.uri) },
                    onClick = { tick(); onPlay(top, i) },
                )
            }
        }

        // ---- artis terkenal dunia ----
        item("artists-h") { JemciHeading("Artis Dunia") }
        item("artists") {
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                itemsIndexed(JemciShelves.artistNames, key = { _, n -> n }) { _, artist ->
                    LaunchedEffect(artist, spotify) {
                        if (artists[artist] == null) {
                            gate.withPermit {
                                val card = JemciShelves.loadArtist(app, artist, spotify) { artists[artist] = it }
                                if (card != null) artists[artist] = card
                            }
                        }
                    }
                    val card = artists[artist]
                    ArtistCircle(artist, card?.photoUrl) {
                        tick()
                        val uri = card?.artistUri
                        if (!uri.isNullOrBlank()) {
                            onOpenArtist(SearchItem(uri, artist, "Artis", card.photoUrl))
                        } else {
                            val tracks = card?.tracks.orEmpty()
                            if (tracks.isNotEmpty()) onPlay(tracks, 0)
                        }
                    }
                }
            }
        }

        // ---- r&b, hip-hop, galau ----
        JemciShelves.shelves.drop(1).forEach { shelf ->
            item("shelf-h-" + shelf.id) { JemciHeading(shelf.title) }
            item("shelf-" + shelf.id) {
                TrackShelf(shelf, spotify, shelves, gate) { list, i -> tick(); onPlay(list, i) }
            }
        }

        // ---- negara ----
        if (showCountries) {
            JemciTrending.regions.filter { it.code != JemciTrending.global.code }.forEach { r ->
                item("c-h-" + r.code) { JemciHeading("${r.flag} Trending ${r.label}") }
                item("c-" + r.code) {
                    LaunchedEffect(r.code, spotify) {
                        if (charts[r.code].isNullOrEmpty()) {
                            gate.withPermit {
                                val list = JemciShelves.loadChart(app, r, spotify) { if (it.isNotEmpty()) charts[r.code] = it }
                                if (list.isNotEmpty()) charts[r.code] = list
                            }
                        }
                    }
                    val list = charts[r.code].orEmpty()
                    if (list.isEmpty()) {
                        ShelfSkeleton(count = 4, size = 132)
                    } else {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            itemsIndexed(list.take(20)) { i, track ->
                                JemciCard(track, 132) { tick(); onPlay(list, i) }
                            }
                        }
                    }
                }
            }
        }

        if (heroes.isEmpty() && globalTracks.isEmpty()) item("loading") {
            Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
                Text("Memuat musik untukmu…", color = InkDim)
            }
        }
    }

    if (historyDialog) {
        AlertDialog(
            onDismissRequest = { historyDialog = false },
            confirmButton = { TextButton({ historyDialog = false }) { Text("Tutup") } },
            title = { Text("Riwayat putar") },
            text = {
                if (recent.isEmpty()) Text("Belum ada lagu yang diputar.")
                else LazyColumn(Modifier.height(360.dp)) {
                    itemsIndexed(recent.take(40)) { i, t ->
                        Row(
                            Modifier.fillMaxWidth().clickable { historyDialog = false; onPlay(recent, i) }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Artwork(url = t.artworkUrl, title = t.name, modifier = Modifier.size(44.dp), corner = 8.dp, decodeSize = 44.dp)
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(t.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(t.artist, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
        )
    }
}

/** Judul yang tidak ditampilkan di Global Top 20 (kompilasi dan lagu yang diminta dihapus). */
private val HiddenTopTitles = listOf("top 100 songs", "top hits 2026", "multo (stripped")

private fun isHiddenFromTop(t: CatalogTrack): Boolean {
    val name = t.name.trim().lowercase()
    return HiddenTopTitles.any { name.startsWith(it) }
}

/** Satu rak lagu yang dimuat malas: baru meminta data saat barisnya disusun (mendekati layar). */
@Composable
private fun TrackShelf(
    shelf: JemciShelves.Shelf,
    spotify: Boolean,
    store: MutableMap<String, List<CatalogTrack>>,
    gate: Semaphore,
    onPlay: (List<CatalogTrack>, Int) -> Unit,
) {
    val app = jemciContext()
    LaunchedEffect(shelf.id, spotify) {
        if (store[shelf.id].isNullOrEmpty()) {
            gate.withPermit {
                val list = JemciShelves.loadShelf(app, shelf, spotify) { if (it.isNotEmpty()) store[shelf.id] = it }
                if (list.isNotEmpty()) store[shelf.id] = list
            }
        }
    }
    val list = store[shelf.id].orEmpty()
    if (list.isEmpty()) {
        ShelfSkeleton(count = 4, size = 132)
    } else {
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            itemsIndexed(list.take(20)) { i, t -> JemciCard(t, 132) { onPlay(list, i) } }
        }
    }
}

/** Foto bulat artis dengan namanya di bawah. */
@Composable
private fun ArtistCircle(name: String, photoUrl: String?, onClick: () -> Unit) {
    Column(
        Modifier.width(92.dp).pressable(onClick, pressedScale = 0.94f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(92.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.07f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (photoUrl != null) {
                Artwork(url = photoUrl, title = name, modifier = Modifier.fillMaxSize(), corner = 46.dp, decodeSize = 92.dp)
            } else {
                Text(name.take(1), color = InkDim, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(
            name,
            color = Ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** Kotak abu pengganti selagi rak belum terisi, supaya halaman tidak melompat. */
@Composable
private fun ShelfSkeleton(count: Int, size: Int) {
    Row(
        Modifier.padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        repeat(count) {
            Box(
                Modifier
                    .size(size.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.06f)),
            )
        }
    }
}

@Composable
private fun RoundIcon(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)).pressable(onClick, pressedScale = 0.9f),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun HeroCard(hero: Hero, glass: Boolean, badge: Boolean, onPlay: () -> Unit) {
    val playButton by rememberJemci(JemciPrefs.HERO_PLAY)
    val tone by rememberArtworkColor(hero.track.artworkUrl)
    val base = tone ?: Color(0xFF3A1D6E)
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (glass) Brush.linearGradient(listOf(Color(0xFF1C1C1E), base.copy(alpha = 0.92f), base.copy(alpha = 0.55f)))
                else Brush.linearGradient(listOf(Color(0xFF1C1C1E), Color(0xFF2A2A2E))),
            )
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.05f))), shape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(url = hero.track.artworkUrl, title = hero.track.name, modifier = Modifier.size(112.dp), corner = 16.dp, decodeSize = 112.dp)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            if (badge) {
                Text(
                    hero.badge,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    maxLines = 1,
                )
                Spacer(Modifier.height(8.dp))
            }
            Text(hero.track.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 22.sp)
            Text(hero.track.artist, color = Color.White.copy(alpha = 0.66f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            if (playButton) Row(
                Modifier.clip(RoundedCornerShape(50)).background(Color.White).pressable(onPlay, pressedScale = 0.94f).padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(15.dp))
                Text("Putar", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp))
            }
        }
    }
}

@Composable
private fun JemciCard(track: CatalogTrack, size: Int, onClick: () -> Unit) {
    Column(Modifier.width(size.dp).pressable(onClick, pressedScale = 0.96f)) {
        Artwork(url = track.artworkUrl, title = track.name, modifier = Modifier.size(size.dp), corner = 14.dp, decodeSize = size.dp)
        Text(track.name, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
        Text(track.artist, color = InkDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QuickCell(track: CatalogTrack, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier.height(54.dp).clip(shape).background(Color(0xFF1A1A1A)).border(0.75.dp, Color.White.copy(alpha = 0.1f), shape).pressable(onClick, pressedScale = 0.97f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(url = track.artworkUrl, title = track.name, modifier = Modifier.size(54.dp), corner = 0.dp, decodeSize = 54.dp)
        Text(track.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 12.dp))
    }
}
