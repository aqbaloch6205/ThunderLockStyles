package com.drdisagree.xmorphclock.xposed.launcher

import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.view.SurfaceControlViewHost
import com.drdisagree.xmorphclock.xposed.home.HomeClockContract

internal class HomeClockCallback(
    private val onSurface: (SurfaceControlViewHost.SurfacePackage?, IBinder?) -> Unit,
    private val onDeclined: () -> Unit
) : Binder() {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean = when (code) {
        HomeClockContract.CODE_SURFACE -> {
            val surface = data.readTypedObject(SurfaceControlViewHost.SurfacePackage.CREATOR)
            val control = data.readStrongBinder()
            mainHandler.post { onSurface(surface, control) }
            true
        }

        HomeClockContract.CODE_RELEASE -> {
            mainHandler.post { onDeclined() }
            true
        }

        else -> super.onTransact(code, data, reply, flags)
    }
}
