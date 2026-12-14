package com.drdisagree.xmorphclock.xposed.launcher

import android.annotation.SuppressLint
import android.content.Context
import android.view.View

@SuppressLint("ViewConstructor")
internal class HomeClockAnchor(
    context: Context,
    private val onWindowVisible: (Boolean) -> Unit,
    private val onResized: () -> Unit
) : View(context) {

    init {
        setWillNotDraw(true)
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        onWindowVisible(visibility == VISIBLE)
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        if (width > 0 && height > 0) onResized()
    }
}
