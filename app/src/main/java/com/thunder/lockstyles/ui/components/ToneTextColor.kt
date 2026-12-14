package com.thunder.lockstyles.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.thunder.lockstyles.ui.theme.Negative
import com.thunder.lockstyles.ui.theme.OnInkMuted
import com.thunder.lockstyles.ui.theme.Warning

@Composable
fun toneTextColor(tone: StatusTone): Color = when (tone) {
    StatusTone.WARNING -> Warning
    StatusTone.ERROR -> Negative
    else -> OnInkMuted
}
