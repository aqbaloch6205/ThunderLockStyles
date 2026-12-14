package com.drdisagree.xmorphclock.xposed.clock

import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import com.drdisagree.xmorphclock.R
import com.drdisagree.xmorphclock.xposed.hook.HookEnv
import com.kieronquinn.app.smartspacer.sdk.client.R as SdkR

internal object LockSmartspace {

    fun createView(context: Context, module: Context): View? = runCatching {
        val themed = SmartspaceContext(context, module)
        val smartspace = LayoutInflater.from(themed).inflate(R.layout.lock_smartspace, null) as LockSmartspaceView
        smartspace.setTintColour(Color.WHITE)
        smartspace.setApplyShadowIfRequired(true)
        SmartspaceFrame(context, module.resources.getDimensionPixelSize(SdkR.dimen.smartspace_height)).apply { setContent(smartspace) }
    }.onFailure { HookEnv.log("Smartspacer view failed", it) }.getOrNull()
}
