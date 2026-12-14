package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.UiStyle
import com.thunder.lockstyles.domain.repository.SettingsRepository

class SetUiStyleUseCase(private val repository: SettingsRepository) {
    suspend operator fun invoke(style: UiStyle) = repository.setUiStyle(style)
}
