package com.drdisagree.xmorphclock.xposed.home

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import com.drdisagree.xmorphclock.xposed.clock.StaticWallpaperFrames
import com.drdisagree.xmorphclock.xposed.clock.WallpaperCapture
import com.drdisagree.xmorphclock.xposed.hook.findMethod
import com.drdisagree.xmorphclock.xposed.hook.hookAfter
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.max

internal object HomeBackdrop {

    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private val scaleListeners = CopyOnWriteArrayList<() -> Unit>()
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var rest = 1f

    @Volatile
    private var systemZoom = 0f

    @Volatile
    var frame: Bitmap? = null
        private set

    @Volatile
    private var screenWidth = 0

    @Volatile
    private var screenHeight = 0

    @Volatile
    private var crop: Rect? = null

    @Volatile
    private var stamp: String? = null

    @Volatile
    private var loading = false

    fun addListener(listener: () -> Unit) {
        listeners += listener
    }

    fun addScaleListener(listener: () -> Unit) {
        scaleListeners += listener
    }

    fun install() {
        WallpaperManager::class.java.findMethod(SET_ZOOM_OUT) { it.parameterCount == 2 }?.hookAfter { chain, _ ->
            val zoom = chain.args.getOrNull(1) as? Float ?: return@hookAfter
            if (zoom == systemZoom) return@hookAfter
            systemZoom = zoom
            mainHandler.post { scaleListeners.forEach { it() } }
        }
    }

    fun onRest(scale: Float) {
        if (scale == rest) return
        rest = scale
        mainHandler.post { scaleListeners.forEach { it() } }
    }

    fun place(out: RectF, launcherZoom: Float, xOffset: Float, yOffset: Float): Boolean {
        val bitmap = frame ?: return false
        val width = screenWidth.takeIf { it > 0 } ?: return false
        val height = screenHeight.takeIf { it > 0 } ?: return false
        val zoom = max(launcherZoom, systemZoom).coerceIn(0f, 1f)
        val scale = 1f + (rest - 1f) * (1f - zoom)
        val area = crop ?: Rect(0, 0, bitmap.width, bitmap.height)
        val x = offsetOf(area.left, area.width(), width, xOffset)
        val y = offsetOf(area.top, area.height(), height, yOffset)
        val centerX = width / 2f
        val centerY = height / 2f
        val left = centerX + (x - centerX) * scale
        val top = centerY + (y - centerY) * scale
        out.set(left, top, left + bitmap.width * scale, top + bitmap.height * scale)
        return true
    }

    fun capture(engine: Any, source: Bitmap) {
        val next = runCatching { WallpaperCapture.stampOf(engine) }.getOrNull()
        if (next != null && next == stamp && frame != null) return
        val copy = runCatching { source.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return
        stamp = next
        WallpaperCapture.execute {
            val display = WallpaperCapture.displayOf(engine)
            val surface = display?.let { WallpaperCapture.surfaceFor(engine, copy, it) }
            if (surface !== copy) copy.recycle()
            if (display == null || surface == null) return@execute
            val raw = if (surface === copy) WallpaperCapture.cropFor(engine, display) else null
            val area = raw?.takeIf { it.right <= surface.width && it.bottom <= surface.height }
            publish(surface, display, area)
        }
    }

    fun ensure(context: Context) {
        if (frame != null || loading) return
        loading = true
        WallpaperCapture.execute {
            try {
                val display = context.getSystemService(WindowManager::class.java)?.maximumWindowMetrics?.bounds ?: return@execute
                val bitmap = StaticWallpaperFrames.decodeSystem(context) ?: return@execute
                try {
                    if (frame == null) WallpaperCapture.renderStatic(context, bitmap)?.let { publish(it, display, null) }
                } finally {
                    bitmap.recycle()
                }
            } finally {
                loading = false
            }
        }
    }

    private fun publish(surface: Bitmap, display: Rect, area: Rect?) {
        screenWidth = display.width()
        screenHeight = display.height()
        crop = area
        frame = surface
        mainHandler.post { listeners.forEach { it() } }
    }

    private fun offsetOf(start: Int, size: Int, screen: Int, offset: Float): Float {
        val spare = size - screen
        if (spare <= 0) return -start - spare / 2f
        return -(start + spare * offset.coerceIn(0f, 1f) + ROUND).toInt().toFloat()
    }
}

private const val SET_ZOOM_OUT = "setWallpaperZoomOut"
private const val ROUND = 0.5f
