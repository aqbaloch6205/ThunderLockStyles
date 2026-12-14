package com.thunder.lockstyles.ui.main

import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thunder.lockstyles.ThunderLockStylesApp
import com.thunder.lockstyles.domain.model.ClockGeometry
import com.thunder.lockstyles.domain.model.ThemeMode
import com.thunder.lockstyles.engine.FaceFont
import com.thunder.lockstyles.ui.AppViewModel
import com.thunder.lockstyles.ui.appViewModelFactory
import com.thunder.lockstyles.ui.components.DefaultClockGeometry
import com.thunder.lockstyles.ui.navigation.AppNavigation
import com.thunder.lockstyles.ui.theme.ThunderLockStylesTheme

class MainActivity : ComponentActivity() {

    private fun screenGeometry(): ClockGeometry {
        val bounds = windowManager.maximumWindowMetrics.bounds
        val aspect = bounds.width().toFloat() / bounds.height().coerceAtLeast(1)
        return DefaultClockGeometry.copy(aspect = aspect)
    }


    private val container by lazy { (application as ThunderLockStylesApp).container }
    private val appViewModel: AppViewModel by viewModels { appViewModelFactory(container) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        window.isNavigationBarContrastEnforced = false
        // opened by Thunder Styles for a result: leaving the editor hands the edited screen back
        setResult(RESULT_OK)
        holdSplash()
        setContent {
            val systemWallpaper by appViewModel.wallpaper.collectAsStateWithLifecycle()
            // the wallpaper that was just picked shows at once, before the system has finished setting it
            val picked by container.wallpaperLibrary.preview.collectAsStateWithLifecycle()
            val pickedImage = androidx.compose.runtime.remember(picked) { picked?.asImageBitmap() }
            val wallpaper = pickedImage ?: systemWallpaper
            val geometry by appViewModel.geometry.collectAsStateWithLifecycle()
            val faceData by appViewModel.faceData.collectAsStateWithLifecycle()
            val sampleFaceData by appViewModel.sampleFaceData.collectAsStateWithLifecycle()
            val depth by appViewModel.depth.collectAsStateWithLifecycle()
            val themeMode by appViewModel.themeMode.collectAsStateWithLifecycle()
            val uiStyle by appViewModel.uiStyle.collectAsStateWithLifecycle()
            val dark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                window.isNavigationBarContrastEnforced = false
            }
            ThunderLockStylesTheme(dark, uiStyle) {
                AppNavigation(container, wallpaper, if (pickedImage != null) null else depth, geometry ?: screenGeometry(), faceData, sampleFaceData, openScreens = intent?.action == "com.thunder.lockstyles.action.SCREENS")
            }
        }
    }

    private fun holdSplash() {
        val content = window.decorView
        val started = SystemClock.uptimeMillis()
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val ready = FaceFont.isWarm || SystemClock.uptimeMillis() - started > SPLASH_MAX_MS
                if (ready) content.viewTreeObserver.removeOnPreDrawListener(this)
                return ready
            }
        })
    }
}

private const val SPLASH_MAX_MS = 400L
