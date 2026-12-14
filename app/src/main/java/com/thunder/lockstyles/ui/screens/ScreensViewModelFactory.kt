package com.thunder.lockstyles.ui.screens

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.thunder.lockstyles.di.AppContainer

fun screensViewModelFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
    initializer {
        ScreensViewModel(
            repository = container.savedScreens,
            bridge = container.screenBridge,
            wallpapers = container.wallpaperLibrary,
            pendingEdit = container.pendingEdit
        )
    }
}
