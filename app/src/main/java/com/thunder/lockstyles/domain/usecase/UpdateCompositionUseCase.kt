package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.Composition
import com.thunder.lockstyles.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first

class UpdateCompositionUseCase(
    private val settings: SettingsRepository,
    private val apply: ApplyCompositionUseCase
) {
    suspend operator fun invoke(clockStyle: Int? = null, transform: (Composition) -> Composition) {
        val current = settings.settings.first().composition
        apply(clockStyle = clockStyle, composition = transform(current))
    }
}
