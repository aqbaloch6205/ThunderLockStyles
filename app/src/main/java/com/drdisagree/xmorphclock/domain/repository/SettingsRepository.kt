package com.drdisagree.xmorphclock.domain.repository

import com.drdisagree.xmorphclock.domain.model.ClockFace
import com.drdisagree.xmorphclock.domain.model.ClockSettings
import com.drdisagree.xmorphclock.domain.model.Composition
import com.drdisagree.xmorphclock.domain.model.ThemeMode
import com.drdisagree.xmorphclock.domain.model.UiStyle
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
