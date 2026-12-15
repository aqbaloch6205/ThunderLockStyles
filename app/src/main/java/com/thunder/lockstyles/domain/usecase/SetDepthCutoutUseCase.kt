package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.CutoutSettings
import com.thunder.lockstyles.domain.repository.DepthRepository

class SetDepthCutoutUseCase(private val repository: DepthRepository) {
    suspend operator fun invoke(cutout: CutoutSettings) = repository.setCutout(cutout)
}
