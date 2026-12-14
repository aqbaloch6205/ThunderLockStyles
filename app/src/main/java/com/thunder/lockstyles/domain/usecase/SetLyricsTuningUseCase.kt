package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.LyricsTuning
import com.thunder.lockstyles.domain.repository.LyricsRepository

class SetLyricsTuningUseCase(private val repository: LyricsRepository) {
    suspend operator fun invoke(key: String, tuning: LyricsTuning) = repository.setTuning(key, tuning)
}
