package com.thunder.lockstyles.data.source

import com.thunder.lockstyles.domain.model.LyricsVersion

internal data class OnlineLyricsCandidate(
    val version: LyricsVersion,
    val gapSeconds: Double?
)
