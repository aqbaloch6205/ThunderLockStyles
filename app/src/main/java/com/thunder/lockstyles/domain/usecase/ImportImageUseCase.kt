package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.FaceImage
import com.thunder.lockstyles.domain.repository.ImageRepository

class ImportImageUseCase(private val repository: ImageRepository) {
    suspend operator fun invoke(uri: String): FaceImage? = repository.import(uri)
}
