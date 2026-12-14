package com.drdisagree.xmorphclock.xposed.clock

import android.annotation.SuppressLint
import android.appwidget.AppWidgetHostView
import android.content.Context
import android.graphics.RectF
import android.os.Bundle
import android.os.SystemClock
import android.util.Size
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.view.isInvisible
import com.drdisagree.xmorphclock.engine.ClockFaceView
import com.drdisagree.xmorphclock.engine.HostedFrame
import kotlin.math.abs
import kotlin.math.roundToInt

@SuppressLint("ViewConstructor")
internal class HostedViewOverlay(
    context: Context,
    private val clock: ClockFaceView,
    private val module: Context
) : FrameLayout(context) {

    private val views = HashMap<String, View>()
    private val sizes = HashMap<String, Size>()
    private val targets = HashMap<String, RectF>()
    private val misses = HashMap<String, Long>()

    private val settle = Runnable {
        targets.forEach { (key, rect) -> views[key]?.let { applySize(key, it, rect) } }
        clock.invalidate()
    }

    init {
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        clipChildren = false
        clipToPadding = false
        clock.onLayoutRequest = ::forceLayout
    }

    fun update(frames: List<HostedFrame>) {
        mirrorClock()
        val seen = HashSet<String>()
        var resize = false
        frames.forEach { frame ->
            val key = frame.key
            if (!seen.add(key)) return@forEach
            val view = views[key] ?: create(frame) ?: return@forEach
            val rect = frame.rect
            targets[key] = RectF(rect)
            val base = sizes[key] ?: applySize(key, view, rect)
            if (abs(base.width - rect.width()) > SIZE_SLACK || abs(base.height - rect.height()) > SIZE_SLACK) resize = true
            view.pivotX = 0f
            view.pivotY = 0f
            view.translationX = rect.left
            view.translationY = rect.top
            view.scaleX = rect.width() / base.width
            view.scaleY = rect.height() / base.height
            view.alpha = frame.alpha.coerceIn(0f, 1f)
            view.isInvisible = frame.alpha <= MIN_ALPHA
        }
        views.forEach { (key, view) -> if (key !in seen) view.isInvisible = true }
        removeCallbacks(settle)
        if (resize) postDelayed(settle, SETTLE_MS)
    }

    fun retain(keys: Set<String>) {
        views.keys.filter { it !in keys }.forEach { key ->
            views.remove(key)?.let(::removeView)
            sizes.remove(key)
            targets.remove(key)
        }
        misses.keys.retainAll(keys)
        syncListening()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        setMeasuredDimension(clock.measuredWidth, clock.measuredHeight)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncListening()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(settle)
        LockAppWidgets.setListening(false)
        super.onDetachedFromWindow()
    }

    private fun create(frame: HostedFrame): View? {
        val key = frame.key
        val now = SystemClock.uptimeMillis()
        misses[key]?.let { if (now - it < RETRY_MS) return null }
        val view = frame.appWidget?.let { LockAppWidgets.createView(context, it) } ?: if (frame.appWidget == null) LockSmartspace.createView(context, module) else null
        if (view == null) {
            misses[key] = now
            return null
        }
        misses.remove(key)
        views[key] = view
        addView(view, LayoutParams(1, 1))
        syncListening()
        return view
    }

    private fun syncListening() {
        LockAppWidgets.setListening(isAttachedToWindow && views.values.any { it is AppWidgetHostView })
    }

    private fun applySize(key: String, view: View, rect: RectF): Size {
        val size = Size(rect.width().roundToInt().coerceAtLeast(1), rect.height().roundToInt().coerceAtLeast(1))
        if (sizes[key] == size) return size
        sizes[key] = size
        view.layoutParams = LayoutParams(size.width, size.height)
        if (view is AppWidgetHostView) {
            val density = resources.displayMetrics.density
            runCatching { view.updateAppWidgetSize(Bundle(), listOf(SizeF(size.width / density, size.height / density))) }
        }
        return size
    }

    private fun mirrorClock() {
        if (translationX != clock.translationX) translationX = clock.translationX
        if (translationY != clock.translationY) translationY = clock.translationY
        if (alpha != clock.alpha) alpha = clock.alpha
    }

    private companion object {
        const val SIZE_SLACK = 1.5f
        const val MIN_ALPHA = 0.01f
        const val SETTLE_MS = 180L
        const val RETRY_MS = 5_000L
    }
}
