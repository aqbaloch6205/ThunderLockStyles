package com.thunder.lockstyles.ui.editor

import com.thunder.lockstyles.domain.model.ClockFace
import com.thunder.lockstyles.domain.model.CompositionDraft

internal data class EditorSnapshot(
    val face: ClockFace,
    val draft: CompositionDraft?
)
