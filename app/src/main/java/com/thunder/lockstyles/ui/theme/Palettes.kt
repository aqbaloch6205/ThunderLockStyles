package com.thunder.lockstyles.ui.theme

import androidx.compose.ui.graphics.Color

// ColorOS-like flat surfaces: one plain page colour, solid white / dark cards, a single blue accent, no gradients.
// `container` / `containerHigh` / `tabContainer` stay translucent because the glass controls tint with them.
private val LightInk = Color(0xFFF7F7F7)
private val DarkInk = Color(0xFF000000)

val LightPalette = Palette(
    isDark = false,
    ink = LightInk,
    onInk = Color(0xFF000000),
    onInkMuted = Color(0x99000000),
    onInkFaint = Color(0x4D000000),
    container = Color.White.copy(alpha = 0.5f),
    containerHigh = Color.Black.copy(alpha = 0.72f),
    hairline = Color(0x14000000),
    accent = Color(0xFF3A7DFF),
    flat = Color(0xFFFFFFFF),
    tabContainer = Color(0xFFFAFAFA).copy(alpha = 0.4f),
    toggleTrack = Color(0xFF787878).copy(alpha = 0.2f),
    toggleOn = Color(0xFF34C759),
    mesh = List(4) { LightInk }
)

val DarkPalette = Palette(
    isDark = true,
    ink = DarkInk,
    onInk = Color(0xFFF2F2F7),
    onInkMuted = Color(0x99EBEBF5),
    onInkFaint = Color(0x4DEBEBF5),
    container = Color.White.copy(alpha = 0.1f),
    containerHigh = Color.Black.copy(alpha = 0.32f),
    hairline = Color(0x1FFFFFFF),
    accent = Color(0xFF4C8DFF),
    flat = Color(0xFF1C1C1E),
    tabContainer = Color(0xFF121212).copy(alpha = 0.4f),
    toggleTrack = Color(0xFF787880).copy(alpha = 0.36f),
    toggleOn = Color(0xFF30D158),
    mesh = List(4) { DarkInk }
)
