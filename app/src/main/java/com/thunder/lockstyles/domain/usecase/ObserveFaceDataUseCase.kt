package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.FaceData
import com.thunder.lockstyles.domain.repository.FaceDataRepository
import kotlinx.coroutines.flow.Flow

class ObserveFaceDataUseCase(private val repository: FaceDataRepository) {
    operator fun invoke(): Flow<FaceData> = repository.data
}
