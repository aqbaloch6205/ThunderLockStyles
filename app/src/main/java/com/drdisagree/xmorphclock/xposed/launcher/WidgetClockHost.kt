package com.drdisagree.xmorphclock.xposed.launcher

import android.animation.ValueAnimator
import android.appwidget.AppWidgetHostView
import android.content.Intent
import android.graphics.Matrix
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Display
import android.view.SurfaceControlViewHost
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import com.drdisagree.xmorphclock.xposed.home.HomeClockContract
import com.drdisagree.xmorphclock.xposed.home.HomeClockLink

internal class WidgetClockHost(private val widget: AppWidgetHostView, private val onChanged: () -> Unit) {

    private val anchor: View = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HomeClockAnchor(widget.context, ::onWindowVisible, ::request)
    } else {
        HomeClockSurface(widget.context, ::onWindowVisible)
    }
    private val layer = WindowClockLayer(anchor)
    private val callback = HomeClockCallback(::onSurface, ::onDeclined)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val releaseLater = Runnable { release() }
    private var delivered = false
    private var control: IBinder? = null
    private var shown = false
    private var windowVisible = false
    private var covered = false
    private var reveal = 1f
    private var revealAnimator: ValueAnimator? = null
    private var alpha = 1f
    private var observed: ViewTreeObserver? = null
    private val visibleRect = Rect()
    private val location = IntArray(2)
    private var sentX = Int.MIN_VALUE
    private var sentY = Int.MIN_VALUE
    private var sentScale = Float.NaN
    private var sentZoom = Float.NaN
    private var sentOffsetX = Float.NaN
    private var sentOffsetY = Float.NaN
    private val matrix = Matrix()
    private val values = FloatArray(9)
    private var current: SurfaceControlViewHost.SurfacePackage? = null

    val isShowing: Boolean
        get() = delivered

    val isPlaced: Boolean
        get() = widget.isAttachedToWindow

    private val preDraw = ViewTreeObserver.OnPreDrawListener {
        syncAlpha()
        syncPosition()
        true
    }

    private val holderCallback = object : SurfaceHolder.Callback {
        override fun surfaceCreated(holder: SurfaceHolder) = Unit

        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            request()
        }

        override fun surfaceDestroyed(holder: SurfaceHolder) = Unit
    }

    private val attachListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(view: View) {
            mainHandler.removeCallbacks(releaseLater)
            windowVisible = view.windowVisibility == View.VISIBLE
            observe()
            request()
            onChanged()
        }

        override fun onViewDetachedFromWindow(view: View) {
            unobserve()
            mainHandler.removeCallbacks(releaseLater)
            mainHandler.postDelayed(releaseLater, DETACH_GRACE_MS)
        }
    }

    init {
        (anchor as? SurfaceView)?.let { surface ->
            surface.setZOrderOnTop(false)
            surface.holder.setFormat(PixelFormat.TRANSLUCENT)
            surface.holder.addCallback(holderCallback)
        }
        anchor.isFocusable = false
        anchor.setOnClickListener { content()?.performClick() }
        anchor.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        anchor.addOnAttachStateChangeListener(attachListener)
        widget.addView(anchor, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    fun restack() {
        if (anchor.parent !== widget) {
            (anchor.parent as? ViewGroup)?.removeView(anchor)
            widget.addView(anchor, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        } else if (widget.indexOfChild(anchor) != widget.childCount - 1) {
            anchor.bringToFront()
        }
        syncContent()
    }

    fun request() {
        if (!anchor.isAttachedToWindow || anchor.width <= 0 || anchor.height <= 0) return
        val surface = anchor as? SurfaceView
        val token = surface?.hostToken
        if (surface != null && token == null) return
        anchor.getLocationOnScreen(location)
        val args = Bundle().apply {
            putInt(HomeClockContract.KEY_X, location[0])
            putInt(HomeClockContract.KEY_Y, location[1])
            putBinder(HomeClockContract.KEY_CALLBACK, callback)
            token?.let { putBinder(HomeClockContract.KEY_HOST_TOKEN, it) }
            putInt(HomeClockContract.KEY_DISPLAY, anchor.display?.displayId ?: Display.DEFAULT_DISPLAY)
            putInt(HomeClockContract.KEY_WIDTH, anchor.width)
            putInt(HomeClockContract.KEY_HEIGHT, anchor.height)
        }
        send(HomeClockContract.ACTION_REQUEST, args)
    }

    fun destroy() {
        revealAnimator?.cancel()
        revealAnimator = null
        mainHandler.removeCallbacks(releaseLater)
        unobserve()
        release()
        anchor.removeOnAttachStateChangeListener(attachListener)
        widget.removeView(anchor)
    }

    private fun release() {
        send(HomeClockContract.ACTION_RELEASE, Bundle().apply { putBinder(HomeClockContract.KEY_CALLBACK, callback) })
        onSurface(null, null)
    }

    private fun send(action: String, args: Bundle) {
        runCatching {
            widget.context.sendBroadcast(Intent(action).setPackage(HomeClockContract.SYSTEMUI).putExtra(HomeClockContract.EXTRA_ARGS, args))
        }
    }

    private fun onSurface(surfacePackage: SurfaceControlViewHost.SurfacePackage?, next: IBinder?) {
        layer.attach(surfacePackage)
        current?.takeIf { it !== surfacePackage }?.release()
        current = surfacePackage
        if (surfacePackage != null) {
            (anchor as? SurfaceView)?.setChildSurfacePackage(surfacePackage)
        }
        delivered = surfacePackage != null
        layer.sync(alpha, immediate = false)
        control = next
        shown = false
        sentX = Int.MIN_VALUE
        sentY = Int.MIN_VALUE
        sentScale = Float.NaN
        sentZoom = Float.NaN
        sentOffsetX = Float.NaN
        sentOffsetY = Float.NaN
        syncContent()
        report()
        onChanged()
    }

    private fun onWindowVisible(visible: Boolean) {
        windowVisible = visible
        if (visible) {
            layer.reattach()
            anchor.invalidate()
        }
        report()
    }

    private fun report() {
        val target = control ?: return
        val visible = windowVisible && alpha > 0f && widget.getGlobalVisibleRect(visibleRect)
        if (visible == shown) return
        shown = visible
        HomeClockLink.send(target, if (visible) HomeClockContract.CODE_VISIBLE else HomeClockContract.CODE_HIDDEN)
    }

    private fun onDeclined() {
        onSurface(null, null)
    }

    private fun content(): View? = (0 until widget.childCount).map(widget::getChildAt).firstOrNull { it !== anchor }

    private fun syncContent() {
        for (index in 0 until widget.childCount) {
            val child = widget.getChildAt(index)
            if (child !== anchor && child.visibility != View.INVISIBLE) child.visibility = View.INVISIBLE
        }
    }

    fun syncWallpaper() {
        syncPosition()
    }

    private fun syncPosition() {
        val target = control ?: return
        if (!shown) return
        anchor.getLocationOnScreen(location)
        matrix.reset()
        anchor.transformMatrixToGlobal(matrix)
        matrix.getValues(values)
        val scale = values[Matrix.MSCALE_X]
        val zoom = LauncherModule.wallpaperZoom
        val offsetX = LauncherModule.wallpaperX
        val offsetY = LauncherModule.wallpaperY
        if (location[0] == sentX && location[1] == sentY && scale == sentScale && zoom == sentZoom && offsetX == sentOffsetX && offsetY == sentOffsetY) return
        sentX = location[0]
        sentY = location[1]
        sentScale = scale
        sentZoom = zoom
        sentOffsetX = offsetX
        sentOffsetY = offsetY
        HomeClockLink.sendPosition(target, sentX, sentY, scale, zoom, offsetX, offsetY)
    }

    fun syncEffects() {
        syncAlpha()
    }

    private fun syncAlpha() {
        syncCover()
        var alpha = reveal
        var node: View? = widget
        while (node != null) {
            if (node.visibility != View.VISIBLE) {
                alpha = 0f
                break
            }
            alpha *= node.alpha
            node = node.parent as? View
        }
        val hiding = alpha == 0f && this.alpha != 0f
        this.alpha = alpha
        layer.sync(alpha, immediate = hiding)
        report()
    }

    private fun syncCover() {
        val now = anchor is SurfaceView && LauncherEffects.covers(widget)
        if (now == covered) return
        covered = now
        revealAnimator?.cancel()
        revealAnimator = null
        if (now) {
            reveal = 0f
            return
        }
        revealAnimator = ValueAnimator.ofFloat(reveal, 1f).apply {
            duration = REVEAL_MS
            addUpdateListener {
                reveal = it.animatedValue as Float
                syncAlpha()
            }
            start()
        }
    }

    private fun observe() {
        val tree = anchor.viewTreeObserver
        if (observed === tree) return
        unobserve()
        tree.addOnPreDrawListener(preDraw)
        observed = tree
    }

    private fun unobserve() {
        observed?.takeIf { it.isAlive }?.removeOnPreDrawListener(preDraw)
        observed = null
    }
}

private const val DETACH_GRACE_MS = 1500L
private const val REVEAL_MS = 220L
