package com.drdisagree.xmorphclock.xposed.clock

import android.content.Context
import android.os.Process
import android.util.AttributeSet
import com.kieronquinn.app.smartspacer.sdk.client.views.BcSmartspaceView
import com.kieronquinn.app.smartspacer.sdk.model.SmartspaceConfig
import com.kieronquinn.app.smartspacer.sdk.model.SmartspaceTarget
import com.kieronquinn.app.smartspacer.sdk.model.UiSurface

internal class LockSmartspaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : BcSmartspaceView(context, attrs) {

    override val config: SmartspaceConfig = SmartspaceConfig(
        TARGET_COUNT,
        UiSurface.LOCKSCREEN,
        context.packageManager.getNameForUid(Process.myUid()) ?: context.packageName
    )

    override fun onInteraction(target: SmartspaceTarget, actionId: String?) {
        super.onInteraction(target, actionId)
        KeyguardDismiss.request(context)
    }

    private companion object {
        const val TARGET_COUNT = 5
    }
}
