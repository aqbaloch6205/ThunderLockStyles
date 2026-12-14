package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.LyricsRepository
import kotlinx.coroutines.flow.Flow

class ObserveLyricsNetworkUseCase(private val repository: LyricsRepository) {
    operator fun invoke(): Flow<Boolean> = repository.networkAllowed
}
