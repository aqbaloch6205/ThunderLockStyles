package com.thunder.lockstyles.domain.model

data class CompositionDraft(
    val clockStyle: Int,
    val parts: ComposedFaces,
    val face: ClockFace,
    val default: ClockFace
)
