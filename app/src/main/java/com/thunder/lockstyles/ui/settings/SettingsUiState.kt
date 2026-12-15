package com.thunder.lockstyles.ui.settings

import com.thunder.lockstyles.domain.model.ClockFace
import com.thunder.lockstyles.domain.model.DepthSettings
import com.thunder.lockstyles.domain.model.DepthStatus
import com.thunder.lockstyles.domain.model.ModelDownload
import com.thunder.lockstyles.domain.model.FacePreset
import com.thunder.lockstyles.domain.model.NowPlayingLyrics
import com.thunder.lockstyles.domain.model.ThemeMode
import com.thunder.lockstyles.domain.model.UiStyle
import com.thunder.lockstyles.domain.model.WeatherState

data class SettingsUiState(
    val clockEnabled: Boolean = true,
    val burnInProtection: Boolean = true,
    val dynamicClock: Boolean = true,
    val instantReveal: Boolean = true,
    val lyricsOnline: Boolean = true,
    val nowPlaying: NowPlayingLyrics? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val uiStyle: UiStyle = UiStyle.GLASS,
    val weather: WeatherState = WeatherState(),
    val locationNotFound: Boolean = false,
    val depth: DepthSettings = DepthSettings(),
    val depthStatus: DepthStatus = DepthStatus.OFF,
    val depthDownload: ModelDownload = ModelDownload(),
    val ownPresets: List<FacePreset> = emptyList(),
    val ownPreviews: Map<Int, ClockFace> = emptyMap(),
    val loaded: Boolean = false
)
