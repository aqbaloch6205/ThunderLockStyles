package com.drdisagree.xmorphclock.xposed.home

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.WindowManager
import android.window.SurfaceSyncGroup
import androidx.core.content.ContextCompat
import com.drdisagree.xmorphclock.xposed.clock.ClockController
import com.drdisagree.xmorphclock.xposed.clock.ClockHost
import com.drdisagree.xmorphclock.xposed.hook.HookEnv
import com.drdisagree.xmorphclock.xposed.prefs.ModulePrefs
import com.drdisagree.xmorphclock.xposed.signal.ClockSignals

@SuppressLint("StaticFieldLeak")
internal object HomeClockRenderer {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessions = LinkedHashMap<IBinder, HomeClockSession>()
    private var context: Context? = null
    private var host: ClockHost? = null
    @Volatile
    private var awaitingReveal = false
    private val revealTimeout = Runnable { revealed() }
    private val landTimeout = Runnable { landingSession?.let(::swap) ?: flight?.hide() }
    private val watchdog = Runnable {
        cancelFlight()
        flight?.release()
    }
    private var landingSession: HomeClockSession? = null
    private var flightToken = 0
    private var flight: HomeClockFlight? = null
    private var flightSession: HomeClockSession? = null
    private var arrived = false
    private val location = IntArray(2)
    private val landing = FloatArray(3)
    private val wallpaper = RectF()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(receiverContext: Context, intent: Intent) {
            val args = intent.getBundleExtra(HomeClockContract.EXTRA_ARGS) ?: return
            val callback = args.getBinder(HomeClockContract.KEY_CALLBACK) ?: return
            when (intent.action) {
                HomeClockContract.ACTION_REQUEST -> request(callback, args)
                HomeClockContract.ACTION_RELEASE -> sessions.remove(callback)?.release(notify = false)
            }
        }
    }

    fun start(context: Context, host: ClockHost) {
        if (this.context != null) return
        val app = context.applicationContext
        this.context = app
        this.host = host
        val filter = IntentFilter().apply {
            addAction(HomeClockContract.ACTION_REQUEST)
            addAction(HomeClockContract.ACTION_RELEASE)
        }
        ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        ModulePrefs.addListener(::refresh)
        ClockSignals.addListener(::applyProgress)
        LauncherReveal.install { amount -> if (amount > 0f && awaitingReveal) mainHandler.post { revealed() } }
        HomeBackdrop.addListener(::applyBackdrop)
        HomeBackdrop.addScaleListener(::applyScale)
        HomeBackdrop.install()
        HomeClockContract.LAUNCHERS.forEach { launcher ->
            runCatching { app.sendBroadcast(Intent(HomeClockContract.ACTION_READY).setPackage(launcher)) }
        }
    }

    private fun request(callback: IBinder, args: Bundle) {
        val context = context ?: return
        if (!ModulePrefs.isClockEnabled) {
            HomeClockLink.send(callback, HomeClockContract.CODE_RELEASE)
            return
        }
        val token = args.getBinder(HomeClockContract.KEY_HOST_TOKEN)
        val width = args.getInt(HomeClockContract.KEY_WIDTH)
        val height = args.getInt(HomeClockContract.KEY_HEIGHT)
        if (width <= 0 || height <= 0) return
        sessions[callback]?.let { session ->
            if (session.hostToken == token) {
                session.resize(width, height)
                session.redeliver()
                return
            }
            sessions.remove(callback)
            session.release(notify = false)
        }
        val face = host?.face ?: return
        val fontContext = host?.fontContext ?: return
        val display = context.getSystemService(DisplayManager::class.java)?.getDisplay(args.getInt(HomeClockContract.KEY_DISPLAY)) ?: return
        val clockWidth = host?.clockWidth?.takeIf { it > 0 } ?: display.mode.physicalWidth
        val x = args.getInt(HomeClockContract.KEY_X)
        val y = args.getInt(HomeClockContract.KEY_Y)
        val session = runCatching { HomeClockSession(context, display, token, callback, face, fontContext, width, height, clockWidth, x, y) }
            .onFailure { HookEnv.log("Home clock failed", it) }
            .getOrNull() ?: return
        sessions[callback] = session
        runCatching { callback.linkToDeath({ mainHandler.post { sessions.remove(callback)?.release(notify = false) } }, 0) }
        session.setLarge(homeLarge())
        applyProgress(session)
        session.setBackdrop(HomeBackdrop.frame)
        HomeBackdrop.ensure(context)
        HookEnv.log("Home clock attached ${width}x$height")
    }

    private fun refresh() {
        if (!ModulePrefs.isClockEnabled) {
            sessions.values.forEach { it.release(notify = true) }
            sessions.clear()
            return
        }
        val face = host?.face ?: return
        val width = host?.clockWidth ?: 0
        val large = homeLarge()
        sessions.values.forEach {
            it.setFace(face)
            it.setClockWidth(width)
            it.setLarge(large)
        }
    }

    private fun applyBackdrop() {
        if (sessions.isEmpty()) return
        val frame = HomeBackdrop.frame
        sessions.values.forEach { it.setBackdrop(frame) }
    }

    private fun applyScale() {
        sessions.values.forEach { it.updateBackdrop() }
        retarget()
    }

    private fun retarget() {
        val session = flightSession ?: landingSession ?: return
        val context = context ?: return
        val bounds = context.getSystemService(WindowManager::class.java)?.currentWindowMetrics?.bounds ?: return
        if (!session.landing(bounds.width(), bounds.height(), landing)) return
        if (!session.wallpaperRect(wallpaper)) wallpaper.setEmpty()
        flight?.retarget(landing, wallpaper)
    }

    private fun revealed() {
        mainHandler.removeCallbacks(revealTimeout)
        if (!awaitingReveal) return
        awaitingReveal = false
        if (arrived) land()
    }

    private fun applyProgress() {
        val unlock = ClockSignals.unlockProgress
        when {
            unlock <= 0f -> {
                awaitingReveal = true
                mainHandler.removeCallbacks(revealTimeout)
                cancelFlight()
                if (!ClockSignals.isAsleep && sessions.isNotEmpty()) prepareFlight() else flight?.release()
            }

            else -> {
                if (awaitingReveal && flightSession == null && !arrived) startFlight()
                if (flightSession != null && !arrived) {
                    if (unlock < 1f) {
                        flight?.scrub(unlock, location.takeIf { host?.clockLocation(it) == true })
                    } else {
                        finishFlight()
                    }
                }
                if (unlock >= 1f && awaitingReveal && !mainHandler.hasCallbacks(revealTimeout)) mainHandler.postDelayed(revealTimeout, REVEAL_TIMEOUT_MS)
            }
        }
        if (ClockSignals.isAsleep && flightSession == null) flight?.release()
        sessions.values.forEach(::applyProgress)
    }

    private fun applyProgress(session: HomeClockSession) {
        session.setKeyguardGone(ClockSignals.unlockProgress >= 1f)
    }

    private fun prepareFlight() {
        val context = context ?: return
        val host = host ?: return
        val face = host.face ?: return
        val fontContext = host.fontContext ?: return
        val runner = flight ?: HomeClockFlight(context, fontContext).also { flight = it }
        runner.prepare(face, host.clockWidth)
    }

    private fun startFlight() {
        val context = context ?: return
        val host = host ?: return
        val runner = flight ?: return
        if (!host.clockLocation(location) || !homeOnTop(context)) return
        val bounds = context.getSystemService(WindowManager::class.java)?.currentWindowMetrics?.bounds ?: return
        val session = sessions.values.firstOrNull { it.landing(bounds.width(), bounds.height(), landing) } ?: return
        mainHandler.removeCallbacks(landTimeout)
        flightToken++
        if (!session.wallpaperRect(wallpaper)) wallpaper.setEmpty()
        val started = runner.begin(location, ClockController.largeAmount, homeLarge(), landing, wallpaper, HomeBackdrop.frame) {
            if (flightSession === session) host.setHandoff(true)
        }
        if (!started) return
        session.setFlying(true)
        session.onMoved = ::retarget
        flightSession = session
        mainHandler.removeCallbacks(watchdog)
        mainHandler.postDelayed(watchdog, FLIGHT_WATCHDOG_MS)
    }

    private fun homeLarge(): Float = if (ModulePrefs.isDynamicClock) 0f else 1f

    @Suppress("DEPRECATION")
    private fun homeOnTop(context: Context): Boolean {
        val top = runCatching { context.getSystemService(ActivityManager::class.java)?.getRunningTasks(1)?.firstOrNull()?.topActivity?.packageName }.getOrNull() ?: return false
        val home = context.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName
        return top == home
    }

    private fun finishFlight() {
        if (flightSession == null) return
        flight?.finish {
            arrived = true
            if (!awaitingReveal) land()
        }
    }

    private fun land() {
        arrived = false
        val session = flightSession
        flightSession = null
        host?.setHandoff(false)
        if (session == null) {
            flight?.land()
            return
        }
        val token = flightToken
        landingSession = session
        mainHandler.removeCallbacks(landTimeout)
        mainHandler.postDelayed(landTimeout, LAND_TIMEOUT_MS)
        session.whenReady {
            if (token != flightToken) return@whenReady
            mainHandler.removeCallbacks(landTimeout)
            swap(session)
        }
    }

    private fun swap(session: HomeClockSession) {
        mainHandler.removeCallbacks(watchdog)
        if (landingSession === session) landingSession = null
        session.onMoved = null
        val runner = flight
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || runner == null) {
            session.reveal { runner?.land() }
            return
        }
        val group = SurfaceSyncGroup(SYNC_NAME)
        session.surfaceControl?.let { group.add(it, null) }
        runner.surfaceControl?.let { group.add(it, null) }
        session.setFlying(false)
        runner.hide()
        group.markSyncReady()
    }

    private fun cancelFlight() {
        arrived = false
        landingSession = null
        mainHandler.removeCallbacks(landTimeout)
        mainHandler.removeCallbacks(watchdog)
        if (flightSession == null) return
        host?.setHandoff(false)
        flightSession?.onMoved = null
        flightSession?.setFlying(false)
        flightSession = null
        flight?.cancel()
    }

    private const val REVEAL_TIMEOUT_MS = 400L
    private const val LAND_TIMEOUT_MS = 800L
    private const val FLIGHT_WATCHDOG_MS = 2500L
    private const val SYNC_NAME = "XMorphHomeClock"
}
