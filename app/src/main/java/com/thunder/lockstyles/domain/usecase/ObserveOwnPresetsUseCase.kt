package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.FaceKind
import com.thunder.lockstyles.domain.model.FacePreset
import com.thunder.lockstyles.domain.repository.FaceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ObserveOwnPresetsUseCase(private val repository: FaceRepository) {
    operator fun invoke(): Flow<List<FacePreset>> =
        repository.faces(FaceKind.CLOCK).map { list -> list.filter { FaceKind.CLOCK.isMine(it.style) } }
}
