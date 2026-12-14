package com.drdisagree.xmorphclock.data.source

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.widget.RemoteViews
import com.drdisagree.xmorphclock.R

class HomeClockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget_home_clock)
        clockIntent(context)?.let { views.setOnClickPendingIntent(R.id.home_clock_root, it) }
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    private fun clockIntent(context: Context): PendingIntent? {
        val alarms = Intent(AlarmClock.ACTION_SHOW_ALARMS)
        val clock = context.packageManager.resolveActivity(alarms, 0)?.activityInfo?.packageName
        val intent = clock?.let(context.packageManager::getLaunchIntentForPackage) ?: alarms.takeIf { clock != null } ?: return null
        return PendingIntent.getActivity(
            context,
            0,
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}
