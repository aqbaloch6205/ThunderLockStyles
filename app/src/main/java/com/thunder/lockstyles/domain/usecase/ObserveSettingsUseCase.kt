package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.ClockSettings
import com.thunder.lockstyles.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

class ObserveSettingsUseCase(private val repository: SettingsRepository) {
    operator fun invoke(): Flow<ClockSettings> = repository.settings
}
