package com.thunder.lockstyles.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.thunder.lockstyles.domain.model.UiStyle
import com.thunder.lockstyles.ui.theme.Ink
import com.thunder.lockstyles.ui.theme.LocalUiStyle

@Composable
fun ScreenBackground(modifier: Modifier = Modifier) {
    if (LocalUiStyle.current == UiStyle.GLASS) {
        MeshBackground(modifier)
    } else {
        Box(modifier.background(Ink))
    }
}
