package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.FacePreset
import com.thunder.lockstyles.domain.repository.FaceRepository

class GetFaceUseCase(private val faces: FaceRepository) {
    suspend operator fun invoke(style: Int): FacePreset? = faces.face(style)
}
