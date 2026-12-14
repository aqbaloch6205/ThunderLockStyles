package com.thunder.lockstyles.ui.home

import com.thunder.lockstyles.domain.model.WallpaperEntry

data class WallpaperUi(
    val entries: List<WallpaperEntry> = emptyList(),
    val currentKey: String = "",
    val linkedKeys: Set<String> = emptySet(),
    /** The selected wallpaper is only previewed: Apply sets it. */
    val previewing: Boolean = false
)
