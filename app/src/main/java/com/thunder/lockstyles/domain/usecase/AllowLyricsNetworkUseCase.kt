package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.LyricsRepository

class AllowLyricsNetworkUseCase(private val repository: LyricsRepository) {
    suspend operator fun invoke(): Boolean = repository.allowNetwork()
}
