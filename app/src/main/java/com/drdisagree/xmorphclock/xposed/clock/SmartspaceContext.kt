package com.drdisagree.xmorphclock.xposed.clock

import android.content.Context
import android.content.res.AssetManager
import android.content.res.Resources
import android.view.ContextThemeWrapper

internal class SmartspaceContext(base: Context, private val module: Context) :
    ContextThemeWrapper(base, android.R.style.Theme_DeviceDefault) {

    override fun getResources(): Resources = module.resources

    override fun getAssets(): AssetManager = module.assets

    override fun getClassLoader(): ClassLoader = SmartspaceContext::class.java.classLoader ?: super.getClassLoader()
}
