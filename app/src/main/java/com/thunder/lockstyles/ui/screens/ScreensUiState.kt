package com.thunder.lockstyles.ui.screens

import com.thunder.lockstyles.domain.model.ClockFace
import com.thunder.lockstyles.domain.model.SavedScreen

data class ScreenItem(val screen: SavedScreen, val face: ClockFace?)

data class ScreensUiState(
    val items: List<ScreenItem> = emptyList(),
    val activeId: Long = -1L,
    val loaded: Boolean = false,
    val currentKey: String = "",
    /** A screen that was just created: its card animates in. */
    val addedId: Long = -1L,
    /** A screen is being put on (clock, layout, wallpaper): a progress is shown and touches are held. */
    val busy: Boolean = false
)
