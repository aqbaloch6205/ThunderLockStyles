package com.thunder.lockstyles.ui.editor

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.thunder.lockstyles.di.AppContainer

fun editorViewModelFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
    initializer { EditorViewModel(container.getCompositionDraft, container.saveComposition, container.importImage, container.importFont, container.observeUserFonts, container.groupItems, container.ungroupItem, container.removeFromGroup, container.setUpAppWidget, container.observeDepthSettings, container.observeDepthStatus, container.setDepthEnabled, container.setDepthOpacity, container.setDepthCutout, container.retryDepth) }
}
