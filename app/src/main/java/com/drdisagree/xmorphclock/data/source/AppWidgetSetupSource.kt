package com.drdisagree.xmorphclock.data.source

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.IntentSender
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.drdisagree.xmorphclock.domain.model.AppWidgetRef
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

class AppWidgetSetupSource(private val context: Context) {

    suspend fun request(ref: AppWidgetRef): IntentSender? = withTimeoutOrNull(TIMEOUT_MS) {
        suspendCancellableCoroutine { continuation ->
            val app = context.applicationContext
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(receiverContext: Context, intent: Intent) {
                    if (intent.getStringExtra(AppWidgetContract.EXTRA_KEY) != ref.key) return
                    runCatching { app.unregisterReceiver(this) }
                    val sender = IntentCompat.getParcelableExtra(intent, AppWidgetContract.EXTRA_SENDER, IntentSender::class.java)
                    if (continuation.isActive) continuation.resume(sender)
                }
            }
            ContextCompat.registerReceiver(
                app,
                receiver,
                IntentFilter(AppWidgetContract.ACTION_SETUP_RESULT),
                AppWidgetContract.SENDER_PERMISSION,
                null,
                ContextCompat.RECEIVER_EXPORTED
            )
            continuation.invokeOnCancellation { runCatching { app.unregisterReceiver(receiver) } }
            app.sendBroadcast(
                Intent(AppWidgetContract.ACTION_SETUP)
                    .setPackage(ReportContract.SYSTEMUI_PACKAGE)
                    .putExtra(AppWidgetContract.EXTRA_KEY, ref.key)
                    .putExtra(AppWidgetContract.EXTRA_PROVIDER, ref.provider)
            )
        }
    }

    private companion object {
        const val TIMEOUT_MS = 4_000L
    }
}
