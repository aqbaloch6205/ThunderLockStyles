package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.NowPlayingLyrics
import com.thunder.lockstyles.domain.repository.LyricsRepository
import kotlinx.coroutines.flow.Flow

class ObserveNowPlayingLyricsUseCase(private val repository: LyricsRepository) {
    operator fun invoke(): Flow<NowPlayingLyrics?> = repository.nowPlaying
}
