package com.thunder.lockstyles.domain.model

data class ClockSettings(
    val clockEnabled: Boolean,
    val faceStyle: Int,
    val burnInProtection: Boolean,
    val dynamicClock: Boolean = true,
    val instantReveal: Boolean = true,
    val lyricsOnline: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val uiStyle: UiStyle = UiStyle.GLASS,
    val composition: Composition = Composition()
)
