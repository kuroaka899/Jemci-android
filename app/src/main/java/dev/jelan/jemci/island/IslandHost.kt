package dev.jelan.jemci.island

import android.app.Activity
import android.app.Application
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import dev.jelan.jemci.playback.ACTION_OPEN_PLAYER
import dev.jelan.jemci.playback.EXTRA_OPEN_PLAYER
import dev.jelan.jemci.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Menaruh Dynamic Island di atas aplikasi lain.
 *
 * Hidup dari awal proses, tapi tidak melakukan apa-apa sampai tiga hal benar
 * bersamaan: fiturnya dinyalakan, izin "Tampilkan di atas aplikasi lain" diberikan,
 * dan ada lagu yang diputar sementara Jemci sendiri tidak sedang di layar. Mode
 * "Atur di layar" menampilkannya dengan lagu contoh walau tidak ada yang main.
 */
object IslandHost {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val resumed = MutableStateFlow(0)
    private var overlay: Overlay? = null
    private var started = false

    /** Dipanggil sekali dari Application.onCreate. */
    fun start(app: Application) {
        if (started) return
        started = true
        IslandStore.init(app)

        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                resumed.value = resumed.value + 1
            }

            override fun onActivityPaused(activity: Activity) {
                resumed.value = (resumed.value - 1).coerceAtLeast(0)
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })

        app.registerComponentCallbacks(object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) {
                overlay?.applyPosition(IslandStore.config.value)
            }

            @Deprecated("Tidak dipakai")
            override fun onLowMemory() = Unit
        })

        scope.launch {
            combine(
                IslandStore.config.map { it.enabled }.distinctUntilChanged(),
                IslandBridge.now.map { it.hasItem }.distinctUntilChanged(),
                IslandBridge.placement,
                resumed.map { it > 0 }.distinctUntilChanged(),
            ) { enabled, hasItem, placing, foreground ->
                val allowed = enabled && canDraw(app)
                Visibility(
                    show = allowed && (placing || (hasItem && !foreground)),
                    settle = !placing,
                )
            }.distinctUntilChanged().collectLatest { visibility ->
                if (!visibility.show) {
                    overlay?.dispose()
                    overlay = null
                    return@collectLatest
                }
                // Berpindah antar layar Jemci sendiri sempat membuat aplikasi
                // "tidak di layar" sekejap; ditunggu sebentar supaya tidak berkedip.
                if (visibility.settle) delay(SETTLE_MS)
                if (overlay == null) {
                    overlay = Overlay(app).also { it.show() }
                }
            }
        }

        scope.launch {
            IslandStore.config.collect { overlay?.applyPosition(it) }
        }
    }

    fun canDraw(context: Context): Boolean = Settings.canDrawOverlays(context)

    private data class Visibility(val show: Boolean, val settle: Boolean)

    private const val SETTLE_MS = 300L

    // -----------------------------------------------------------------------

    /** Satu jendela overlay; dibuat tiap kali muncul dan dibuang saat hilang. */
    private class Overlay(private val app: Application) {

        private val wm = app.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        private val owner = OverlayOwner()
        val frame = OverlayFrame(app, this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            title = "JemciIsland"
            // Sistem tidak ikut menganimasikan jendela saat ukurannya berubah.
            windowAnimations = 0
            if (Build.VERSION.SDK_INT >= 34) setCanPlayMoveAnimation(false)
            if (Build.VERSION.SDK_INT >= 30) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        var expanded by mutableStateOf(false)
        var touchTick by mutableIntStateOf(0)
        private var attached = false
        private val vibrator: Vibrator? = app.getSystemService(Vibrator::class.java)

        // Getar lewat binder bisa menahan thread utama puluhan milidetik di sebagian ponsel,
        // tepat di frame pertama animasi. Dikerjakan di thread sendiri.
        private val buzzThread = HandlerThread("JemciIslandBuzz").apply { start() }
        private val buzzHandler = Handler(buzzThread.looper)

        init {
            owner.install(frame)
            val compose = ComposeView(app).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setContent { IslandRoot(this@Overlay) }
            }
            frame.addView(compose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        }

        fun show() {
            if (attached) return
            applyPosition(IslandStore.config.value)
            runCatching {
                wm.addView(frame, params)
                attached = true
            }.onFailure { android.util.Log.w(TAG, "overlay not added: $it") }
            // Lubang kamera baru bisa dibaca setelah jendela terpasang.
            frame.post { applyPosition(IslandStore.config.value) }
        }

        fun dispose() {
            if (attached) {
                runCatching { wm.removeViewImmediate(frame) }
                attached = false
            }
            buzzThread.quitSafely()
            owner.destroy()
        }

        // ---- posisi ----

        private fun screenWidthPx(): Int =
            if (Build.VERSION.SDK_INT >= 30) wm.currentWindowMetrics.bounds.width()
            else app.resources.displayMetrics.widthPixels

        private fun statusBarPx(): Int {
            val id = app.resources.getIdentifier("status_bar_height", "dimen", "android")
            return if (id > 0) app.resources.getDimensionPixelSize(id) else (24 * app.resources.displayMetrics.density).roundToInt()
        }

        /** Lubang kamera di tepi atas, bila ponsel melaporkannya. */
        private fun cameraCutout(): Rect? {
            if (Build.VERSION.SDK_INT < 28) return null
            val cutout = (
                if (Build.VERSION.SDK_INT >= 30) {
                    wm.currentWindowMetrics.windowInsets.displayCutout
                } else {
                    frame.rootWindowInsets?.displayCutout
                }
                ) ?: return null
            val mid = screenWidthPx() / 2f
            return cutout.boundingRects
                .filter { it.top <= 4 }
                .minByOrNull { abs(it.exactCenterX() - mid) }
        }

        fun applyPosition(c: IslandConfig) {
            val density = app.resources.displayMetrics.density
            val scale = c.sizePct / 100f
            val padPx = islandGlowPadDp(c) * density * scale
            val screenW = screenWidthPx()
            val capsuleHPx = c.capsuleHeightDp * density * scale

            var x: Float
            var y: Float
            val camera = if (c.positionMode == IslandPosition.CAMERA) cameraCutout() else null
            if (camera != null) {
                x = camera.exactCenterX() - screenW / 2f
                y = camera.exactCenterY() - capsuleHPx / 2f - padPx
            } else {
                x = (c.horizontal - 0.5f) * screenW + c.nudgeDp * density
                y = statusBarPx() + c.topGapDp * density - padPx
            }
            params.x = x.roundToInt()
            params.y = y.roundToInt()
            if (attached) runCatching { wm.updateViewLayout(frame, params) }
        }

        // ---- seret ----

        fun dragTo(x: Int, y: Int) {
            val half = screenWidthPx() / 2
            params.x = x.coerceIn(-half, half)
            params.y = y.coerceAtLeast(-(80 * app.resources.displayMetrics.density).roundToInt())
            if (attached) runCatching { wm.updateViewLayout(frame, params) }
        }

        /** Simpan tempat kapsul dilepas sebagai posisi baru. */
        fun dragEnded() {
            val density = app.resources.displayMetrics.density
            val c = IslandStore.config.value
            val padPx = islandGlowPadDp(c) * density * (c.sizePct / 100f)
            val screenW = screenWidthPx()
            val horizontal = ((screenW / 2f + params.x) / screenW).coerceIn(0f, 1f)
            val topGap = ((params.y + padPx - statusBarPx()) / density).roundToInt()
            IslandStore.update(app) {
                it.copy(
                    horizontal = horizontal,
                    nudgeDp = 0,
                    topGapDp = topGap,
                    positionMode = IslandPosition.FLOATING,
                )
            }
        }

        // ---- aksi ----

        fun buzz(strong: Boolean = false) {
            if (!IslandStore.config.value.haptics) return
            val effect = VibrationEffect.createOneShot(if (strong) 20L else 9L, VibrationEffect.DEFAULT_AMPLITUDE)
            buzzHandler.post { runCatching { vibrator?.vibrate(effect) } }
        }

        fun touch() {
            touchTick++
        }

        fun onTap() {
            touch()
            if (expanded) {
                expanded = false
                buzz()
                return
            }
            when (IslandStore.config.value.tapAction) {
                TapAction.EXPAND -> {
                    expanded = true
                    buzz()
                }
                TapAction.OPEN_APP -> {
                    buzz()
                    openApp()
                }
                TapAction.PLAY_PAUSE -> {
                    buzz()
                    IslandBridge.commands?.toggle()
                }
                TapAction.NONE -> Unit
            }
        }

        fun onLongPress() {
            when (IslandStore.config.value.longPressAction) {
                LongPressAction.DRAG -> {
                    buzz(strong = true)
                    frame.beginDrag()
                }
                LongPressAction.OPEN_APP -> {
                    buzz(strong = true)
                    openApp()
                }
                LongPressAction.NEXT -> {
                    buzz(strong = true)
                    IslandBridge.commands?.next()
                }
                LongPressAction.NONE -> Unit
            }
        }

        fun collapse() {
            if (expanded) expanded = false
        }

        private fun openApp() {
            runCatching {
                app.startActivity(
                    Intent(app, MainActivity::class.java)
                        .setAction(ACTION_OPEN_PLAYER)
                        .putExtra(EXTRA_OPEN_PLAYER, true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                )
            }
            expanded = false
        }
    }

    /**
     * Pembungkus jendela: menangani seretan dengan koordinat layar.
     *
     * Di dalam Compose, posisi sentuh dihitung terhadap jendela yang sedang
     * digeser, jadi menyeret dari sana membuat kapsul bergetar. Koordinat mentah
     * MotionEvent tidak ikut bergeser.
     */
    private class OverlayFrame(context: Context, private val overlay: Overlay) : FrameLayout(context) {

        var placement = false
        private var dragging = false
        private var downRawX = 0f
        private var downRawY = 0f
        private var lastRawX = 0f
        private var lastRawY = 0f
        private var startRawX = 0f
        private var startRawY = 0f
        private var startX = 0
        private var startY = 0
        private val slop = ViewConfiguration.get(context).scaledTouchSlop

        fun beginDrag() {
            if (dragging) return
            dragging = true
            startRawX = lastRawX
            startRawY = lastRawY
            startX = overlay.params.x
            startY = overlay.params.y
            // Compose masih mengira jarinya sedang menekan; hentikan gestur itu.
            val now = SystemClock.uptimeMillis()
            val cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0f, 0f, 0)
            super.dispatchTouchEvent(cancel)
            cancel.recycle()
        }

        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                overlay.collapse()
                return false
            }
            lastRawX = ev.rawX
            lastRawY = ev.rawY
            if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
                downRawX = ev.rawX
                downRawY = ev.rawY
                dragging = false
            }
            if (dragging) {
                when (ev.actionMasked) {
                    MotionEvent.ACTION_MOVE ->
                        overlay.dragTo(
                            startX + (ev.rawX - startRawX).roundToInt(),
                            startY + (ev.rawY - startRawY).roundToInt(),
                        )
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        dragging = false
                        overlay.dragEnded()
                    }
                }
                return true
            }
            return super.dispatchTouchEvent(ev)
        }

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
            // "Atur di layar": seret langsung, tanpa menekan lama.
            if (placement && ev.actionMasked == MotionEvent.ACTION_MOVE &&
                hypot(ev.rawX - downRawX, ev.rawY - downRawY) > slop
            ) {
                dragging = true
                startRawX = downRawX
                startRawY = downRawY
                startX = overlay.params.x
                startY = overlay.params.y
                return true
            }
            return false
        }

        override fun onTouchEvent(event: MotionEvent): Boolean = true
    }

    /** Pemilik lifecycle yang dibutuhkan Compose di luar Activity. */
    private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()

        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
        override val viewModelStore: ViewModelStore get() = store

        init {
            saved.performAttach()
            saved.performRestore(null)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun install(view: android.view.View) {
            view.setViewTreeLifecycleOwner(this)
            view.setViewTreeSavedStateRegistryOwner(this)
            view.setViewTreeViewModelStoreOwner(this)
        }

        fun destroy() {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            store.clear()
        }
    }

    // -----------------------------------------------------------------------

    @Composable
    private fun IslandRoot(overlay: Overlay) {
        val config by IslandStore.config.collectAsState()
        val live by IslandBridge.now.collectAsState()
        val placing by IslandBridge.placement.collectAsState()
        val now = if (placing && !live.hasItem) IslandNow.Sample else live

        // Lirik disiapkan sebelum kartu dibuka.
        val lyricsNeeded = config.showLyrics ||
            config.content == CapsuleContent.ARTWORK_LYRICS
        SideEffect {
            IslandBridge.wantsLyrics = lyricsNeeded
            IslandBridge.fastTick = overlay.expanded || config.content == CapsuleContent.ARTWORK_LYRICS
            overlay.frame.placement = placing
        }

        // Ciut sendiri; tiap sentuhan di kartu mengulang hitungannya.
        LaunchedEffect(overlay.expanded, overlay.touchTick, config.autoCollapseSec, placing) {
            if (overlay.expanded && config.autoCollapseSec > 0 && !placing) {
                delay(config.autoCollapseSec * 1000L)
                overlay.expanded = false
            }
        }

        val actions = remember(overlay) {
            IslandActions(
                onPrevious = {
                    overlay.touch()
                    IslandBridge.commands?.previous()
                },
                onToggle = {
                    overlay.touch()
                    IslandBridge.commands?.toggle()
                },
                onNext = {
                    overlay.touch()
                    IslandBridge.commands?.next()
                },
                onSeek = {
                    overlay.touch()
                    IslandBridge.commands?.seekFraction(it)
                },
            )
        }
        val gestures = Modifier.islandGestures(
            key = overlay,
            onTap = overlay::onTap,
            onLongPress = overlay::onLongPress,
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IslandSurface(
                config = config,
                now = now,
                expanded = overlay.expanded,
                actions = actions,
                gestures = gestures,
            )
            if (placing) PlacementBar()
        }
    }

    @Composable
    private fun PlacementBar() {
        Row(
            Modifier
                .padding(top = 6.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xE6101218))
                .padding(start = 14.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Seret kapsul ke posisi yang kamu mau", color = Color.White, fontSize = 12.sp)
            Spacer(Modifier.width(10.dp))
            Text(
                "Selesai",
                color = Color.Black,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
                    .clickable { IslandBridge.placement.value = false }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }

    private const val TAG = "JemciIsland"
}
