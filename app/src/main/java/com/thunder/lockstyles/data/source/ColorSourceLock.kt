package com.thunder.lockstyles.data.source

import android.content.Context
import androidx.core.content.edit
import org.json.JSONObject

/**
 * Makes the system's Material You colours "preset" (they keep the colours they have now) instead of "from the wallpaper".
 * A wallpaper change then no longer rebuilds the theme overlays, which is what reloaded the apps and the launcher on
 * every apply. It is done once (root); to get wallpaper colours back, pick "Wallpaper colours" in Wallpaper & style.
 */
object ColorSourceLock {

    private const val SETTING = "theme_customization_overlay_packages"
    private const val SOURCE = "android.theme.customization.color_source"
    private const val PALETTE = "android.theme.customization.system_palette"
    private const val TIMESTAMP = "_applied_timestamp"
    private const val PRESET = "preset"
    private const val FALLBACK_PALETTE = "3A7DFF"
    private const val PREFS = "color_source_lock"
    private const val DONE = "done"

    suspend fun lockOnce(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(DONE, false)) return
        if (lock()) prefs.edit { putBoolean(DONE, true) }
    }

    private suspend fun lock(): Boolean {
        val raw = RootShell.read("settings get secure $SETTING") { it.readBytes().decodeToString() }?.trim().orEmpty()
        val json = runCatching { if (raw.isEmpty() || raw == "null") JSONObject() else JSONObject(raw) }.getOrNull() ?: return false
        if (json.optString(SOURCE) == PRESET) return true
        // the colours that are on now stay; only a missing palette gets a default
        if (!json.has(PALETTE)) json.put(PALETTE, FALLBACK_PALETTE)
        json.put(SOURCE, PRESET)
        json.put(TIMESTAMP, System.currentTimeMillis())
        val quoted = json.toString().replace("'", "'\\''")
        return RootShell.run("settings put secure $SETTING '$quoted'")
    }
}
