package com.drdisagree.xmorphclock.xposed.launcher

import android.annotation.SuppressLint
import android.content.Context
import android.view.SurfaceView

@SuppressLint("ViewConstructor")
internal class HomeClockSurface(context: Context, private val onWindowVisible: (Boolean) -> Unit) : SurfaceView(context) {

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        onWindowVisible(visibility == VISIBLE)
    }
}
