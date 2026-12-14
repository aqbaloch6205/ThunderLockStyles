package com.drdisagree.xmorphclock.xposed.launcher

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.drdisagree.xmorphclock.data.mapper.LauncherReportJsonMapper
import com.drdisagree.xmorphclock.domain.model.LauncherReport
import com.drdisagree.xmorphclock.xposed.home.HomeClockContract

@SuppressLint("StaticFieldLeak")
internal object LauncherReporter {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val sendLater = Runnable { send() }
    private var context: Context? = null
    private var state: () -> Pair<Int, Int> = { 0 to 0 }

    @Volatile
    private var hooked = false

    @Volatile
    private var error: String? = null

    fun hooked(success: Boolean, failure: Throwable? = null) {
        hooked = success
        error = failure?.let { "${it.javaClass.simpleName}: ${it.message}" }
        update()
    }

    fun bind(context: Context, state: () -> Pair<Int, Int>) {
        this.context = context
        this.state = state
        update()
    }

    fun update() {
        mainHandler.removeCallbacks(sendLater)
        mainHandler.postDelayed(sendLater, SEND_DELAY_MS)
    }

    private fun send() {
        val context = context ?: return
        val (widgets, showing) = state()
        val report = LauncherReport(
            packageName = context.packageName,
            version = version(context),
            timestamp = System.currentTimeMillis(),
            hooked = hooked,
            mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) MODE_LAYER else MODE_SURFACE,
            widgets = widgets,
            showing = showing,
            error = error
        )
        runCatching {
            context.sendBroadcast(
                Intent(HomeClockContract.ACTION_LAUNCHER_REPORT)
                    .setPackage(HomeClockContract.SYSTEMUI)
                    .putExtra(HomeClockContract.EXTRA_REPORT, LauncherReportJsonMapper.toJson(report).toString())
            )
        }
    }

    private fun version(context: Context): String = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        "${info.versionName} (${info.longVersionCode})"
    }.getOrDefault("")
}

private const val SEND_DELAY_MS = 300L
private const val MODE_LAYER = "window layer"
private const val MODE_SURFACE = "surface view"
