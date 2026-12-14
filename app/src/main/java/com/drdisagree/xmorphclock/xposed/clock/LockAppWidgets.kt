package com.drdisagree.xmorphclock.xposed.clock

import android.annotation.SuppressLint
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.IntentSender
import android.content.SharedPreferences
import android.os.SystemClock
import android.os.UserManager
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.drdisagree.xmorphclock.BuildConfig
import com.drdisagree.xmorphclock.data.source.AppWidgetContract
import com.drdisagree.xmorphclock.domain.model.AppWidgetRef
import com.drdisagree.xmorphclock.xposed.hook.HookEnv
import com.drdisagree.xmorphclock.xposed.hook.findField
import com.drdisagree.xmorphclock.xposed.hook.findMethod
import com.drdisagree.xmorphclock.xposed.prefs.ModulePrefs

@SuppressLint("StaticFieldLeak")
internal object LockAppWidgets {

    private var context: Context? = null
    private var host: AppWidgetHost? = null
    private var prefs: SharedPreferences? = null
    private var listening = false
    private val refused = HashMap<String, Long>()

    private val setupReceiver = object : BroadcastReceiver() {
        override fun onReceive(receiverContext: Context, intent: Intent) {
            val app = context ?: return
            val key = intent.getStringExtra(AppWidgetContract.EXTRA_KEY) ?: return
            val provider = intent.getStringExtra(AppWidgetContract.EXTRA_PROVIDER) ?: return
            refused.remove(key)
            val sender = bind(AppWidgetRef(key, provider))?.let(::configSender)
            app.sendBroadcast(
                Intent(AppWidgetContract.ACTION_SETUP_RESULT)
                    .setPackage(BuildConfig.APPLICATION_ID)
                    .putExtra(AppWidgetContract.EXTRA_KEY, key)
                    .putExtra(AppWidgetContract.EXTRA_SENDER, sender)
            )
        }
    }

    fun start(context: Context) {
        if (this.context != null) return
        val app = context.applicationContext ?: context
        this.context = app
        prefs = runCatching { app.createDeviceProtectedStorageContext().getSharedPreferences(STORE, Context.MODE_PRIVATE) }.getOrNull()
        host = runCatching { AppWidgetHost(app, AppWidgetContract.HOST_ID) }
            .onFailure { HookEnv.log("App widget host unavailable", it) }
            .getOrNull()
        runCatching {
            ContextCompat.registerReceiver(
                app,
                setupReceiver,
                IntentFilter(AppWidgetContract.ACTION_SETUP),
                AppWidgetContract.PERMISSION,
                null,
                ContextCompat.RECEIVER_EXPORTED
            )
        }.onFailure { HookEnv.log("App widget setup channel unavailable", it) }
        ModulePrefs.addListener { prune() }
        prune()
    }

    fun setListening(value: Boolean) {
        val current = host ?: return
        if (listening == value) return
        if (value && !unlocked()) return
        runCatching { if (value) current.startListening() else current.stopListening() }
            .onSuccess { listening = value }
            .onFailure { HookEnv.log("App widget listening failed", it) }
    }

    fun createView(context: Context, ref: AppWidgetRef): AppWidgetHostView? {
        val current = host ?: return null
        val id = bind(ref) ?: return null
        val info = info(id) ?: return null
        return runCatching { current.createView(context, id, info) }
            .onFailure { HookEnv.log("App widget view failed: ${ref.provider}", it) }
            .getOrNull()
            ?.also(AppWidgetClicks::attach)
    }

    private fun bind(ref: AppWidgetRef): Int? {
        val current = host ?: return null
        val manager = manager() ?: return null
        if (!unlocked()) return null
        stored(ref.key)?.let { id ->
            val provider = runCatching { manager.getAppWidgetInfo(id) }.getOrElse { return null }?.provider?.flattenToString()
            if (provider == ref.provider) return id
            delete(ref.key, id)
        }
        val now = SystemClock.uptimeMillis()
        refused[ref.key]?.let { if (now - it < RETRY_MS) return null }
        val provider = ComponentName.unflattenFromString(ref.provider) ?: return null
        val id = runCatching { current.allocateAppWidgetId() }.getOrNull() ?: return null
        val bound = runCatching { manager.bindAppWidgetIdIfAllowed(id, provider) }
            .onFailure { HookEnv.log("App widget bind failed: ${ref.provider}", it) }
            .getOrDefault(false)
        if (!bound) {
            runCatching { current.deleteAppWidgetId(id) }
            refused[ref.key] = now
            HookEnv.log("App widget bind refused: ${ref.provider}")
            return null
        }
        prefs?.edit { putString(ref.key, "$id$ENTRY_SEPARATOR${System.currentTimeMillis()}") }
        return id
    }

    private fun configSender(id: Int): IntentSender? = runCatching {
        val service = AppWidgetHost::class.java.findField(SERVICE_FIELD)?.get(null) ?: return null
        val method = service.javaClass.findMethod(CONFIG_SENDER) { it.parameterCount == CONFIG_SENDER_ARGS } ?: return null
        method.invoke(service, context?.opPackageName, id, 0) as? IntentSender
    }.onFailure { HookEnv.log("App widget setup unavailable", it) }.getOrNull()

    private fun prune() {
        val keys = ModulePrefs.appWidgetKeys ?: return
        val current = host ?: return
        if (!unlocked()) return
        val store = prefs ?: return
        val now = System.currentTimeMillis()
        val kept = HashSet<Int>()
        store.all.forEach { (key, value) ->
            val entry = (value as? String)?.split(ENTRY_SEPARATOR) ?: return@forEach
            val id = entry.getOrNull(0)?.toIntOrNull() ?: return@forEach
            val boundAt = entry.getOrNull(1)?.toLongOrNull() ?: 0L
            if (key in keys || now - boundAt < GRACE_MS) kept += id else delete(key, id)
        }
        runCatching { current.appWidgetIds }.getOrNull()?.forEach { id ->
            if (id !in kept) runCatching { current.deleteAppWidgetId(id) }
        }
    }

    private fun stored(key: String): Int? =
        prefs?.getString(key, null)?.substringBefore(ENTRY_SEPARATOR)?.toIntOrNull()

    private fun delete(key: String, id: Int) {
        runCatching { host?.deleteAppWidgetId(id) }
        prefs?.edit { remove(key) }
    }

    private fun info(id: Int) = runCatching { manager()?.getAppWidgetInfo(id) }
        .onFailure { HookEnv.log("App widget info unavailable", it) }
        .getOrNull()

    private fun unlocked(): Boolean =
        context?.getSystemService(UserManager::class.java)?.isUserUnlocked != false

    private fun manager(): AppWidgetManager? = context?.let { runCatching { AppWidgetManager.getInstance(it) }.getOrNull() }

    private const val STORE = "xmorph_app_widgets"
    private const val ENTRY_SEPARATOR = ":"
    private const val SERVICE_FIELD = "sService"
    private const val CONFIG_SENDER = "createAppWidgetConfigIntentSender"
    private const val CONFIG_SENDER_ARGS = 3
    private const val RETRY_MS = 30_000L
    private const val GRACE_MS = 10 * 60_000L
}
