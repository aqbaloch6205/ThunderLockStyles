package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.HookReport
import com.thunder.lockstyles.domain.repository.StatusRepository
import kotlinx.coroutines.flow.Flow

class ObserveHookReportUseCase(private val repository: StatusRepository) {
    operator fun invoke(): Flow<HookReport?> = repository.hookReport
}
