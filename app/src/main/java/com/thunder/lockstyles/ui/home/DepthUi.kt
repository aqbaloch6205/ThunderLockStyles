package com.thunder.lockstyles.ui.home

import com.thunder.lockstyles.domain.model.CutoutSettings
import com.thunder.lockstyles.domain.model.DepthSettings
import com.thunder.lockstyles.domain.model.DepthStatus
import com.thunder.lockstyles.domain.model.ModelDownload

/** What the Depth tab shows: the settings, what the effect is doing, and the state of the subject model download. */
data class DepthUi(
    val settings: DepthSettings = DepthSettings(),
    val status: DepthStatus = DepthStatus.OFF,
    val download: ModelDownload = ModelDownload()
)

class DepthActions(
    val onEnabledChange: (Boolean) -> Unit,
    val onOpacityChange: (Float) -> Unit,
    val onCutoutChange: (CutoutSettings) -> Unit,
    val onRetry: () -> Unit,
    val onDownload: () -> Unit,
    val onPause: () -> Unit
)
