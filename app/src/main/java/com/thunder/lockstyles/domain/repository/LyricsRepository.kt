package com.thunder.lockstyles.domain.repository

import com.thunder.lockstyles.domain.model.LyricsTuning
import com.thunder.lockstyles.domain.model.LyricsVersion
import com.thunder.lockstyles.domain.model.NowPlayingLyrics
import kotlinx.coroutines.flow.Flow

interface LyricsRepository {
    val nowPlaying: Flow<NowPlayingLyrics?>
    suspend fun setTuning(key: String, tuning: LyricsTuning)
    suspend fun versions(playing: NowPlayingLyrics): List<LyricsVersion>?
    suspend fun pin(playing: NowPlayingLyrics, version: LyricsVersion?)
    val networkAllowed: Flow<Boolean>
    suspend fun allowNetwork(): Boolean
    suspend fun stopNetwork()
}
