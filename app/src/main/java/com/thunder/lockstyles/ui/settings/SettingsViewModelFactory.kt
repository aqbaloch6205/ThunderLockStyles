package com.thunder.lockstyles.ui.settings

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.thunder.lockstyles.di.AppContainer

fun settingsViewModelFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
    initializer {
        SettingsViewModel(
            observeSettings = container.observeSettings,
            setClockEnabled = container.setClockEnabled,
            setBurnInProtection = container.setBurnInProtection,
            setDynamicClock = container.setDynamicClock,
            setInstantReveal = container.setInstantReveal,
            setLyricsOnline = container.setLyricsOnline,
            observeNowPlayingLyrics = container.observeNowPlayingLyrics,
            setLyricsTuning = container.setLyricsTuning,
            searchLyricsVersions = container.searchLyricsVersions,
            pinLyricsVersion = container.pinLyricsVersion,
            observeLyricsNetwork = container.observeLyricsNetwork,
            allowLyricsNetwork = container.allowLyricsNetwork,
            stopLyricsNetwork = container.stopLyricsNetwork,
            setThemeMode = container.setThemeMode,
            setUiStyle = container.setUiStyle,
            observeWeather = container.observeWeather,
            saveWeatherSettings = container.saveWeatherSettings,
            refreshWeather = container.refreshWeather,
            setWeatherLocation = container.setWeatherLocation,
            searchCities = container.searchCities,
            setWeatherCity = container.setWeatherCity,
            observeDepthSettings = container.observeDepthSettings,
            observeDepthStatus = container.observeDepthStatus,
            retryDepth = container.retryDepth,
            setDepthEnabled = container.setDepthEnabled,
            setDepthOpacity = container.setDepthOpacity,
            setDepthWidgetsFront = container.setDepthWidgetsFront,
            setDepthCutout = container.setDepthCutout,
            observeDepthModelDownload = container.observeDepthModelDownload,
            startDepthModelDownload = container.startDepthModelDownload,
            pauseDepthModelDownload = container.pauseDepthModelDownload,
            observeOwnPresets = container.observeOwnPresets,
            observeFaces = container.observeFaces,
            composePresetPreviews = container.composePresetPreviews,
            exportPresetFile = container.exportPresets,
            readPresetFile = container.readPresetFile,
            importPresetFile = container.importPresets,
            closePresetFile = container.closePresetFile
        )
    }
}
