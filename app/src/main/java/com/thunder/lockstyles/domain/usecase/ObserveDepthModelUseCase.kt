package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.DepthModelState
import com.thunder.lockstyles.domain.repository.DepthRepository
import kotlinx.coroutines.flow.Flow

class ObserveDepthModelUseCase(private val repository: DepthRepository) {
    operator fun invoke(): Flow<DepthModelState> = repository.modelState
}
