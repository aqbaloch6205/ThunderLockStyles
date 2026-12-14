package com.drdisagree.xmorphclock.xposed.launcher

import android.graphics.Matrix
import android.graphics.Rect
import android.os.Build
import android.view.AttachedSurfaceControl
import android.view.SurfaceControl
import android.view.SurfaceControlViewHost
import android.view.View
import java.lang.reflect.Method

internal class WindowClockLayer(private val anchor: View) {

    private var target: SurfaceControl? = null
    private var parent: AttachedSurfaceControl? = null
    private val matrix = Matrix()
    private val values = FloatArray(9)
    private val crop = Rect()
    private var x = Float.NaN
    private var y = Float.NaN
    private var scaleX = Float.NaN
    private var scaleY = Float.NaN
    private var width = -1
    private var height = -1
    private var alpha = -1f

    fun attach(surfacePackage: SurfaceControlViewHost.SurfacePackage?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        val next = surfacePackage?.surfaceControl
        if (next === target) return
        if (next == null) {
            detach()
            return
        }
        target = next
        parent = null
    }

    fun sync(alpha: Float, immediate: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        val surface = target?.takeIf { it.isValid } ?: return
        val root = anchor.rootSurfaceControl?.takeIf { anchor.isAttachedToWindow } ?: return
        var transaction: SurfaceControl.Transaction? = null
        if (root !== parent) {
            val reparent = root.buildReparentTransaction(surface) ?: return
            parent = root
            reset()
            transaction = placeBelowContent(reparent, surface, root)
        }
        matrix.reset()
        anchor.transformMatrixToGlobal(matrix)
        matrix.getValues(values)
        val nextX = values[Matrix.MTRANS_X]
        val nextY = values[Matrix.MTRANS_Y]
        val nextScaleX = values[Matrix.MSCALE_X]
        val nextScaleY = values[Matrix.MSCALE_Y]
        if (nextX != x || nextY != y) {
            x = nextX
            y = nextY
            transaction = (transaction ?: SurfaceControl.Transaction()).setPosition(surface, nextX, nextY)
        }
        if (nextScaleX != scaleX || nextScaleY != scaleY) {
            scaleX = nextScaleX
            scaleY = nextScaleY
            transaction = (transaction ?: SurfaceControl.Transaction()).setScale(surface, nextScaleX, nextScaleY)
        }
        if (anchor.width != width || anchor.height != height) {
            width = anchor.width
            height = anchor.height
            crop.set(0, 0, width, height)
            transaction = (transaction ?: SurfaceControl.Transaction()).setCrop(surface, crop)
        }
        if (alpha != this.alpha) {
            this.alpha = alpha
            transaction = (transaction ?: SurfaceControl.Transaction()).setAlpha(surface, alpha).setVisibility(surface, alpha > 0f)
        }
        if (transaction == null) return
        if (immediate) {
            transaction.apply()
        } else {
            root.applyTransactionOnDraw(transaction)
            anchor.invalidate()
        }
    }

    fun reattach() {
        parent = null
    }

    fun detach() {
        target?.takeIf { it.isValid }?.let { SurfaceControl.Transaction().reparent(it, null).apply() }
        target = null
        parent = null
        reset()
    }

    private fun placeBelowContent(transaction: SurfaceControl.Transaction, surface: SurfaceControl, root: AttachedSurfaceControl): SurfaceControl.Transaction {
        val content = runCatching { root.javaClass.getMethod(GET_SURFACE_CONTROL).invoke(root) as? SurfaceControl }.getOrNull()?.takeIf { it.isValid }
        val placed = content != null && SET_RELATIVE_LAYER?.let { method -> runCatching { method.invoke(transaction, surface, content, BELOW_CONTENT) }.isSuccess } == true
        if (!placed) transaction.setLayer(surface, BELOW_CONTENT)
        return transaction
    }

    private fun reset() {
        x = Float.NaN
        y = Float.NaN
        scaleX = Float.NaN
        scaleY = Float.NaN
        width = -1
        height = -1
        alpha = -1f
    }
}

private const val BELOW_CONTENT = -2
private const val GET_SURFACE_CONTROL = "getSurfaceControl"

private val SET_RELATIVE_LAYER: Method? by lazy {
    runCatching {
        SurfaceControl.Transaction::class.java.getMethod("setRelativeLayer", SurfaceControl::class.java, SurfaceControl::class.java, Int::class.javaPrimitiveType)
    }.getOrNull()
}
