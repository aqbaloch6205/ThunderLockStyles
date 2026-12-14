package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.StatusRepository

class RestartSystemUiUseCase(private val repository: StatusRepository) {
    suspend operator fun invoke(): Boolean = repository.restartSystemUi()
}
