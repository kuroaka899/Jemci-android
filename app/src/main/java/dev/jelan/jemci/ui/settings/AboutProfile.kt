package dev.jelan.jemci.ui.settings

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.view.LayoutInflater
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Info
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import dev.jelan.jemci.ui.theme.InstrumentSerif
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest

// ---------------------------------------------------------------------------
// Ubah di sini saja.
// ---------------------------------------------------------------------------

/** Nama yang tampil di kartu pengembang. */
private const val DEV_NAME = "Jelan"

/** Teks tentang pengembang (bagian "About"). */
private const val DEV_ABOUT =
    "Jelan membuat Jemci: pemutar musik dengan lirik yang bergerak, efek karaoke, dan tampilan kaca cair. " +
        "Semua dikerjakan sendiri, dari ide, desain, sampai kode. Kalau Jemci menemani harimu, " +
        "dukunganmu membuat aplikasi ini terus diperbarui."

/** Teks di bawah nama. */
private const val DEV_ROLE = "Pengembang"

/** Link dan nama akun sosial media. Ganti dengan punyamu. */
private const val INSTAGRAM_URL = "https://www.instagram.com/jzxn6__"
private const val INSTAGRAM_HANDLE = "@jzxn6__"
private const val TIKTOK_URL = "https://www.tiktok.com/@username"
private const val TIKTOK_HANDLE = "@username"

/** Link tombol \"Dukung\". */
private const val SUPPORT_URL = "https://bagibagi.co/jelan"

/**
 * Banner dan foto profil diambil dari folder `app/src/main/assets/about/`:
 *
 *  - banner.mp4 / banner.gif / banner.jpg / banner.png / banner.webp  (pakai salah satu)
 *  - avatar.jpg / avatar.png / avatar.webp  (opsional; kosong = huruf pertama nama)
 *
 * MP4 diputar berulang tanpa suara. Bila tidak ada file banner sama sekali, yang
 * tampil adalah gradasi gelap.
 */
private const val ASSET_DIR = "about"

private val BANNER_NAMES = listOf("banner.mp4", "banner.gif", "banner.jpg", "banner.jpeg", "banner.png", "banner.webp")
private val AVATAR_NAMES = listOf("avatar.jpg", "avatar.jpeg", "avatar.png", "avatar.webp")

private fun Context.aboutAsset(candidates: List<String>): String? {
    val present = runCatching { assets.list(ASSET_DIR)?.toSet() }.getOrNull().orEmpty()
    return candidates.firstOrNull { it in present }
}


/** Kartu pengembang, media sosial, dan ajakan mendukung; warna mengikuti tema aplikasi. */
@Composable
internal fun AboutProfile(modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    val ink = MaterialTheme.colorScheme.onSurface
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val card = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        DeveloperCard(card, ink, dim)

        Text("Media sosial", color = dim, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(card),
        ) {
            SocialRow(Icons.Rounded.CameraAlt, "Instagram", INSTAGRAM_HANDLE, ink, dim) { uri.openUri(INSTAGRAM_URL) }
            Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(ink.copy(alpha = 0.08f)))
            SocialRow(Icons.Rounded.MusicNote, "TikTok", TIKTOK_HANDLE, ink, dim) { uri.openUri(TIKTOK_URL) }
        }

        SupportCard { uri.openUri(SUPPORT_URL) }
    }
}

@Composable
private fun DeveloperCard(card: Color, ink: Color, dim: Color) {
    val context = LocalContext.current
    val banner = remember(context) { context.aboutAsset(BANNER_NAMES) }
    val avatar = remember(context) { context.aboutAsset(AVATAR_NAMES) }
    val tint = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(26.dp)
    // Satu kartu tinggi: banner memenuhi seluruh kartu, memudar ke warna kartu di
    // bagian bawah; nama di kiri bawah, foto profil bulat di kanan bawah.
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(0.86f)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.55f), card))),
    ) {
        if (banner != null) AboutBanner(banner)
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.58f)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.5f to card.copy(alpha = 0.72f),
                        0.85f to card.copy(alpha = 0.96f),
                        1f to card,
                    ),
                ),
        )
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 24.dp, end = 22.dp, bottom = 22.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        DEV_NAME,
                        color = ink,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(
                        Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = Color(0xFF2F80ED),
                        modifier = Modifier.padding(start = 8.dp).size(26.dp),
                    )
                }
                Text(DEV_ROLE, color = dim, fontSize = 16.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Box(
                Modifier
                    .size(104.dp)
                    .shadow(10.dp, CircleShape)
                    .clip(CircleShape)
                    .background(card)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                val bitmap = remember(avatar) {
                    avatar?.let { name ->
                        runCatching {
                            context.assets.open("$ASSET_DIR/$name").use { BitmapFactory.decodeStream(it) }
                        }.getOrNull()
                    }
                }
                if (bitmap != null) {
                    Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Text(DEV_NAME.take(1).uppercase(), color = ink, fontSize = 38.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SocialRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    handle: String,
    ink: Color,
    dim: Color,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(26.dp))
        Text(label, color = ink, fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 16.dp).weight(1f))
        Text(handle, color = dim, fontSize = 16.sp)
        Icon(Icons.Rounded.ChevronRight, null, tint = dim, modifier = Modifier.padding(start = 4.dp).size(22.dp))
    }
}

/** Gambar diam (zoom pelan), GIF, atau video MP4 yang berputar tanpa suara. */
@Composable
private fun AboutBanner(name: String) {
    val context = LocalContext.current
    val assetUri = "file:///android_asset/$ASSET_DIR/$name"
    when {
        name.endsWith(".mp4", ignoreCase = true) -> {
            val player = remember(context) {
                ExoPlayer.Builder(context).build().apply {
                    setMediaItem(MediaItem.fromUri(Uri.parse("asset:///$ASSET_DIR/$name")))
                    repeatMode = Player.REPEAT_MODE_ALL
                    volume = 0f
                    playWhenReady = true
                    prepare()
                }
            }
            DisposableEffect(player) { onDispose { runCatching { player.release() } } }
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        this.player = player
                    }
                },
            )
        }
        else -> {
            val loader = remember(context) {
                ImageLoader.Builder(context)
                    .components {
                        if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
                    }
                    .build()
            }
            // Gambar diam bergerak pelan supaya banner terasa hidup; GIF sudah bergerak sendiri.
            val still = !name.endsWith(".gif", ignoreCase = true)
            val zoom by rememberInfiniteTransition(label = "aboutZoom").animateFloat(
                initialValue = 1f,
                targetValue = if (still) 1.08f else 1f,
                animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse),
                label = "aboutZoomValue",
            )
            AsyncImage(
                model = ImageRequest.Builder(context).data(assetUri).crossfade(true).build(),
                imageLoader = loader,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom },
            )
        }
    }
}

@Composable
private fun SupportCard(onSupport: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(MaterialTheme.colorScheme.inverseSurface)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.10f)), RoundedCornerShape(30.dp))
            .clickable(onClick = onSupport)
            .padding(horizontal = 22.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Favorite, null, tint = MaterialTheme.colorScheme.inverseOnSurface, modifier = Modifier.size(30.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text("Traktir kopi", color = MaterialTheme.colorScheme.inverseOnSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Dukung admin dengan nominal berapa pun", color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.7f), fontSize = 13.sp)
        }
        Text(
            "Dukung",
            color = MaterialTheme.colorScheme.inverseOnSurface,
            fontSize = 16.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.12f))
                .padding(horizontal = 18.dp, vertical = 12.dp),
        )
    }
}
