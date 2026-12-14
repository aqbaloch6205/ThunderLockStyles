package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.DepthRepository

class SetDepthOpacityUseCase(private val repository: DepthRepository) {
    suspend operator fun invoke(opacity: Float) = repository.setOpacity(opacity)
}
