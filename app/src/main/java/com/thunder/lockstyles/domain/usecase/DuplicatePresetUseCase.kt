package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.FaceKind
import com.thunder.lockstyles.domain.model.FacePreset
import com.thunder.lockstyles.domain.repository.FaceRepository

class DuplicatePresetUseCase(
    private val faces: FaceRepository,
    private val snapshot: SnapshotWidgetsUseCase
) {
    suspend operator fun invoke(preset: FacePreset, name: String) {
        if (FaceKind.of(preset.style) != FaceKind.CLOCK) return
        val style = faces.createFace(FaceKind.CLOCK, preset.face.copy(name = name))
        preset.layout?.let { faces.saveLayout(style, snapshot(it)) }
    }
}
