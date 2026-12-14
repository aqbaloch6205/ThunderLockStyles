package com.thunder.lockstyles.domain.editor

import com.thunder.lockstyles.domain.model.ClockFace
import com.thunder.lockstyles.domain.model.FacePlacement
import com.thunder.lockstyles.domain.model.ItemState

data class GroupMember(
    val source: Int,
    val face: ClockFace,
    val large: FacePlacement,
    val small: FacePlacement,
    val aodLarge: FacePlacement? = null,
    val aodSmall: FacePlacement? = null,
    val hidden: Set<ItemState>
)
