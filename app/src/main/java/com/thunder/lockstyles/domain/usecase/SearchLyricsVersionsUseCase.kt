package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.LyricsVersion
import com.thunder.lockstyles.domain.model.NowPlayingLyrics
import com.thunder.lockstyles.domain.repository.LyricsRepository

class SearchLyricsVersionsUseCase(private val repository: LyricsRepository) {
    suspend operator fun invoke(playing: NowPlayingLyrics): List<LyricsVersion>? = repository.versions(playing)
}
