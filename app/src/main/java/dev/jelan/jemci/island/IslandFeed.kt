package dev.jelan.jemci.island

import android.app.Service
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import dev.jelan.jemci.JemciApplication
import dev.jelan.jemci.backend.lyrics.LyricsLibrary
import dev.jelan.jemci.data.LyricLine
import dev.jelan.jemci.data.Lyrics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Menyuplai [IslandBridge] dengan lagu yang sedang diputar.
 *
 * Hidup dan mati bersama [dev.jelan.jemci.playback.PlaybackService]. Membaca lewat
 * MediaController ke sesi service itu sendiri, jadi yang digambar overlay persis
 * yang dilihat layar-layar aplikasi dan notifikasi, dan tombolnya melewati jalur
 * yang sama dengan widget.
 *
 * Semua dipanggil dari thread utama.
 */
class IslandFeed(
    private val service: Service,
    private val scope: CoroutineScope,
    private val token: SessionToken,
) {
    private var controller: MediaController? = null
    private var loop: Job? = null
    private var lyricsJob: Job? = null
    private var upgradesJob: Job? = null

    private var lyrics: Lyrics? = null
    /** Lagu yang liriknya sudah diminta atau sedang diminta. */
    private var lyricsFor: String? = null

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) = publish()
        override fun onIsPlayingChanged(isPlaying: Boolean) = publish()
        override fun onPlaybackStateChanged(playbackState: Int) = publish()
        override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) = publish()
    }

    fun start() {
        val future = MediaController.Builder(service, token).buildAsync()
        future.addListener(
            {
                controller = runCatching { future.get() }.getOrNull()
                controller?.addListener(listener)
                publish()
            },
            ContextCompat.getMainExecutor(service),
        )

        IslandBridge.commands = object : IslandCommands {
            override fun previous() {
                controller?.seekToPrevious()
            }

            override fun toggle() {
                controller?.let { if (it.isPlaying || it.playWhenReady) it.pause() else it.play() }
            }

            override fun next() {
                controller?.seekToNext()
            }

            override fun seekFraction(fraction: Float) {
                val c = controller ?: return
                val duration = c.duration
                if (duration == C.TIME_UNSET || duration <= 0) return
                c.seekTo((duration * fraction.coerceIn(0f, 1f)).toLong())
                publish()
            }
        }

        loop = scope.launch {
            while (isActive) {
                publish()
                delay(if (IslandBridge.fastTick) TICK_FAST_MS else TICK_SLOW_MS)
            }
        }

        // Kata yang lebih baik ditemukan setelah lagunya sempat tampil.
        upgradesJob = scope.launch {
            LyricsLibrary.upgrades.collect { (uri, better) ->
                if (uri == lyricsFor) lyrics = better
            }
        }
    }

    fun stop() {
        loop?.cancel()
        lyricsJob?.cancel()
        upgradesJob?.cancel()
        controller?.removeListener(listener)
        controller?.release()
        controller = null
        IslandBridge.commands = null
        IslandBridge.now.value = IslandNow()
    }

    private fun publish() {
        // Mati: tidak ada yang digambar, jadi tidak ada yang perlu dibaca.
        if (!IslandStore.config.value.enabled) {
            if (IslandBridge.now.value.hasItem) IslandBridge.now.value = IslandNow()
            return
        }
        val c = controller ?: return
        val item = c.currentMediaItem
        val metadata = item?.mediaMetadata
        val title = metadata?.title?.toString().orEmpty()
        if (item == null || title.isBlank()) {
            IslandBridge.now.value = IslandNow()
            return
        }
        val artist = metadata?.artist?.toString().orEmpty()
        val position = c.currentPosition.coerceAtLeast(0L)
        val duration = c.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L

        followLyrics(item.mediaId, title, artist, duration)

        IslandBridge.now.value = IslandNow(
            hasItem = true,
            title = title,
            artist = artist,
            artworkUrl = metadata?.artworkUri?.toString(),
            playing = c.isPlaying || (c.playWhenReady && c.playbackState == Player.STATE_BUFFERING),
            positionMs = position,
            durationMs = duration,
            lyric = if (IslandBridge.wantsLyrics) lineAt(position) else null,
            lyricEndMs = if (IslandBridge.wantsLyrics) lineEnd(position) else 0L,
        )
    }

    /** Meminta lirik lagu ini sekali, hanya saat overlay memang membutuhkannya. */
    private fun followLyrics(uri: String, title: String, artist: String, durationMs: Long) {
        if (!IslandBridge.wantsLyrics) {
            if (lyricsFor != null && lyricsFor != uri) {
                lyricsFor = null
                lyrics = null
                lyricsJob?.cancel()
            }
            return
        }
        if (lyricsFor == uri) return
        lyricsFor = uri
        lyrics = null
        lyricsJob?.cancel()
        val app = service.application as JemciApplication
        lyricsJob = scope.launch {
            val found = runCatching { app.activeBackend.lyrics(uri, title, artist, durationMs) }.getOrNull()
            // Hanya bila ini masih lagu yang sama.
            if (lyricsFor == uri) lyrics = found
        }
    }

    private fun lineAt(positionMs: Long): LyricLine? {
        val found = lyrics?.takeIf { it.synced } ?: return null
        // Sedikit lebih awal: baris yang baru mulai tidak terasa telat.
        val at = positionMs + EARLY_MS
        var current: LyricLine? = null
        for (line in found.lines) {
            val start = line.startTimeMs ?: continue
            if (start <= at) current = line else break
        }
        return current?.takeIf { it.text.isNotBlank() }
    }

    /** Akhir baris sekarang: awal baris berikutnya, dibatasi kira-kira lama menyanyikannya. */
    private fun lineEnd(positionMs: Long): Long {
        val line = lineAt(positionMs) ?: return 0L
        val start = line.startTimeMs ?: return 0L
        val guess = start + line.text.length * 110L
        val next = lyrics?.lines?.firstOrNull { (it.startTimeMs ?: 0L) > start }?.startTimeMs
        return if (next != null) minOf(next, guess) else guess
    }

    private companion object {
        const val TICK_FAST_MS = 250L
        const val TICK_SLOW_MS = 1_000L
        const val EARLY_MS = 150L
    }
}
