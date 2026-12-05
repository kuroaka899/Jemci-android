package dev.jelan.jemci.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import dev.jelan.jemci.ui.theme.Ink

/**
 * Judul halaman utama (Pustaka, Baru, dan seterusnya).
 *
 * Dulu digambar dengan huruf kotak ala piksel; Jemci memakai font biasa yang
 * tebal. [height] tetap dipakai sebagai ukuran supaya semua pemanggil lama
 * tidak perlu diubah.
 */
@Composable
fun JemciTitle(
    text: String,
    height: Dp,
    modifier: Modifier = Modifier,
    color: Color = Ink,
) {
    val size = with(LocalDensity.current) { (height * 1.7f).toSp() }
    Text(
        text,
        modifier = modifier.semantics { heading() },
        color = color,
        fontSize = size,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
    )
}
