package com.thunder.lockstyles.ui.home

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.thunder.lockstyles.di.AppContainer

fun homeViewModelFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
    initializer {
        HomeViewModel(
            observeFaces = container.observeFaces,
            observeSettings = container.observeSettings,
            observeModuleStatus = container.observeModuleStatus,
            observeLiveWallpaper = container.observeLiveWallpaper,
            observeAppliedFace = container.observeAppliedFace,
            composePresetPreviews = container.composePresetPreviews,
            updateComposition = container.updateComposition,
            createFace = container.createFace,
            deletePreset = container.deletePreset,
            duplicatePreset = container.duplicatePreset,
            importImage = container.importImage,
            applyClockPreset = container.applyClockPreset,
            saveStylePreset = container.saveStylePreset,
            updateStylePreset = container.updateStylePreset,
            observeStyleStatus = container.observeStyleStatus,
            loadAppWidgets = container.loadAppWidgets,
            isSmartspacerInstalled = container.isSmartspacerInstalled,
            setUpAppWidget = container.setUpAppWidget,
            loadAppWidgetPreview = container.loadAppWidgetPreview,
            wallpaperLibrary = container.wallpaperLibrary,
            applyWallpaper = container.applyWallpaper,
            pendingEdit = container.pendingEdit,
            screenLibrary = container.screenLibrary,
            observeDepthSettings = container.observeDepthSettings,
            observeDepthStatus = container.observeDepthStatus,
            observeDepthModelDownload = container.observeDepthModelDownload,
            setDepthEnabled = container.setDepthEnabled,
            setDepthOpacity = container.setDepthOpacity,
            setDepthCutout = container.setDepthCutout,
            retryDepth = container.retryDepth,
            startDepthModelDownload = container.startDepthModelDownload,
            pauseDepthModelDownload = container.pauseDepthModelDownload
        )
    }
}
