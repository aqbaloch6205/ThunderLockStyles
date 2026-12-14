package com.drdisagree.xmorphclock.xposed.clock

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.Context
import com.drdisagree.xmorphclock.xposed.hook.HookEnv
import com.drdisagree.xmorphclock.xposed.hook.findMethod

@SuppressLint("PrivateApi")
internal object KeyguardDismiss {

    fun request(context: Context) {
        if (context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != true) return
        runCatching {
            val windowManager = Class.forName(WINDOW_MANAGER_GLOBAL).getMethod(GET_WINDOW_MANAGER).invoke(null) ?: return
            windowManager.javaClass.findMethod(DISMISS_KEYGUARD) { it.parameterCount == 2 }?.invoke(windowManager, null, null)
        }.onFailure { HookEnv.log("Keyguard dismiss failed", it) }
    }

    private const val WINDOW_MANAGER_GLOBAL = "android.view.WindowManagerGlobal"
    private const val GET_WINDOW_MANAGER = "getWindowManagerService"
    private const val DISMISS_KEYGUARD = "dismissKeyguard"
}
