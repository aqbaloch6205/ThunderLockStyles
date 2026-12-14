package com.thunder.lockstyles.domain.model

/**
 * A lock screen kept on the Screens page: the screen JSON (the shape ScreenBridge exports and applies) and the key of
 * the wallpaper it was made on.
 */
data class SavedScreen(val id: Long, val json: String, val wallKey: String)
