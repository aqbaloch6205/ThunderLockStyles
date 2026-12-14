package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.LyricsRepository

class StopLyricsNetworkUseCase(private val repository: LyricsRepository) {
    suspend operator fun invoke() = repository.stopNetwork()
}
