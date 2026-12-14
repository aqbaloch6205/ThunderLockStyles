package com.thunder.lockstyles.data.source

import com.thunder.lockstyles.domain.model.Lyrics

data class OnlineLyricsMatch(
    val lyrics: Lyrics,
    val exact: Boolean
)
