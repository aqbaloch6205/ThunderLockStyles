package com.drdisagree.xmorphclock.xposed.home

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.AttachedSurfaceControl
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import androidx.core.view.isVisible
import com.drdisagree.xmorphclock.domain.model.ClockFace
import com.drdisagree.xmorphclock.domain.model.FaceData
import com.drdisagree.xmorphclock.engine.ClockFaceView
import com.drdisagree.xmorphclock.xposed.clock.BackdropNeeds
import com.drdisagree.xmorphclock.xposed.data.LiveFaceData
import com.drdisagree.xmorphclock.xposed.hook.HookEnv

internal class HomeClockFlight(private val context: Context, private val fontContext: Context) {

    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var root: FrameLayout? = null
    private var flyer: ClockFaceView? = null
    private var animator: ValueAnimator? = null
    private var drawn = false
    private var listening = false
    private val dataListener: (FaceData) -> Unit = { flyer?.data = it }
    private val backdropFrame = RectF()
    private var backdrop: Bitmap? = null
    private var fromX = 0f
    private var fromY = 0f
    private var fromLarge = 1f
    private var toLarge = 0f
    private var toX = 0f
    private var toY = 0f
    private var toScale = 1f
    private val wallpaper = RectF()
    private var progress = 0f
    private val remove = Runnable { release() }
    private val drawListener = ViewTreeObserver.OnDrawListener { drawn = true }

    val surfaceControl: AttachedSurfaceControl?
        get() = root?.rootSurfaceControl

    fun prepare(face: ClockFace, width: Int) {
        mainHandler.removeCallbacks(remove)
        val current = flyer
        if (current != null && current.face == face && root?.isAttachedToWindow == true) {
            resize(current, width)
            return
        }
        current?.let { stale -> (stale.parent as? ViewGroup)?.removeView(stale) }
        val view = ClockFaceView(context, face, fontContext).also {
            it.pivotX = 0f
            it.pivotY = 0f
            it.visibility = View.INVISIBLE
            flyer = it
        }
        attach(view, width)
        if (!listening) {
            listening = true
            LiveFaceData.addListener(dataListener)
        }
    }

    fun begin(from: IntArray, large: Float, targetLarge: Float, to: FloatArray, wallpaper: RectF, backdrop: Bitmap?, onShown: () -> Unit): Boolean {
        val view = flyer ?: return false
        val container = root?.takeIf { it.isAttachedToWindow && drawn } ?: return false
        mainHandler.removeCallbacks(remove)
        animator?.cancel()
        animator = null
        fromX = from[0].toFloat()
        fromY = from[1].toFloat()
        fromLarge = large
        toLarge = targetLarge
        toX = to[0]
        toY = to[1]
        toScale = to[2]
        this.wallpaper.set(wallpaper)
        this.backdrop = backdrop?.takeIf { BackdropNeeds.of(view.face) }
        view.setBackdrop(this.backdrop)
        apply(view, 0f)
        view.visibility = View.VISIBLE
        container.viewTreeObserver.addOnDrawListener(object : ViewTreeObserver.OnDrawListener {
            override fun onDraw() {
                mainHandler.post {
                    if (container.viewTreeObserver.isAlive) container.viewTreeObserver.removeOnDrawListener(this)
                    onShown()
                }
            }
        })
        return true
    }

    fun scrub(t: Float, from: IntArray?) {
        if (animator != null) return
        if (from != null) {
            fromX = from[0].toFloat()
            fromY = from[1].toFloat()
        }
        flyer?.let { apply(it, t.coerceIn(0f, 1f)) }
    }

    fun retarget(to: FloatArray, wallpaper: RectF) {
        toX = to[0]
        toY = to[1]
        toScale = to[2]
        this.wallpaper.set(wallpaper)
        flyer?.takeIf { it.isVisible }?.let { apply(it, progress) }
    }

    fun finish(onArrived: () -> Unit) {
        if (animator != null) return
        val view = flyer ?: return onArrived()
        val from = progress
        animator = ValueAnimator.ofFloat(from, 1f).apply {
            duration = (FLIGHT_MS * (1f - from)).toLong().coerceAtLeast(MIN_FINISH_MS)
            interpolator = EMPHASIZED
            addUpdateListener { apply(view, it.animatedValue as Float) }
            addListener(object : AnimatorListenerAdapter() {
                private var canceled = false

                override fun onAnimationCancel(animation: Animator) {
                    canceled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!canceled) onArrived()
                }
            })
            start()
        }
    }

    fun hide() {
        animator?.cancel()
        animator = null
        flyer?.visibility = View.INVISIBLE
        mainHandler.removeCallbacks(remove)
        mainHandler.postDelayed(remove, RELEASE_MS)
    }

    fun land() {
        animator?.cancel()
        animator = null
        mainHandler.removeCallbacks(remove)
        mainHandler.postDelayed(remove, HANDOFF_MS)
    }

    fun cancel() {
        animator?.cancel()
        animator = null
        flyer?.let {
            apply(it, 0f)
            mainHandler.post { it.visibility = View.INVISIBLE }
        }
    }

    fun release() {
        mainHandler.removeCallbacks(remove)
        animator?.cancel()
        animator = null
        if (listening) {
            listening = false
            LiveFaceData.removeListener(dataListener)
        }
        flyer?.visibility = View.INVISIBLE
        val container = root ?: return
        container.viewTreeObserver.takeIf { it.isAlive }?.removeOnDrawListener(drawListener)
        drawn = false
        if (container.parent != null || container.isAttachedToWindow) runCatching { windowManager.removeViewImmediate(container) }
    }

    private fun apply(view: ClockFaceView, t: Float) {
        progress = t
        val scale = 1f + (toScale - 1f) * t
        val x = fromX + (toX - fromX) * t
        val y = fromY + (toY - fromY) * t
        view.setLargeProgress(fromLarge + (toLarge - fromLarge) * t)
        view.scaleX = scale
        view.scaleY = scale
        view.translationX = x
        view.translationY = y
        if (backdrop == null || wallpaper.isEmpty) return
        val left = (wallpaper.left - x) / scale
        val top = (wallpaper.top - y) / scale
        backdropFrame.set(left, top, left + wallpaper.width() / scale, top + wallpaper.height() / scale)
        view.setBackdropFrame(backdropFrame)
    }

    private fun resize(view: ClockFaceView, width: Int) {
        val params = view.layoutParams ?: return
        if (width <= 0 || params.width == width) return
        params.width = width
        view.layoutParams = params
    }

    private fun attach(view: ClockFaceView, width: Int) {
        val container = root ?: FrameLayout(context).also { root = it }
        container.addView(view, FrameLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT))
        if (container.parent != null || container.isAttachedToWindow) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            TYPE_NAVIGATION_BAR_PANEL,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            title = WINDOW_TITLE
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
        }
        drawn = false
        container.viewTreeObserver.addOnDrawListener(drawListener)
        runCatching { windowManager.addView(container, params) }.onFailure { HookEnv.log("Home clock flight unavailable", it) }
    }
}

private const val FLIGHT_MS = 520L
private const val HANDOFF_MS = 48L
private const val MIN_FINISH_MS = 180L
private const val RELEASE_MS = 300L
private const val WINDOW_TITLE = "XMorphHomeClockFlight"
private const val TYPE_NAVIGATION_BAR_PANEL = WindowManager.LayoutParams.FIRST_SYSTEM_WINDOW + 24
private val EMPHASIZED = PathInterpolator(0.2f, 0f, 0f, 1f)
