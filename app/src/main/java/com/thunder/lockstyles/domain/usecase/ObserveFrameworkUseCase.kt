package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.FrameworkInfo
import com.thunder.lockstyles.domain.repository.StatusRepository
import kotlinx.coroutines.flow.Flow

class ObserveFrameworkUseCase(private val repository: StatusRepository) {
    operator fun invoke(): Flow<FrameworkInfo?> = repository.framework
}
