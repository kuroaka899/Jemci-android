package dev.jelan.jemci.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.jelan.jemci.ui.components.ProfilePicture
import dev.jelan.jemci.ui.jemci.jemciContext
import dev.jelan.jemci.ui.theme.AccentThemes
import dev.jelan.jemci.ui.theme.Ink
import dev.jelan.jemci.ui.theme.InkDim

private const val SUPPORT_URL = "https://bagibagi.co/jelan"
private const val SUPPORT_EMAIL = "stokrpip@gmail.com"

/**
 * Kartu akun: foto profil (otomatis dari Google), nama, keterangan, dan tombol
 * "Masuk" berlogo Google selama belum tersambung.
 */
@Composable
internal fun JemciAccountCard(
    name: String?,
    avatarUrl: String?,
    connected: Boolean,
    note: String,
    onSignIn: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Ink.copy(alpha = 0.07f))
            .border(0.75.dp, Ink.copy(alpha = 0.1f), shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfilePicture(
            url = avatarUrl,
            name = name,
            size = 62.dp,
            modifier = Modifier.size(62.dp),
            decodeSize = 62.dp,
        )
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                name ?: "Not connected",
                color = Ink,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(note, color = InkDim, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (!connected) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
                    .clickable(onClick = onSignIn)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "G",
                    style = TextStyle(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF4285F4), Color(0xFFEA4335), Color(0xFFFBBC05), Color(0xFF34A853)),
                        ),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text("Masuk", color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
            }
        } else {
            Icon(Icons.Filled.ChevronRight, null, tint = InkDim, modifier = Modifier.size(24.dp))
        }
    }
}

/** Halaman utama Pengaturan: kartu akun, Preferensi, Aplikasi, dan Keluar. */
@Composable
internal fun JemciSettingsIndex(
    name: String?,
    avatarUrl: String?,
    connected: Boolean,
    note: String,
    onSignIn: () -> Unit,
    onAccount: () -> Unit,
    onJemci: () -> Unit,
    onPlayback: () -> Unit,
    onEqualizer: () -> Unit,
    onTheme: () -> Unit,
    onGlass: () -> Unit,
    onIsland: () -> Unit,
    onDownloads: () -> Unit,
    onApp: () -> Unit,
    onAbout: () -> Unit,
    onSupport: () -> Unit,
    onLogOut: () -> Unit,
) {
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        JemciAccountCard(name, avatarUrl, connected, note, onSignIn, onAccount)

        SectionTitle("Preferensi")
        RowsCard {
            IndexRow(Icons.Filled.MusicNote, "Fitur Jemci", "Musik, audio HD, lirik, dan lainnya", onJemci)
            IndexRow(Icons.Filled.PlayArrow, "Playback", "Pengaturan pemutaran musik", onPlayback)
            IndexRow(Icons.Filled.Tune, "Equalizer", "Atur kualitas suara sesuai selera", onEqualizer)
            IndexRow(Icons.Filled.Palette, "Tema", "Ubah tampilan aplikasi", onTheme)
            IndexRow(Icons.Filled.Layers, "Glass", "Efek visual transparan", onGlass)
            IndexRow(Icons.Filled.MusicNote, "Dynamic Island", "Kapsul musik melayang di atas aplikasi lain", onIsland, last = true)
        }

        SectionTitle("Aplikasi")
        RowsCard {
            IndexRow(Icons.Filled.Download, "Unduhan", "Kelola file yang diunduh", onDownloads)
            IndexRow(Icons.Filled.Apps, "Aplikasi", "Informasi aplikasi & versi", onApp)
            IndexRow(Icons.Outlined.Info, "Tentang", "Versi aplikasi dan lisensi", onAbout)
            IndexRow(Icons.Filled.Headset, "Dukungan", "Bantuan dan laporan masalah", onSupport, last = true)
        }

        val shape = RoundedCornerShape(22.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .border(1.dp, Ink.copy(alpha = 0.14f), shape)
                .clickable(onClick = onLogOut)
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, null, tint = Ink, modifier = Modifier.size(24.dp))
            Text("Keluar", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Row(Modifier.padding(start = 2.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(20.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        Text(text, color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
    }
}

@Composable
private fun RowsCard(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Ink.copy(alpha = 0.07f))
            .border(0.75.dp, Ink.copy(alpha = 0.1f), shape),
    ) { content() }
}

@Composable
private fun IndexRow(icon: ImageVector, title: String, summary: String, onClick: () -> Unit, last: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Ink, modifier = Modifier.size(30.dp))
        Column(Modifier.weight(1f).padding(start = 18.dp)) {
            Text(title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(summary, color = InkDim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = InkDim, modifier = Modifier.size(24.dp))
    }
    if (!last) Box(Modifier.padding(start = 66.dp, end = 12.dp).fillMaxWidth().height(0.75.dp).background(Ink.copy(alpha = 0.08f)))
}

/** Halaman Tema: pilih warna aksen aplikasi. */
@Composable
internal fun ThemeSettingsPage(
    contentPadding: PaddingValues,
    header: @Composable () -> Unit,
    onAdvanced: () -> Unit,
) {
    val context = jemciContext()
    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 32.dp,
        ),
    ) {
        item("head") { header() }
        item("accent") {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Warna tema", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                AccentThemes.all.chunked(4).forEach { rowEntries ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        rowEntries.forEach { entry ->
                            val index = AccentThemes.all.indexOf(entry)
                            val picked = AccentThemes.selected == index
                            Box(
                                Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(entry.color ?: Color(0xFF6B5BFF))
                                    .border(if (picked) 3.dp else 0.dp, Color.White, CircleShape)
                                    .clickable { AccentThemes.select(context, index) },
                                contentAlignment = Alignment.Center,
                            ) { if (entry.color == null) Text("A", color = Color.White, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
        item("more") {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                RowsCard {
                    IndexRow(Icons.Filled.Palette, "Tampilan lanjutan", "Mode gelap/terang, font, bilah", onAdvanced, last = true)
                }
            }
        }
    }
}

/** Halaman Dukungan: laporan masalah dan dukungan pengembang. */
@Composable
internal fun SupportSettingsPage(
    contentPadding: PaddingValues,
    header: @Composable () -> Unit,
    onAbout: () -> Unit,
) {
    val uri = LocalUriHandler.current
    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 32.dp,
        ),
    ) {
        item("head") { header() }
        item("rows") {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                RowsCard {
                    IndexRow(Icons.Filled.Headset, "Kirim masukan", SUPPORT_EMAIL, { uri.openUri("mailto:$SUPPORT_EMAIL") })
                    IndexRow(Icons.Outlined.Info, "Laporan masalah", "Simpan laporan dari halaman Tentang", onAbout)
                    IndexRow(Icons.Filled.MusicNote, "Dukung pengembang", SUPPORT_URL.removePrefix("https://"), { uri.openUri(SUPPORT_URL) }, last = true)
                }
            }
        }
    }
}
