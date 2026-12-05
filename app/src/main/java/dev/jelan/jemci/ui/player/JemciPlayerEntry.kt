package dev.jelan.jemci.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.media3.common.util.UnstableApi
import dev.jelan.jemci.data.JemciPrefs
import dev.jelan.jemci.data.rememberJemci
import dev.jelan.jemci.ui.MainViewModel
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.Color
import androidx.media3.common.Player
import dev.jelan.jemci.ui.glass.backdrop.Backdrop

/**
 * Pintu masuk pemutar. Memakai desain Jemci ([JemciPlayerBody]); toggle "Pemutar klasik"
 * di pengaturan mengembalikan pemutar lama ([LegacyPlayerScreen]) dengan parameter yang sama.
 */
@UnstableApi
@Composable
fun PlayerScreen(

    state: PlaybackState,
    /**
     * Spotify's DJ is talking: its lights take the place of the cover, since
     * the song they would show has not started. See DjVoice.
     */
    djSpeaking: Boolean = false,
    /** Read only inside the waveform, to keep position updates off the rest. */
    positionMs: State<Long>,
    onCollapse: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    queue: List<QueueEntry>,
    lyrics: dev.jelan.jemci.data.Lyrics?,
    lyricsLoading: Boolean,
    /** The song the lyrics are for, so the panel can ask every source about it. */
    lyricsQuery: dev.jelan.jemci.backend.lyrics.LyricsQuery? = null,
    /** Words picked from another source in the panel. */
    onLyricsChosen: (dev.jelan.jemci.data.Lyrics) -> Unit = {},
    /** Who made the track, for the credits panel; null until it is asked for. */
    credits: dev.jelan.jemci.backend.spotify.SpotifyCredits.Credits?,
    creditsLoading: Boolean,
    /** Asked for when the credits panel is opened, and not before. */
    onWantCredits: (String?) -> Unit,
    onPlayQueueItem: (Int) -> Unit,
    /** Reordering, removing and the rest of what the queue sheet does. */
    queueActions: QueueActions,
    /** The music video for this track, when the catalogue has one. */
    videoFileId: String? = null,
    /** Whether the listener has asked to watch rather than listen. */
    videoMode: Boolean = false,
    onToggleVideo: () -> Unit = {},
    reverb: Float,
    onSpeed: (Float) -> Unit,
    onPitch: (Float) -> Unit,
    onReverb: (Float) -> Unit,
    presets: List<dev.jelan.jemci.playback.EffectPreset>,
    onApplyPreset: (dev.jelan.jemci.playback.EffectPreset) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    /**
     * The app-wide backdrop, shared rather than built here: this screen covers
     * the same blurred artwork the rest of the app already draws, and recording
     * a second copy of it would be two full-screen blurs for one image.
     */
    backdrop: Backdrop,
    /** The track's Canvas clip, or null when it has none. */
    canvas: dev.jelan.jemci.data.CanvasClip?,
    /**
     * The tall picture the record carries, where the catalogue has one.
     *
     * A song has one square cover and nothing else; the extended artwork
     * belongs to its album, which is where the reference's own player takes it
     * from as well. Null falls back to the square cover.
     */
    /** The colours the catalogue filed with this artwork; see CoverAura. */
    catalogPalette: List<String> = emptyList(),
    /**
     * The foot of the Canvas, across its width, as it plays.
     *
     * The field this player sits on is built from the cover, and a Canvas is
     * very often nothing like its sleeve: the clip faded into a colour that was
     * not in it. Empty whenever no clip is showing, which puts the cover's own
     * colours back.
     */
    onClipColumns: (List<Color>) -> Unit = {},
    coverHeroUrl: String? = null,
    /** And the moving version of it, for the records that have one. */
    coverMotionUrl: String? = null,
    /**
     * The catalogue's own square scan, for the records with no tall picture.
     *
     * Better than falling straight back to the cover the queue carries: that
     * one is sized for a list row, and this screen enlarges whatever it is
     * given to fill a phone.
     */
    coverSquareUrl: String? = null,
    /**
     * The other catalogue has not answered yet.
     *
     * Holds the queue's own cover back for that moment: it is the fallback, and
     * drawing it first only to replace it with a sharper copy of the same
     * picture is the swap the listener sees.
     */
    coverPending: Boolean = false,
    /** See MiniPlayer: the cover is shared with the bar this screen grew out of. */
    sharedScope: androidx.compose.animation.SharedTransitionScope? = null,
    animatedScope: androidx.compose.animation.AnimatedVisibilityScope? = null,
    /** The Spotify Connect device list, and what to do with it. */
    devices: dev.jelan.jemci.ui.MainViewModel.DevicesState,
    onOpenDevices: () -> Unit,
    onCloseDevices: () -> Unit,
    onRefreshDevices: () -> Unit,
    onSelectDevice: (String) -> Unit,
    /**
     * Opens the "add to playlist" sheet.
     *
     * The sheet itself is drawn by the app rather than by this screen: the track
     * rows in the library open the same one, and two copies would be two states
     * of one thing.
     */
    onAddToPlaylist: () -> Unit,
    /**
     * Opens an artist, a playlist or an album by uri, with a name to show while
     * it loads. The player closes itself first; see the two callers.
     */
    onOpenUri: (String, String) -> Unit = { _, _ -> },
    /** Opens the record the playing track is on; null when there is none. */
    onOpenAlbum: (() -> Unit)? = null,
    /**
     * Whether this track is already in one of the account's playlists.
     *
     * Only ever true when it is known to be; see MainViewModel.inPlaylists. A
     * button that says "add" over a track that is already there is a small lie,
     * and the answer is cheap for anything the app has already read.
     */
    alreadySaved: Boolean = false,
    /**
     * Whether it is in Liked Songs, which is a different answer and a different
     * mark: a heart, the way every Spotify client says it.
     */
    inLikedSongs: Boolean = false,
    /** Direct toggle for Liked Songs ("Tus me gusta"). */
    onToggleLike: (() -> Unit)? = null,
    /** Starts a station from the current track; null where there is none. */
    onRadio: (() -> Unit)? = null,
    /** 0 belum diunduh, 1 antre/sedang diunduh, 2 sudah ada di ponsel. */
    downloadState: Int = 0,
    /** Progres unduhan 0f..1f bila sedang berjalan. */
    downloadProgress: Float? = null,
    /** Null bila lagu ini tidak bisa disimpan offline. */
    onToggleDownload: (() -> Unit)? = null,
    /** The playlist picker's state, shown in the panel rather than as a sheet. */
    addToPlaylist: MainViewModel.AddToPlaylistState,
    onPickPlaylist: (dev.jelan.jemci.data.CatalogPlaylist) -> Unit,
    /**
     * False when the source has no writable playlists.
     *
     * Adding a track to a playlist goes through the Spotify Web API; on another
     * source the button could only open a picker that fails on every choice.
     */
    playlistEditAvailable: Boolean = true,
    /**
     * Turns the current track's video on or off, or null when it has none.
     *
     * The same track either way — the source reopens on the muxed stream, which
     * carries the picture along with the sound — so the queue, the position and
     * everything else stay as they were.
     */
    onWatchVideo: (() -> Unit)? = null,
    /** Showing the picture right now. */
    videoOn: Boolean = false,
    /** Why the picture is not the song's official video, when it is not. */
    videoNotice: String? = null,
    /** The player to hang the video surface off; null when there is no video. */
    videoPlayer: Player? = null,
    /** Changes when the session starts playing a new video; see VideoStage. */
    videoAttachKey: Any? = null,
    /**
     * False when the source is not Spotify.
     *
     * Connect is Spotify's own protocol for handing playback to another
     * speaker; on any other source the button would open a list that can only
     * ever be empty, so it is not drawn at all.
     */
    connectAvailable: Boolean = true,
    /** Whether the sound is coming out of another of the account's devices. */
    onAnotherDevice: Boolean = false,
) {
    LegacyPlayerScreen(
            state = state,
            djSpeaking = djSpeaking,
            positionMs = positionMs,
            onCollapse = onCollapse,
            onTogglePlay = onTogglePlay,
            onNext = onNext,
            onPrevious = onPrevious,
            onSeek = onSeek,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            queue = queue,
            lyrics = lyrics,
            lyricsLoading = lyricsLoading,
            lyricsQuery = lyricsQuery,
            onLyricsChosen = onLyricsChosen,
            credits = credits,
            creditsLoading = creditsLoading,
            onWantCredits = onWantCredits,
            onPlayQueueItem = onPlayQueueItem,
            queueActions = queueActions,
            videoFileId = videoFileId,
            videoMode = videoMode,
            onToggleVideo = onToggleVideo,
            reverb = reverb,
            onSpeed = onSpeed,
            onPitch = onPitch,
            onReverb = onReverb,
            presets = presets,
            onApplyPreset = onApplyPreset,
            onSavePreset = onSavePreset,
            onDeletePreset = onDeletePreset,
            backdrop = backdrop,
            canvas = canvas,
            catalogPalette = catalogPalette,
            onClipColumns = onClipColumns,
            coverHeroUrl = coverHeroUrl,
            coverMotionUrl = coverMotionUrl,
            coverSquareUrl = coverSquareUrl,
            coverPending = coverPending,
            sharedScope = sharedScope,
            animatedScope = animatedScope,
            devices = devices,
            onOpenDevices = onOpenDevices,
            onCloseDevices = onCloseDevices,
            onRefreshDevices = onRefreshDevices,
            onSelectDevice = onSelectDevice,
            onAddToPlaylist = onAddToPlaylist,
            onOpenUri = onOpenUri,
            onOpenAlbum = onOpenAlbum,
            alreadySaved = alreadySaved,
            inLikedSongs = inLikedSongs,
            onToggleLike = onToggleLike,
            onRadio = onRadio,
            downloadState = downloadState,
            downloadProgress = downloadProgress,
            onToggleDownload = onToggleDownload,
            addToPlaylist = addToPlaylist,
            onPickPlaylist = onPickPlaylist,
            playlistEditAvailable = playlistEditAvailable,
            onWatchVideo = onWatchVideo,
            videoOn = videoOn,
            videoNotice = videoNotice,
            videoPlayer = videoPlayer,
            videoAttachKey = videoAttachKey,
            connectAvailable = connectAvailable,
            onAnotherDevice = onAnotherDevice,
        )
}
