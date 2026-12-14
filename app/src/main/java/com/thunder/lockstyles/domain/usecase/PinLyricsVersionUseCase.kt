package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.LyricsVersion
import com.thunder.lockstyles.domain.model.NowPlayingLyrics
import com.thunder.lockstyles.domain.repository.LyricsRepository

class PinLyricsVersionUseCase(private val repository: LyricsRepository) {
    suspend operator fun invoke(playing: NowPlayingLyrics, version: LyricsVersion?) = repository.pin(playing, version)
}
