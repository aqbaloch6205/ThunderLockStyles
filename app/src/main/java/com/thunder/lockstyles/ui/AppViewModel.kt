package com.thunder.lockstyles.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thunder.lockstyles.domain.model.ClockGeometry
import com.thunder.lockstyles.domain.model.FaceData
import com.thunder.lockstyles.domain.model.ThemeMode
import com.thunder.lockstyles.domain.model.UiStyle
import com.thunder.lockstyles.domain.usecase.ObserveDepthSettingsUseCase
import com.thunder.lockstyles.domain.usecase.ObserveDepthSubjectUseCase
import com.thunder.lockstyles.domain.usecase.ObserveFaceDataUseCase
import com.thunder.lockstyles.domain.usecase.ObserveHookReportUseCase
import com.thunder.lockstyles.domain.usecase.ObserveSampleFaceDataUseCase
import com.thunder.lockstyles.domain.usecase.ObserveSettingsUseCase
import com.thunder.lockstyles.domain.usecase.ObserveWallpaperUseCase
import com.thunder.lockstyles.domain.usecase.SyncAppliedFaceUseCase
import com.thunder.lockstyles.engine.render.BackdropCache
import com.thunder.lockstyles.ui.components.DepthLayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(
    observeWallpaper: ObserveWallpaperUseCase,
    observeHookReport: ObserveHookReportUseCase,
    observeSettings: ObserveSettingsUseCase,
    syncAppliedFace: SyncAppliedFaceUseCase,
    observeFaceData: ObserveFaceDataUseCase,
    observeSampleFaceData: ObserveSampleFaceDataUseCase,
    observeDepthSettings: ObserveDepthSettingsUseCase,
    observeDepthSubject: ObserveDepthSubjectUseCase
) : ViewModel() {

    init {
        viewModelScope.launch { syncAppliedFace() }
    }

    val themeMode: StateFlow<ThemeMode> = observeSettings()
        .map { it.themeMode }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    val uiStyle: StateFlow<UiStyle> = observeSettings()
        .map { it.uiStyle }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiStyle.EXPRESSIVE)


    val wallpaper: StateFlow<ImageBitmap?> = observeWallpaper()
        .map { bitmap -> bitmap?.also(BackdropCache::prepare)?.asImageBitmap() }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val depth: StateFlow<DepthLayer?> = combine(observeDepthSettings(), observeDepthSubject()) { settings, subject ->
        if (settings.enabled && subject != null) DepthLayer(subject, settings.opacity, settings.widgetsFront) else null
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val faceData: StateFlow<FaceData> = observeFaceData()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), FaceData())

    val sampleFaceData: StateFlow<FaceData> = observeSampleFaceData()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), FaceData())

    val geometry: StateFlow<ClockGeometry?> = observeHookReport()
        .map { report ->
            val large = report?.largeFrame ?: return@map null
            ClockGeometry(large, report.smallFrame ?: large, report.screenAspect ?: return@map null)
        }
        .filterNotNull()
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

private const val STOP_TIMEOUT = 5_000L
