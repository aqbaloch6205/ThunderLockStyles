package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.DepthRepository

class SetDepthEnabledUseCase(private val repository: DepthRepository) {
    suspend operator fun invoke(enabled: Boolean) = repository.setEnabled(enabled)
}
