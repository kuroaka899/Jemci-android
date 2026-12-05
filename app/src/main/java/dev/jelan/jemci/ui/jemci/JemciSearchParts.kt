package dev.jelan.jemci.ui.jemci

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.jelan.jemci.data.JemciPrefs
import dev.jelan.jemci.data.SearchHistoryEntry
import dev.jelan.jemci.data.rememberJemci
import dev.jelan.jemci.ui.glass.pressable
import dev.jelan.jemci.ui.theme.Ink
import dev.jelan.jemci.ui.theme.InkDim

/** Kolom pencarian pill penuh: kaca gelap, ikon kaca pembesar, tombol hapus, cahaya putih saat fokus. */
@Composable
fun JemciSearchField(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    var text by remember { mutableStateOf(query) }
    LaunchedEffect(query) { if (query != text) text = query }
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val rim by animateColorAsState(if (focused) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f), label = "searchRim")
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .clip(shape)
            .background(Color(0xFF2A2A2E).copy(alpha = 0.72f))
            .border(if (focused) 1.5.dp else 0.75.dp, rim, shape)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, null, tint = InkDim, modifier = Modifier.size(22.dp))
        Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            if (text.isEmpty()) Text("Cari lagu, artis, atau album", color = InkDim, fontSize = 16.sp, maxLines = 1)
            BasicTextField(
                value = text,
                onValueChange = { text = it; onQuery(it) },
                singleLine = true,
                interactionSource = source,
                textStyle = TextStyle(color = Ink, fontSize = 16.sp),
                cursorBrush = SolidColor(Ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onQuery(text) }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (text.isNotEmpty()) {
            Icon(
                Icons.Filled.Close, "Hapus",
                tint = InkDim,
                modifier = Modifier.size(22.dp).clickable { text = ""; onQuery("") },
            )
        }
    }
}

private class Category(val name: String, val a: Color, val b: Color)

private val CATEGORIES = listOf(
    Category("Pop", Color(0xFFE8115B), Color(0xFFFF6B9D)),
    Category("Hip-Hop", Color(0xFFBA5D07), Color(0xFFFFA24D)),
    Category("K-Pop", Color(0xFF8D67AB), Color(0xFFD59BFF)),
    Category("J-Pop", Color(0xFF1E3264), Color(0xFF4D7BFF)),
    Category("Indie", Color(0xFF148A08), Color(0xFF55D66B)),
    Category("Dangdut", Color(0xFFB02897), Color(0xFFFF73D2)),
    Category("Rock", Color(0xFFE91429), Color(0xFFFF7A5C)),
    Category("Santai", Color(0xFF477D95), Color(0xFF7ED6E8)),
    Category("Anime", Color(0xFF5038A0), Color(0xFF9B8CFF)),
    Category("Romantis", Color(0xFFDC148C), Color(0xFFFF8AC7)),
    Category("R&B", Color(0xFF4C1D95), Color(0xFF9D4EDD)),
    Category("Soul", Color(0xFF7F1D1D), Color(0xFFDC6B5F)),
    Category("Alternative", Color(0xFF334155), Color(0xFF64748B)),
    Category("Electronic", Color(0xFF164E63), Color(0xFF0891B2)),
    Category("House", Color(0xFF312E81), Color(0xFF6366F1)),
    Category("EDM", Color(0xFF581C87), Color(0xFFA855F7)),
    Category("Country", Color(0xFF854D0E), Color(0xFFD6A34A)),
    Category("Latin", Color(0xFF9F1239), Color(0xFFFB7185)),
    Category("Reggae", Color(0xFF166534), Color(0xFF84CC16)),
    Category("Classical", Color(0xFF374151), Color(0xFF9CA3AF)),
    Category("Jazz", Color(0xFF713F12), Color(0xFFD97706)),
    Category("Metal", Color(0xFF27272A), Color(0xFF71717A)),
    Category("Gospel", Color(0xFF1E3A8A), Color(0xFF60A5FA)),
    Category("Afrobeats", Color(0xFF7C2D12), Color(0xFFF97316)),
    Category("Klasik Pop", Color(0xFF831843), Color(0xFFF472B6)),
)

private val coverCache = java.util.concurrent.ConcurrentHashMap<String, String>()

/** Cover album pertama dari hasil pencarian genre; kosong sampai ketemu. */
@Composable
private fun rememberCategoryCover(name: String): String? {
    val app = jemciContext()
    val cover by androidx.compose.runtime.produceState<String?>(coverCache[name], name) {
        if (value == null) {
            val found = runCatching {
                app.activeBackend.search(
                    "$name hits",
                    dev.jelan.jemci.backend.SearchLabels(artist = "Artis", album = "Album", playlist = "Playlist"),
                ).tracks.firstOrNull { !it.artworkUrl.isNullOrBlank() }?.artworkUrl
            }.getOrNull()
            if (found != null) {
                coverCache[name] = found
                value = found
            }
        }
    }
    return cover
}

/** Saat kolom kosong: chip riwayat, lalu grid kategori dua kolom. */
@Composable
fun JemciSearchBrowse(history: List<SearchHistoryEntry>, onQuery: (String) -> Unit) {
    val showHistory by rememberJemci(JemciPrefs.SEARCH_HISTORY)
    val showCats by rememberJemci(JemciPrefs.SEARCH_CATEGORIES)
    Column(Modifier.fillMaxWidth()) {
        if (showHistory && history.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 6.dp),
            ) {
                items(history.take(10), key = { "h-" + it.uri }) { entry ->
                    Text(
                        entry.title,
                        color = Ink,
                        fontSize = 14.sp,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.08f))
                            .pressable({ onQuery(entry.title) }, pressedScale = 0.95f)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
        if (showCats) {
            Text("Jelajahi semua", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, top = 22.dp, bottom = 12.dp))
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CATEGORIES.chunked(2).forEachIndexed { row, pair ->
                    Row(Modifier.fillMaxWidth().jemciAppear(row), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { c ->
                            val shape = RoundedCornerShape(16.dp)
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(78.dp)
                                    .clip(shape)
                                    .background(Brush.linearGradient(listOf(c.a, c.b)))
                                    .pressable({ onQuery(c.name) }, pressedScale = 0.96f)
                                    .padding(14.dp),
                            ) {
                                val cover = rememberCategoryCover(c.name)
                                if (cover != null) {
                                    dev.jelan.jemci.ui.components.Artwork(
                                        url = cover,
                                        title = c.name,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .offset(x = 18.dp, y = 14.dp)
                                            .size(62.dp)
                                            .rotate(22f),
                                        corner = 8.dp,
                                        decodeSize = 62.dp,
                                    )
                                }
                                Text(c.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.align(Alignment.TopStart))
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** Keadaan kosong: ikon + "Tidak ada hasil". */
@Composable
fun JemciNoResults(query: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 80.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Outlined.SearchOff, null, tint = InkDim, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(12.dp))
        Text("Tidak ada hasil", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Coba kata kunci lain untuk \"$query\"", color = InkDim, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp, start = 32.dp, end = 32.dp))
    }
}
