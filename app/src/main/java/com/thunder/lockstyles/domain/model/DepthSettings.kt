package com.thunder.lockstyles.domain.model

data class DepthSettings(
    val enabled: Boolean = false,
    val opacity: Float = 1f,
    val widgetsFront: Boolean = true,
    val cutout: CutoutSettings = CutoutSettings()
)
