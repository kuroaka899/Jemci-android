package dev.jelan.jemci.ui.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import dev.jelan.jemci.R
import dev.jelan.jemci.backend.BackendId
import dev.jelan.jemci.ui.glass.LocalGlassEffectConfig
import dev.jelan.jemci.ui.glass.backdrop.backdrops.layerBackdrop
import dev.jelan.jemci.ui.glass.backdrop.backdrops.rememberLayerBackdrop
import dev.jelan.jemci.ui.glass.liquidGlass
import dev.jelan.jemci.ui.glass.pressable

private val Ink = Color.White

// Satu bahan kaca untuk KEDUA tombol: transparansi dan blur harus sama.
private val GlassFillTop = Color.White.copy(alpha = 0.14f)
private val GlassFillBottom = Color.White.copy(alpha = 0.04f)
private val GlassRim = Color.White.copy(alpha = 0.34f)
private val Soft = Color(0xFFD9DBEF)

/**
 * Layar login di instalasi baru.
 *
 * Video (res/raw/login_bg.mp4) memenuhi layar dan berulang terus. Suaranya
 * menyala otomatis begitu layar ini tampil, berhenti saat aplikasi ke latar
 * belakang atau layar ini ditutup.
 *
 * Tombolnya kaca (liquid glass): Login dengan Google, "atau", Tanpa Akun.
 * Teks keduanya di tengah, bentuk dan bahan kacanya sama (pil penuh).
 *
 * "Tanpa Akun" memakai YouTube Music, yang memang bisa dipakai tanpa akun.
 */
@OptIn(UnstableApi::class)
@Composable
fun BackendChoiceScreen(onChoose: (BackendId) -> Unit, onSignIn: () -> Unit = {}) {
    // TextureView lewat canvas_surface supaya bisa direkam oleh kaca (lihat CanvasSurface).
    val backdrop = rememberLayerBackdrop()

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        LoginVideo(Modifier.fillMaxSize().layerBackdrop(backdrop))

        // Gelap tipis di bawah supaya tombol tetap terbaca di atas adegan terang.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(300.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))),
        )

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            GlassButton(
                label = "Login dengan Google",
                shape = RoundedCornerShape(29.dp),
                backdrop = backdrop,
                leading = { GoogleG() },
                // Hanya membuka halaman masuk Google. Sumber musik baru dianggap dipilih
                // setelah login berhasil (lihat JemciApp), jadi menekan X di halaman
                // Google kembali ke layar ini, bukan langsung ke Home.
                onClick = onSignIn,
            )

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.weight(1f).height(1.dp).background(Color.White.copy(alpha = 0.28f)))
                Text("atau", color = Soft, fontSize = 13.sp)
                Box(Modifier.weight(1f).height(1.dp).background(Color.White.copy(alpha = 0.28f)))
            }

            GlassButton(
                label = "Tanpa Akun",
                shape = RoundedCornerShape(29.dp),
                backdrop = backdrop,
                leading = { Icon(Icons.Filled.Person, null, tint = Ink, modifier = Modifier.size(22.dp)) },
                onClick = { onChoose(BackendId.YOUTUBE_MUSIC) },
            )
        }
    }
}

@Composable
private fun GlassButton(
    label: String,
    shape: CornerBasedShape,
    backdrop: dev.jelan.jemci.ui.glass.backdrop.Backdrop,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(58.dp)
            .liquidGlass(config = LocalGlassEffectConfig.current, shape = shape, ownBackdrop = backdrop)
            .clip(shape)
            .background(Brush.linearGradient(listOf(GlassFillTop, GlassFillBottom)))
            .border(1.dp, GlassRim, shape)
            .pressable(onClick, pressedScale = 0.98f)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Teks di tengah tombol; ikon di kiri, panah di kanan.
        Text(label, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            leading()
            Box(Modifier.padding(start = 16.dp).width(1.dp).height(24.dp).background(Color.White.copy(alpha = 0.4f)))
            Box(Modifier.weight(1f))
            Icon(Icons.Filled.ChevronRight, null, tint = Ink, modifier = Modifier.size(20.dp))
        }
    }
}

/** Logo "G" Google berwarna, digambar dari drawable. */
@Composable
private fun GoogleG() {
    Image(painterResource(R.drawable.ic_google_g), contentDescription = "Google", modifier = Modifier.size(22.dp))
}

/** Video latar penuh layar, berulang, dengan suara menyala otomatis. */
@OptIn(UnstableApi::class)
@Composable
private fun LoginVideo(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri("android.resource://${context.packageName}/${R.raw.login_bg}"))
            repeatMode = Player.REPEAT_MODE_ONE
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            volume = 1f
            playWhenReady = true   // suara langsung nyala
            prepare()
        }
    }

    DisposableEffect(player, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> player.pause()
                Lifecycle.Event.ON_RESUME -> player.play()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            (android.view.LayoutInflater.from(ctx).inflate(R.layout.canvas_surface, null) as PlayerView)
                .also { it.player = player }
        },
        update = {},
        modifier = modifier,
    )
}
