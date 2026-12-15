package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.DepthRepository

class PauseDepthModelDownloadUseCase(private val repository: DepthRepository) {
    operator fun invoke() = repository.pauseModelDownload()
}
