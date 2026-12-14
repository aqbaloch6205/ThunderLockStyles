package com.thunder.lockstyles.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.thunder.lockstyles.di.AppContainer

fun appViewModelFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
    initializer { AppViewModel(container.observeWallpaper, container.observeHookReport, container.observeSettings, container.syncAppliedFace, container.observeFaceData, container.observeSampleFaceData, container.observeDepthSettings, container.observeDepthSubject) }
}
