package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.ClockFace
import com.thunder.lockstyles.domain.repository.FaceRepository

class GetDefaultFaceUseCase(private val repository: FaceRepository) {
    suspend operator fun invoke(style: Int): ClockFace? = repository.defaultFace(style)
}
