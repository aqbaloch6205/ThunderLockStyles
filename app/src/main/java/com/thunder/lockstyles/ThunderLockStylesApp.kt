package com.thunder.lockstyles

import android.app.Application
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
    }
}
