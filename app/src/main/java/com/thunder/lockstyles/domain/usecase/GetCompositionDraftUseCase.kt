package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.editor.FaceComposer
import com.thunder.lockstyles.domain.model.ComposedFaces
import com.thunder.lockstyles.domain.model.CompositionDraft
import com.thunder.lockstyles.domain.model.FaceKind
import com.thunder.lockstyles.domain.repository.FaceRepository
import com.thunder.lockstyles.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first

class GetCompositionDraftUseCase(
    private val settings: SettingsRepository,
    private val faces: FaceRepository
) {
    suspend operator fun invoke(): CompositionDraft? {
        val current = settings.settings.first()
        val clock = faces.face(current.faceStyle) ?: faces.faces(FaceKind.CLOCK).first().firstOrNull() ?: return null
        val widgets = current.composition.widgetStyles.mapNotNull { style -> faces.face(style)?.let { style to it.face } }.toMap()
        val composition = current.composition.retain(widgets.keys)
        val parts = ComposedFaces(clock.face, widgets, composition)
        val defaults = ComposedFaces(
            clock = faces.defaultFace(clock.style) ?: clock.face,
            widgets = widgets.mapValues { (style, face) -> faces.defaultFace(style) ?: face },
            composition = composition
        )
        return CompositionDraft(clock.style, parts, FaceComposer.compose(parts), FaceComposer.compose(defaults))
    }
}
