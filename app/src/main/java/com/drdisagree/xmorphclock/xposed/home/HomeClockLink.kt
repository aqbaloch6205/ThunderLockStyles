package com.drdisagree.xmorphclock.xposed.home

import android.os.IBinder
import android.os.Parcel
import android.os.RemoteException
import android.view.SurfaceControlViewHost

internal object HomeClockLink {

    fun send(callback: IBinder, code: Int, surface: SurfaceControlViewHost.SurfacePackage? = null, control: IBinder? = null) {
        val data = Parcel.obtain()
        try {
            data.writeTypedObject(surface, 0)
            data.writeStrongBinder(control)
            callback.transact(code, data, null, IBinder.FLAG_ONEWAY)
        } catch (_: RemoteException) {
        } finally {
            data.recycle()
        }
    }

    fun sendPosition(control: IBinder, x: Int, y: Int, scale: Float, zoom: Float, offsetX: Float, offsetY: Float) {
        val data = Parcel.obtain()
        try {
            data.writeInt(x)
            data.writeInt(y)
            data.writeFloat(scale)
            data.writeFloat(zoom)
            data.writeFloat(offsetX)
            data.writeFloat(offsetY)
            control.transact(HomeClockContract.CODE_POSITION, data, null, IBinder.FLAG_ONEWAY)
        } catch (_: RemoteException) {
        } finally {
            data.recycle()
        }
    }
}
