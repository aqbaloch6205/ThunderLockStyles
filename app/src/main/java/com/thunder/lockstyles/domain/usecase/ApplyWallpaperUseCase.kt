package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.WallpaperEntry
import com.thunder.lockstyles.domain.model.WallpaperScreen
import com.thunder.lockstyles.domain.repository.SettingsRepository
import com.thunder.lockstyles.domain.repository.WallpaperLibraryRepository
import kotlinx.coroutines.flow.first

/** Sets the wallpaper, then brings back the screen that was made on it (or binds the current screen to it). */
class ApplyWallpaperUseCase(
    private val library: WallpaperLibraryRepository,
    private val settings: SettingsRepository,
    private val applyComposition: ApplyCompositionUseCase
) {
    suspend operator fun invoke(entry: WallpaperEntry, dark: Boolean): Boolean {
        // returns at once (the pick is shown first); decoding and setting happen in the background
        if (!library.setWallpaper(entry, dark)) return false
        library.prefetch(entry)
        val linked = library.screenOf(entry.key)
        if (linked != null) {
            applyComposition(clockStyle = linked.style, composition = linked.composition)
        } else {
            val current = settings.settings.first()
            library.bind(entry.key, WallpaperScreen(current.faceStyle, current.composition))
        }
        return true
    }

    /**
     * Sets the wallpaper that was only previewed. The clock the person is working on stays as it is and is bound to
     * the new wallpaper (the screen that was made on a wallpaper is not brought back over their edits).
     */
    suspend fun commit(): Boolean {
        val entry = library.commitStaged() ?: return false
        library.prefetch(entry)
        val current = settings.settings.first()
        library.bind(entry.key, WallpaperScreen(current.faceStyle, current.composition))
        return true
    }
}
