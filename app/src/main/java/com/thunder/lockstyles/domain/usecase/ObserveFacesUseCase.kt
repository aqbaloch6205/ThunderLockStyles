package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.FaceKind
import com.thunder.lockstyles.domain.model.FacePreset
import com.thunder.lockstyles.domain.repository.FaceRepository
import kotlinx.coroutines.flow.Flow

class ObserveFacesUseCase(private val repository: FaceRepository) {
    operator fun invoke(kind: FaceKind = FaceKind.CLOCK): Flow<List<FacePreset>> = repository.faces(kind)
}
