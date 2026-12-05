package dev.jelan.jemci.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Warna tema pilihan pengguna. Indeks 0 = otomatis (mengikuti cover lagu). */
object AccentThemes {
    class Entry(val name: String, val color: Color?)

    val all: List<Entry> = listOf(
        Entry("Auto", null),
        Entry("Putih", Color(0xFFF2F2F5)),
        Entry("Merah", Color(0xFFFF4D5E)),
        Entry("Oranye", Color(0xFFFF8A3D)),
        Entry("Kuning", Color(0xFFFFD84D)),
        Entry("Hijau", Color(0xFF3DDC84)),
        Entry("Tosca", Color(0xFF2DD4C4)),
        Entry("Biru", Color(0xFF4D9BFF)),
        Entry("Ungu", Color(0xFF9B6BFF)),
        Entry("Pink", Color(0xFFFF6BB5)),
        Entry("Emas", Color(0xFFE6B94D)),
    )

    private const val FILE = "jemci_theme"
    private const val KEY = "accent_index"

    var selected: Int by mutableStateOf(0)
        private set

    val current: Color? get() = all.getOrNull(selected)?.color

    fun load(context: Context) {
        selected = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt(KEY, 0)
            .coerceIn(0, all.lastIndex)
    }

    fun select(context: Context, index: Int) {
        selected = index.coerceIn(0, all.lastIndex)
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putInt(KEY, selected).apply()
    }
}
