package com.drdisagree.xmorphclock.xposed.home

import android.os.Binder
import android.os.Handler
import android.os.Looper
import android.os.Parcel

internal class HomeClockControl(
    private val onVisible: (Boolean) -> Unit,
    private val onPosition: (Int, Int, Float, Float, Float, Float) -> Unit
) : Binder() {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean = when (code) {
        HomeClockContract.CODE_VISIBLE -> {
            mainHandler.post { onVisible(true) }
            true
        }

        HomeClockContract.CODE_HIDDEN -> {
            mainHandler.post { onVisible(false) }
            true
        }

        HomeClockContract.CODE_POSITION -> {
            val x = data.readInt()
            val y = data.readInt()
            val scale = if (data.dataAvail() >= Float.SIZE_BYTES) data.readFloat() else 1f
            val zoom = if (data.dataAvail() >= Float.SIZE_BYTES) data.readFloat() else 0f
            val offsetX = if (data.dataAvail() >= Float.SIZE_BYTES) data.readFloat() else CENTER
            val offsetY = if (data.dataAvail() >= Float.SIZE_BYTES) data.readFloat() else CENTER
            mainHandler.post { onPosition(x, y, scale, zoom, offsetX, offsetY) }
            true
        }

        else -> super.onTransact(code, data, reply, flags)
    }
}

private const val CENTER = 0.5f
