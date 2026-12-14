package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.editor.CustomFaces
import com.thunder.lockstyles.domain.model.FaceKind
import com.thunder.lockstyles.domain.repository.FaceRepository
import com.thunder.lockstyles.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first

class PruneOwnedFacesUseCase(
    private val settings: SettingsRepository,
    private val faces: FaceRepository,
    private val delete: DeleteFaceUseCase
) {
    suspend operator fun invoke() {
        val used = settings.settings.first().composition.widgetStyles.toHashSet()
        faces.faces(FaceKind.CLOCK).first()
            .filter { FaceKind.CLOCK.isMine(it.style) }
            .forEach { preset -> preset.layout?.let { used += it.widgetStyles } }
        listOf(FaceKind.WEATHER, FaceKind.WIDGET).forEach { kind ->
            faces.faces(kind).first()
                .filter { kind.isMine(it.style) && CustomFaces.isPrivate(it.face) && it.style !in used }
                .forEach { delete(it.style, it.face) }
        }
    }
}
