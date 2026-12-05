package dev.jelan.jemci.ui.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jelan.jemci.backend.BackendId
import dev.jelan.jemci.data.JemciAudio
import dev.jelan.jemci.data.JemciPrefs
import dev.jelan.jemci.data.PreferencesStore
import dev.jelan.jemci.data.rememberJemci
import dev.jelan.jemci.ui.glass.pressable
import dev.jelan.jemci.ui.jemci.jemciAppear
import dev.jelan.jemci.ui.jemci.jemciContext
import dev.jelan.jemci.ui.theme.Ink
import dev.jelan.jemci.ui.theme.InkDim

/**
 * Halaman "Fitur Jemci": sumber musik (YouTube Music / Spotify) dan 30 toggle
 * yang dikelompokkan. Tiap kelompok terlipat secara bawaan supaya halaman
 * tidak menumpuk; ketuk judul kelompok untuk membukanya.
 */
@Composable
fun JemciSettingsPage(
    contentPadding: PaddingValues,
    header: @Composable () -> Unit,
) {
    val app = jemciContext()
    val backend by app.preferences.backend.collectAsStateWithLifecycle()
    var openGroup by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 32.dp,
        ),
    ) {
        item("head") { header() }

        item("source") {
            Card(Modifier.jemciAppear(0)) {
                Text("Sumber musik", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("Ganti antara YouTube Music dan Spotify di sini.", color = InkDim, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SourceChip("YouTube Music", backend == BackendId.YOUTUBE_MUSIC, Modifier.weight(1f)) { app.preferences.setBackend(BackendId.YOUTUBE_MUSIC) }
                    SourceChip("Spotify", backend == BackendId.SPOTIFY, Modifier.weight(1f)) { app.preferences.setBackend(BackendId.SPOTIFY) }
                }
            }
        }

        JemciPrefs.Group.entries.forEachIndexed { gi, group ->
            val items = JemciPrefs.toggles.filter { it.group == group }
            item("group-" + group.name) {
                val open = openGroup == group.name
                val arrow by animateFloatAsState(if (open) 180f else 0f, tween(300, easing = FastOutSlowInEasing), label = "arrow")
                Card(Modifier.jemciAppear(gi + 1).animateContentSize(tween(320, easing = FastOutSlowInEasing))) {
                    Row(
                        Modifier.fillMaxWidth().clickable { openGroup = if (open) "" else group.name },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(group.title, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("${group.summary} \u2022 ${items.size} pilihan", color = InkDim, fontSize = 13.sp)
                        }
                        Icon(Icons.Filled.KeyboardArrowDown, null, tint = InkDim, modifier = Modifier.rotate(arrow))
                    }
                    if (open) {
                        Spacer(Modifier.height(8.dp))
                        items.forEach { toggle -> ToggleRow(toggle) }
                    }
                }
            }
        }

        item("reset") {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Pulihkan semua ke bawaan",
                    color = Ink,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.1f))
                        .pressable({
                            JemciPrefs.resetAll(app)
                            JemciAudio.setHd(app, true)
                            app.preferences.setAutoplayInfinite(true)
                            app.preferences.setTrimSilence(true)
                            JemciAudio.setCrossfade(app, false)
                        })
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.07f))
            .border(0.75.dp, Color.White.copy(alpha = 0.14f), shape)
            .padding(18.dp),
    ) { content() }
}

@Composable
private fun SourceChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.07f))
            .border(if (selected) 1.5.dp else 0.75.dp, if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.16f), shape)
            .pressable(onClick, pressedScale = 0.96f)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Ink, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) }
}

@Composable
private fun ToggleRow(toggle: JemciPrefs.Toggle) {
    val app = jemciContext()
    val checked: Boolean = when (toggle.key) {
        JemciPrefs.HD_AUDIO -> app.preferences.youtubeQuality.collectAsStateWithLifecycle().value == PreferencesStore.YouTubeQuality.HIGH
        JemciPrefs.AUTO_QUEUE -> app.preferences.autoplayInfinite.collectAsStateWithLifecycle().value
        JemciPrefs.TRIM_SILENCE -> app.preferences.trimSilence.collectAsStateWithLifecycle().value
        JemciPrefs.CROSSFADE -> app.crossfade.seconds.collectAsStateWithLifecycle().value > 0
        else -> rememberJemci(toggle.key).value
    }
    val change: (Boolean) -> Unit = { value ->
        when (toggle.key) {
            JemciPrefs.HD_AUDIO -> JemciAudio.setHd(app, value)
            JemciPrefs.AUTO_QUEUE -> app.preferences.setAutoplayInfinite(value)
            JemciPrefs.TRIM_SILENCE -> app.preferences.setTrimSilence(value)
            JemciPrefs.CROSSFADE -> JemciAudio.setCrossfade(app, value)
            else -> JemciPrefs.set(app, toggle.key, value)
        }
    }
    Row(
        Modifier.fillMaxWidth().clickable { change(!checked) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(toggle.title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(toggle.summary, color = InkDim, fontSize = 13.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = change,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedThumbColor = Color.White,
                uncheckedTrackColor = Color.White.copy(alpha = 0.16f),
                uncheckedThumbColor = Color.White.copy(alpha = 0.8f),
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}
