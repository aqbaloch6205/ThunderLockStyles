package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.ModelDownload
import com.thunder.lockstyles.domain.repository.DepthRepository
import kotlinx.coroutines.flow.Flow

class ObserveDepthModelDownloadUseCase(private val repository: DepthRepository) {
    operator fun invoke(): Flow<ModelDownload> = repository.download
}
