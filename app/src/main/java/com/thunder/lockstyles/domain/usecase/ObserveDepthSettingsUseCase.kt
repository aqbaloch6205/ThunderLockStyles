package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.DepthSettings
import com.thunder.lockstyles.domain.repository.DepthRepository
import kotlinx.coroutines.flow.Flow

class ObserveDepthSettingsUseCase(private val repository: DepthRepository) {
    operator fun invoke(): Flow<DepthSettings> = repository.settings
}
