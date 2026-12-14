package com.drdisagree.xmorphclock.xposed.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.IBinder
import android.view.AttachedSurfaceControl
import android.view.Display
import android.view.SurfaceControlViewHost
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.widget.FrameLayout
import com.drdisagree.xmorphclock.domain.model.ClockFace
import com.drdisagree.xmorphclock.domain.model.FaceData
import com.drdisagree.xmorphclock.engine.ClockFaceView
import com.drdisagree.xmorphclock.xposed.clock.BackdropNeeds
import com.drdisagree.xmorphclock.xposed.data.LiveFaceData
import java.lang.reflect.Method
import kotlin.math.min

internal class HomeClockSession(
    context: Context,
    display: Display,
    val hostToken: IBinder?,
    private val callback: IBinder,
    face: ClockFace,
    fontContext: Context,
    width: Int,
    height: Int,
    clockWidth: Int,
    private var originX: Int,
    private var originY: Int
) {

    private val viewHost = SurfaceControlViewHost(context, display, hostToken)
    private val root = FrameLayout(context)
    private val clock = ClockFaceView(context, face, fontContext)
    private val dataListener: (FaceData) -> Unit = { clock.data = it }
    private val content = RectF()
    private val control = HomeClockControl(::setLauncherVisible, ::setPosition)
    private val backdropFrame = RectF()
    private var backdrop: Bitmap? = null
    private var needsBackdrop = BackdropNeeds.of(face)
    private var hostScale = 1f
    private var launcherZoom = 0f
    private var wallpaperX = CENTER
    private var wallpaperY = CENTER
    private val wallpaper = RectF()
    private var launcherVisible = true
    private var keyguardGone = true
    private var flying = false
    private var largeProgress = -1f
    private var onRevealed: (() -> Unit)? = null
    private var onReady: (() -> Unit)? = null

    var onMoved: (() -> Unit)? = null

    fun wallpaperRect(out: RectF): Boolean = HomeBackdrop.place(out, launcherZoom, wallpaperX, wallpaperY)

    val surfaceControl: AttachedSurfaceControl?
        get() = root.rootSurfaceControl
    private val fitter = ViewTreeObserver.OnPreDrawListener {
        fit()
        true
    }

    init {
        clock.setLargeProgress(0f)
        clock.pivotX = 0f
        clock.pivotY = 0f
        root.clipChildren = true
        root.viewTreeObserver.addOnPreDrawListener(fitter)
        root.addView(clock, FrameLayout.LayoutParams(clockWidth, ViewGroup.LayoutParams.WRAP_CONTENT))
        show(width, height)
        LiveFaceData.addListener(dataListener)
        deliver()
    }

    fun setFace(face: ClockFace) {
        if (clock.face == face) return
        clock.face = face
        needsBackdrop = BackdropNeeds.of(face)
        updateBackdrop()
    }

    fun setLarge(progress: Float) {
        if (largeProgress == progress) return
        largeProgress = progress
        clock.setLargeProgress(progress)
    }

    fun setBackdrop(bitmap: Bitmap?) {
        if (backdrop === bitmap) return
        backdrop = bitmap
        clock.setBackdrop(if (needsBackdrop) bitmap else null)
        updateBackdrop()
    }

    fun setClockWidth(width: Int) {
        val params = clock.layoutParams ?: return
        if (width <= 0 || params.width == width) return
        params.width = width
        clock.layoutParams = params
    }

    fun setKeyguardGone(gone: Boolean) {
        if (keyguardGone == gone) return
        keyguardGone = gone
        syncVisibility()
        checkReady()
    }

    fun setFlying(flying: Boolean) {
        if (this.flying == flying) return
        this.flying = flying
        if (flying) {
            onRevealed = null
            onReady = null
        }
        syncVisibility()
    }

    fun whenReady(callback: () -> Unit) {
        onReady = callback
        checkReady()
    }

    private fun checkReady() {
        if (!launcherVisible || !keyguardGone) return
        onReady?.let { callback ->
            onReady = null
            callback()
        }
    }

    fun reveal(onShown: () -> Unit) {
        onRevealed = onShown
        flying = false
        syncVisibility()
    }

    fun landing(screenWidth: Int, screenHeight: Int, out: FloatArray): Boolean {
        fit()
        if (root.width <= 0 || root.height <= 0 || clock.width <= 0) return false
        if (originX + root.width <= 0 || originX >= screenWidth || originY + root.height <= 0 || originY >= screenHeight) return false
        val host = hostScale.takeIf { it > 0f } ?: 1f
        out[0] = originX + clock.translationX * host
        out[1] = originY + clock.translationY * host
        out[2] = clock.scaleX * host
        return true
    }

    fun resize(width: Int, height: Int) {
        viewHost.relayout(width, height)
    }

    fun redeliver() {
        deliver()
    }

    private fun deliver() {
        val surfacePackage = viewHost.surfacePackage
        HomeClockLink.send(callback, HomeClockContract.CODE_SURFACE, surfacePackage, control)
        surfacePackage?.release()
    }

    fun release(notify: Boolean) {
        LiveFaceData.removeListener(dataListener)
        if (notify) HomeClockLink.send(callback, HomeClockContract.CODE_RELEASE)
        viewHost.release()
    }

    private fun setLauncherVisible(visible: Boolean) {
        if (launcherVisible == visible) return
        launcherVisible = visible
        syncVisibility()
        checkReady()
    }

    private fun syncVisibility() {
        val shown = launcherVisible && keyguardGone && !flying
        val visibility = if (shown) View.VISIBLE else View.INVISIBLE
        if (clock.visibility != visibility) clock.visibility = visibility
        if (shown) onRevealed?.let { callback ->
            onRevealed = null
            root.invalidate()
            root.viewTreeObserver.addOnDrawListener(object : ViewTreeObserver.OnDrawListener {
                override fun onDraw() {
                    root.post {
                        if (root.viewTreeObserver.isAlive) root.viewTreeObserver.removeOnDrawListener(this)
                        callback()
                    }
                }
            })
        }
    }

    private fun syncHeight(): Boolean {
        val params = clock.layoutParams ?: return false
        val width = clock.width.takeIf { it > 0 } ?: params.width.takeIf { it > 0 } ?: return false
        clock.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val natural = clock.measuredHeight
        if (natural <= 0 || params.height == natural) return false
        params.height = natural
        clock.layoutParams = params
        return true
    }

    private fun setPosition(x: Int, y: Int, scale: Float, zoom: Float, offsetX: Float, offsetY: Float) {
        if (originX == x && originY == y && hostScale == scale && launcherZoom == zoom && wallpaperX == offsetX && wallpaperY == offsetY) return
        originX = x
        originY = y
        hostScale = scale
        launcherZoom = zoom
        wallpaperX = offsetX
        wallpaperY = offsetY
        updateBackdrop()
        onMoved?.invoke()
    }

    fun updateBackdrop() {
        if (!needsBackdrop || backdrop == null) return
        val scale = clock.scaleX.takeIf { it > 0f } ?: return
        val host = hostScale.takeIf { it > 0f } ?: return
        if (!wallpaperRect(wallpaper)) return
        val left = ((wallpaper.left - originX) / host - clock.translationX) / scale
        val top = ((wallpaper.top - originY) / host - clock.translationY) / scale
        backdropFrame.set(left, top, left + wallpaper.width() / (host * scale), top + wallpaper.height() / (host * scale))
        clock.setBackdropFrame(backdropFrame)
    }

    private fun show(width: Int, height: Int) {
        val params = WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_APPLICATION,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        val untouchable = SET_VIEW?.let { method -> runCatching { method.invoke(viewHost, root, params) }.isSuccess } == true
        if (!untouchable) viewHost.setView(root, width, height)
    }

    private fun fit() {
        if (syncHeight()) return
        val boxWidth = root.width.toFloat()
        val boxHeight = root.height.toFloat()
        if (boxWidth <= 0f || boxHeight <= 0f || !clock.contentBounds(content, tight = true) || content.isEmpty) return
        val scale = min(1f, min(boxWidth / content.width(), boxHeight / content.height()))
        val width = content.width() * scale
        val anchor = content.centerX() / clock.width.coerceAtLeast(1)
        val left = when {
            anchor < START_SIDE -> 0f
            anchor > END_SIDE -> boxWidth - width
            else -> (boxWidth - width) / 2f
        }
        val top = (boxHeight - content.height() * scale) / 2f
        var x = if (scale < 1f) (boxWidth - clock.width * scale) / 2f else left - content.left * scale
        if (scale < 1f) {
            val contentLeft = x + content.left * scale
            val contentRight = x + content.right * scale
            if (contentLeft < 0f) x -= contentLeft else if (contentRight > boxWidth) x -= contentRight - boxWidth
        }
        val y = top - content.top * scale
        if (clock.scaleX != scale) {
            clock.scaleX = scale
            clock.scaleY = scale
        }
        if (clock.translationX != x) clock.translationX = x
        if (clock.translationY != y) clock.translationY = y
        updateBackdrop()
    }
}

private const val START_SIDE = 0.4f
private const val CENTER = 0.5f
private const val END_SIDE = 0.6f

private val SET_VIEW: Method? by lazy {
    runCatching { SurfaceControlViewHost::class.java.getMethod("setView", View::class.java, WindowManager.LayoutParams::class.java) }.getOrNull()
}
