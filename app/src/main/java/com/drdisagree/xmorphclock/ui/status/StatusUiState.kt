package com.drdisagree.xmorphclock.ui.status

import com.drdisagree.xmorphclock.domain.model.DepthModelState
import com.drdisagree.xmorphclock.domain.model.FrameworkInfo
import com.drdisagree.xmorphclock.domain.model.HomeLauncher
import com.drdisagree.xmorphclock.domain.model.HookReport
import com.drdisagree.xmorphclock.domain.model.LauncherReport

data class StatusUiState(
    val framework: FrameworkInfo? = null,
    val report: HookReport? = null,
    val restarting: Boolean = false,
    val restartingLauncher: Boolean = false,
    val refresh: RefreshState = RefreshState.IDLE,
    val save: SaveState = SaveState.IDLE,
    val depthModel: DepthModelState = DepthModelState.CHECKING,
    val installedAt: Long = 0L,
    val homeLauncher: HomeLauncher? = null
) {
    val launcherReport: LauncherReport?
        get() = homeLauncher?.let { launcher -> report?.launchers?.firstOrNull { it.packageName == launcher.packageName } }

    val isLauncherScoped: Boolean
        get() = homeLauncher?.let { framework?.scope?.contains(it.packageName) } == true

    val isScoped: Boolean
        get() = framework?.scope?.contains(SYSTEMUI) == true

    val isHealthy: Boolean
        get() = framework != null && isScoped && report?.isHealthy == true
}

private const val SYSTEMUI = "com.android.systemui"
