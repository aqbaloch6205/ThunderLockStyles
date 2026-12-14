package com.drdisagree.xmorphclock.xposed.launcher

import android.view.View
import java.util.WeakHashMap

internal object LauncherEffects {

    private val effected = WeakHashMap<View, Boolean>()

    fun update(view: View, active: Boolean): Boolean {
        return if (active) effected.put(view, true) == null else effected.remove(view) != null
    }

    fun covers(view: View): Boolean {
        if (effected.isEmpty()) return false
        var node: View? = view
        while (node != null) {
            if (effected.containsKey(node)) return true
            node = node.parent as? View
        }
        return false
    }
}
