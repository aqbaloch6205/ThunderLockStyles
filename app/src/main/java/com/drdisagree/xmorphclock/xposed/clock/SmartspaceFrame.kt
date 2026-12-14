package com.drdisagree.xmorphclock.xposed.clock

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import kotlin.math.roundToInt

@SuppressLint("ViewConstructor")
internal class SmartspaceFrame(context: Context, private val naturalHeight: Int) : FrameLayout(context) {

    private val content = FrameLayout(context).apply {
        clipChildren = false
        clipToPadding = false
        pivotX = 0f
        pivotY = 0f
    }

    init {
        clipChildren = false
        clipToPadding = false
        addView(content)
    }

    fun setContent(view: View) {
        content.removeAllViews()
        content.addView(view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        val scale = if (height > 0) height / naturalHeight.toFloat() else 1f
        val innerWidth = (width / scale).roundToInt().coerceAtLeast(1)
        content.measure(MeasureSpec.makeMeasureSpec(innerWidth, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(naturalHeight, MeasureSpec.EXACTLY))
        content.scaleX = scale
        content.scaleY = scale
        setMeasuredDimension(width, height)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        content.layout(0, 0, content.measuredWidth, content.measuredHeight)
    }
}
