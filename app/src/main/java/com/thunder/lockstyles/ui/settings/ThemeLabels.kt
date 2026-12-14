package com.thunder.lockstyles.ui.settings

import com.thunder.lockstyles.R
import com.thunder.lockstyles.domain.model.ThemeMode

internal fun themeLabel(mode: ThemeMode): Int = when (mode) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}
