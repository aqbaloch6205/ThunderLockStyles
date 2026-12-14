package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.WallpaperScreen
import com.thunder.lockstyles.domain.repository.SettingsRepository
import com.thunder.lockstyles.domain.repository.WallpaperLibraryRepository
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Keeps the screen that is on the lock screen bound to the wallpaper that is current, so new screens are made on it. */
class BindScreenToWallpaperUseCase(
    private val settings: SettingsRepository,
    private val library: WallpaperLibraryRepository
) {
    suspend operator fun invoke() {
        settings.settings
            .map { WallpaperScreen(it.faceStyle, it.composition) }
            .distinctUntilChanged()
            .collect { screen -> if (!library.bindingSuppressed()) library.bind(library.refreshKey(), screen) }
    }
}
