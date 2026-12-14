package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.DepthRepository

class RetryDepthUseCase(private val repository: DepthRepository) {
    suspend operator fun invoke() = repository.retry()
}
