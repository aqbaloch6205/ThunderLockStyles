package com.thunder.lockstyles.ui.settings

import com.thunder.lockstyles.domain.model.LyricsVersion
import com.thunder.lockstyles.domain.model.NowPlayingLyrics

data class LyricsVersionsUiState(
    val playing: NowPlayingLyrics,
    val loading: Boolean = true,
    val versions: List<LyricsVersion> = emptyList(),
    val failed: Boolean = false
)
