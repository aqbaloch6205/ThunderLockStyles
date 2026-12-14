package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.ClockFace
import com.thunder.lockstyles.domain.model.Composition
import com.thunder.lockstyles.domain.model.FaceKind
import com.thunder.lockstyles.domain.repository.FaceRepository

class CreateFaceUseCase(private val faces: FaceRepository) {
    suspend operator fun invoke(kind: FaceKind, face: ClockFace, layout: Composition? = null): Int {
        val style = faces.createFace(kind, face)
        if (layout != null) faces.saveLayout(style, layout)
        return style
    }
}
