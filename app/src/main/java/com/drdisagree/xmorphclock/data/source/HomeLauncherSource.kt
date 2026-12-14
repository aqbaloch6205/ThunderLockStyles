package com.drdisagree.xmorphclock.data.source

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.drdisagree.xmorphclock.domain.model.HomeLauncher

class HomeLauncherSource(private val context: Context) {

    fun current(): HomeLauncher? = try {
        val manager = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val info = manager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
        info?.takeIf { it.packageName != RESOLVER }?.let {
            HomeLauncher(it.packageName, it.applicationInfo.loadLabel(manager).toString(), widgetPlaced())
        }
    } catch (_: Exception) {
        null
    }

    private fun widgetPlaced(): Boolean = runCatching {
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, HomeClockWidgetProvider::class.java)).isNotEmpty()
    }.getOrDefault(false)
}

private const val RESOLVER = "android"
