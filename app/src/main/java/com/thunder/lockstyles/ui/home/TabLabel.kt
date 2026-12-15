package com.thunder.lockstyles.ui.home

import com.thunder.lockstyles.R

fun tabLabel(tab: FaceTab): Int = when (tab) {
    FaceTab.CLOCK -> R.string.kind_clock
    FaceTab.WIDGETS -> R.string.kind_widgets
    FaceTab.WALLPAPERS -> R.string.kind_wallpapers
    FaceTab.DEPTH -> R.string.kind_depth
}
