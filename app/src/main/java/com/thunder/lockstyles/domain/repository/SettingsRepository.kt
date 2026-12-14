package com.thunder.lockstyles.domain.repository

import com.thunder.lockstyles.domain.model.ClockFace
import com.thunder.lockstyles.domain.model.ClockSettings
import com.thunder.lockstyles.domain.model.Composition
import com.thunder.lockstyles.domain.model.ThemeMode
import com.thunder.lockstyles.domain.model.UiStyle
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<ClockSettings>
    val isOnboardingDone: Boolean
    suspend fun setClockEnabled(enabled: Boolean)
    suspend fun applyFace(style: Int, face: ClockFace)
    suspend fun setComposition(composition: Composition)
    suspend fun setBurnInProtection(enabled: Boolean)
    suspend fun setDynamicClock(enabled: Boolean)
    suspend fun setInstantReveal(enabled: Boolean)
    suspend fun setLyricsOnline(enabled: Boolean)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setUiStyle(style: UiStyle)
    suspend fun setOnboardingDone(done: Boolean)
}
