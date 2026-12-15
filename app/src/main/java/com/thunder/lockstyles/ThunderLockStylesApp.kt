package com.thunder.lockstyles

import android.app.Application
import android.content.res.Configuration
import com.thunder.lockstyles.data.source.RemoteLinkSource
import com.thunder.lockstyles.di.AppContainer
import com.thunder.lockstyles.engine.FaceFont

class ThunderLockStylesApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        RemoteLinkSource.init(this)
        FaceFont.init(this)
        FaceFont.warmUp()
        container = AppContainer(this)
        // catches up after boot if the theme flipped while the process was not running
        container.onNight((resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        container.onNight((newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES)
    }
}
