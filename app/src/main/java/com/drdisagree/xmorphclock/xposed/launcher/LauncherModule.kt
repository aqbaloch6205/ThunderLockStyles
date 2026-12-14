package com.drdisagree.xmorphclock.xposed.launcher

import android.app.WallpaperManager
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.RenderEffect
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.drdisagree.xmorphclock.xposed.home.HomeClockContract
import com.drdisagree.xmorphclock.xposed.hook.HookEnv
import com.drdisagree.xmorphclock.xposed.hook.HostApplication
import com.drdisagree.xmorphclock.xposed.hook.hookAfter
import java.util.WeakHashMap

internal object LauncherModule {

    private val hosts = WeakHashMap<AppWidgetHostView, WidgetClockHost>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var started = false
    private var receiving = false

    @Volatile
    var wallpaperZoom = 0f
        private set

    @Volatile
    var wallpaperX = CENTER
        private set

    @Volatile
    var wallpaperY = CENTER
        private set

    private val readyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                HomeClockContract.ACTION_READY -> synchronized(hosts) { hosts.values.toList() }.forEach { it.request() }
                HomeClockContract.ACTION_REQUEST_LAUNCHER_REPORT -> Unit
                else -> return
            }
            LauncherReporter.update()
        }
    }

    @Synchronized
    fun start() {
        if (started) return
        started = true
        runCatching {
            AppWidgetHostView::class.java.getMethod(SET_APP_WIDGET, Int::class.javaPrimitiveType, AppWidgetProviderInfo::class.java)
                .hookAfter { chain, _ -> (chain.thisObject as? AppWidgetHostView)?.let(::bind) }
            AppWidgetHostView::class.java.getMethod(UPDATE_APP_WIDGET, RemoteViews::class.java)
                .hookAfter { chain, _ -> (chain.thisObject as? AppWidgetHostView)?.let { view -> synchronized(hosts) { hosts[view] }?.restack() } }
            WallpaperManager::class.java.getMethod(SET_ZOOM_OUT, IBinder::class.java, Float::class.javaPrimitiveType)
                .hookAfter { chain, _ -> (chain.args.getOrNull(1) as? Float)?.let(::onZoom) }
            WallpaperManager::class.java.getMethod(SET_OFFSETS, IBinder::class.java, Float::class.javaPrimitiveType, Float::class.javaPrimitiveType)
                .hookAfter { chain, _ -> onOffsets(chain.args.getOrNull(1) as? Float ?: CENTER, chain.args.getOrNull(2) as? Float ?: CENTER) }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                View::class.java.getMethod(SET_RENDER_EFFECT, RenderEffect::class.java)
                    .hookAfter { chain, _ -> (chain.thisObject as? View)?.let { view -> onEffect(view, chain.args.firstOrNull() != null) } }
            }
        }.onSuccess {
            LauncherReporter.hooked(true)
        }.onFailure {
            LauncherReporter.hooked(false, it)
            HookEnv.log("Home clock hooks failed", it)
        }
        mainHandler.post { HostApplication.get()?.let(::listen) }
    }

    private fun onZoom(zoom: Float) {
        if (zoom == wallpaperZoom) return
        wallpaperZoom = zoom
        syncWallpaper()
    }

    private fun onOffsets(x: Float, y: Float) {
        if (x == wallpaperX && y == wallpaperY) return
        wallpaperX = x
        wallpaperY = y
        syncWallpaper()
    }

    private fun syncWallpaper() {
        if (Looper.myLooper() !== Looper.getMainLooper()) {
            mainHandler.post(::syncWallpaper)
            return
        }
        synchronized(hosts) { hosts.values.toList() }.forEach { it.syncWallpaper() }
    }

    private fun onEffect(view: View, active: Boolean) {
        if (Looper.myLooper() !== Looper.getMainLooper()) return
        if (!LauncherEffects.update(view, active)) return
        synchronized(hosts) { hosts.values.toList() }.forEach { it.syncEffects() }
    }

    private fun bind(view: AppWidgetHostView) {
        val ours = view.appWidgetInfo?.provider == HomeClockContract.PROVIDER
        if (!ours) {
            synchronized(hosts) { hosts.remove(view) }?.let { stale ->
                mainHandler.post {
                    stale.destroy()
                    LauncherReporter.update()
                }
            }
            return
        }
        if (synchronized(hosts) { hosts.containsKey(view) }) return
        listen(view.context)
        val host = WidgetClockHost(view, LauncherReporter::update)
        synchronized(hosts) { hosts.putIfAbsent(view, host) }?.let { mainHandler.post { host.destroy() } }
        LauncherReporter.update()
    }

    @Synchronized
    private fun listen(context: Context) {
        if (receiving) return
        receiving = true
        val app = context.applicationContext
        val filter = IntentFilter().apply {
            addAction(HomeClockContract.ACTION_READY)
            addAction(HomeClockContract.ACTION_REQUEST_LAUNCHER_REPORT)
        }
        ContextCompat.registerReceiver(app, readyReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        LauncherReporter.bind(app, ::counts)
    }

    private fun counts(): Pair<Int, Int> {
        val placed = synchronized(hosts) { hosts.values.toList() }.filter { it.isPlaced }
        return placed.size to placed.count { it.isShowing }
    }

    private const val SET_APP_WIDGET = "setAppWidget"
    private const val UPDATE_APP_WIDGET = "updateAppWidget"
    private const val SET_RENDER_EFFECT = "setRenderEffect"
    private const val SET_ZOOM_OUT = "setWallpaperZoomOut"
    private const val SET_OFFSETS = "setWallpaperOffsets"
    private const val CENTER = 0.5f
}
