package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.SettingsRepository

class SetDynamicClockUseCase(private val repository: SettingsRepository) {
    suspend operator fun invoke(enabled: Boolean) = repository.setDynamicClock(enabled)
}
