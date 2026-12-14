package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.StatusRepository

class RequestHookReportUseCase(private val repository: StatusRepository) {
    operator fun invoke() = repository.requestHookReport()
}
