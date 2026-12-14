package com.drdisagree.xmorphclock.domain.usecase

import com.drdisagree.xmorphclock.domain.repository.DepthRepository
import com.drdisagree.xmorphclock.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first

class SetDepthWidgetsFrontUseCase(
    private val repository: DepthRepository,
    private val settings: SettingsRepository,
    private val updateComposition: UpdateCompositionUseCase
) {
    suspend operator fun invoke(front: Boolean) {
        repository.setWidgetsFront(front)
        if (settings.settings.first().composition.behindDepth != null) updateComposition { it.copy(behindDepth = null) }
    }
}
