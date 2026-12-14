package com.thunder.lockstyles.ui.editor

import com.thunder.lockstyles.domain.model.ClockFace
import com.thunder.lockstyles.domain.model.ItemBounds

data class TargetBounds(val id: String, val face: ClockFace, val bounds: ItemBounds, val maxBottom: Float)
