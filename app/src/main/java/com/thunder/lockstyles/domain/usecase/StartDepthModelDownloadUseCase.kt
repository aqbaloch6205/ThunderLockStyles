package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.DepthRepository

/** Starts the model download, or continues it from the byte it stopped at. */
class StartDepthModelDownloadUseCase(private val repository: DepthRepository) {
    operator fun invoke() = repository.startModelDownload()
}
