package com.drdisagree.xmorphclock.xposed.home

import android.content.ComponentName
import android.os.IBinder
import com.drdisagree.xmorphclock.BuildConfig
import com.drdisagree.xmorphclock.data.source.HomeClockWidgetProvider

internal object HomeClockContract {
    const val ACTION_REQUEST = "com.thunder.lock.action.REQUEST_HOME_CLOCK"
    const val ACTION_RELEASE = "com.thunder.lock.action.RELEASE_HOME_CLOCK"
    const val ACTION_READY = "com.thunder.lock.action.HOME_CLOCK_READY"
    const val ACTION_LAUNCHER_REPORT = "com.thunder.lock.action.LAUNCHER_REPORT"
    const val ACTION_REQUEST_LAUNCHER_REPORT = "com.thunder.lock.action.REQUEST_LAUNCHER_REPORT"
    const val EXTRA_ARGS = "args"
    const val EXTRA_REPORT = "report"
    const val KEY_CALLBACK = "callback"
    const val KEY_HOST_TOKEN = "hostToken"
    const val KEY_DISPLAY = "display"
    const val KEY_WIDTH = "width"
    const val KEY_HEIGHT = "height"
    const val KEY_X = "x"
    const val KEY_Y = "y"
    const val CODE_SURFACE = IBinder.FIRST_CALL_TRANSACTION
    const val CODE_RELEASE = IBinder.FIRST_CALL_TRANSACTION + 1
    const val CODE_VISIBLE = IBinder.FIRST_CALL_TRANSACTION + 2
    const val CODE_HIDDEN = IBinder.FIRST_CALL_TRANSACTION + 3
    const val CODE_POSITION = IBinder.FIRST_CALL_TRANSACTION + 4
    const val SYSTEMUI = "com.android.systemui"
    val PROVIDER = ComponentName(BuildConfig.APPLICATION_ID, HomeClockWidgetProvider::class.java.name)
    val LAUNCHERS = listOf("com.google.android.apps.nexuslauncher", "com.android.launcher3", "app.lawnchair")
}
