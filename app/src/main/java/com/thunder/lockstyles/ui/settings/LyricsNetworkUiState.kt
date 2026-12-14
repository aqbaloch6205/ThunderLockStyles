package com.thunder.lockstyles.ui.settings

data class LyricsNetworkUiState(
    val allowed: Boolean = false,
    val status: LyricsNetworkStatus = LyricsNetworkStatus.IDLE
)
