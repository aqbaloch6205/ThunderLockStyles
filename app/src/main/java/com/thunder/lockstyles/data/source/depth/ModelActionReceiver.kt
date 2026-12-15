package com.thunder.lockstyles.data.source.depth

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.thunder.lockstyles.ThunderLockStylesApp

/** Pause / Resume buttons of the download notification. */
class ModelActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val model = (context.applicationContext as? ThunderLockStylesApp)?.container?.depthModel ?: return
        when (intent.action) {
            ModelNotifications.ACTION_PAUSE -> model.pause()
            ModelNotifications.ACTION_RESUME -> model.start()
        }
    }
}
