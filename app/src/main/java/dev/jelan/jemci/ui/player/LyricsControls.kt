package dev.jelan.jemci.ui.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Pengaturan lirik yang dulu berupa tiga tombol bulat di sisi panel lirik
 * (sumber lirik, terjemahan, pelafalan; karaoke ikut di kolom yang sama).
 * Sejak 1.0.0 semuanya ada di menu titik tiga pemutar, jadi keadaannya dipegang
 * di sini: menu menulis, panel lirik ([LyricsStage]) membaca dan mengerjakannya.
 */
object LyricsControls {
    /** Terjemahan di bawah tiap baris. Mati lagi setiap lagu berganti. */
    var translated by mutableStateOf(false)

    /** Lafal huruf Latin di bawah tiap baris, untuk lagu beraksara lain. */
    var romanized by mutableStateOf(false)

    /** Penerjemah sedang bekerja; ditulis oleh panel lirik. */
    var translating by mutableStateOf(false)

    /** Diminta menu \"Sumber lirik\"; panel lirik membukanya lalu menurunkannya lagi. */
    var openSources by mutableStateOf(false)

    /** Lirik yang terakhir dipakai untuk mengatur ulang dua saklar di atas. */
    internal var forLyrics: Any? = null
}
