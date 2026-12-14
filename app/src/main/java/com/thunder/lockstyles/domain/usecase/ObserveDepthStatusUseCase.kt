package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.DepthStatus
import com.thunder.lockstyles.domain.repository.DepthRepository
import kotlinx.coroutines.flow.Flow

class ObserveDepthStatusUseCase(private val repository: DepthRepository) {
    operator fun invoke(): Flow<DepthStatus> = repository.status
}
