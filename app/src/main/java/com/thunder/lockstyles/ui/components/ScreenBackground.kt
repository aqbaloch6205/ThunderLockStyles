package com.thunder.lockstyles.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.thunder.lockstyles.ui.theme.Ink

/** One plain page colour (ColorOS style). The mesh gradient is no longer used; glass controls still blur what is behind them. */
@Composable
fun ScreenBackground(modifier: Modifier = Modifier) {
    Box(modifier.background(Ink))
}
