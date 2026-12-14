package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.FacePreset

class DeletePresetUseCase(
    private val delete: DeleteFaceUseCase,
    private val prune: PruneOwnedFacesUseCase
) {
    suspend operator fun invoke(preset: FacePreset) {
        delete(preset.style, preset.face)
        prune()
    }
}
