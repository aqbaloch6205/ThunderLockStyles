package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.ThemeMode
import com.thunder.lockstyles.domain.repository.SettingsRepository

class SetThemeModeUseCase(private val repository: SettingsRepository) {
    suspend operator fun invoke(mode: ThemeMode) = repository.setThemeMode(mode)
}
