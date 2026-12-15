package com.thunder.lockstyles.domain.repository

import android.graphics.Bitmap
import android.net.Uri
import com.thunder.lockstyles.domain.model.WallpaperEntry
import com.thunder.lockstyles.domain.model.WallpaperScreen
import kotlinx.coroutines.flow.StateFlow

interface WallpaperLibraryRepository {
    val currentKey: StateFlow<String>
    val linkedKeys: StateFlow<Set<String>>
    /** The picture being applied, shown at once while the system wallpaper is still being set in the background. */
    val preview: StateFlow<Bitmap?>
    /** The wallpaper that is only being previewed (not set on the system yet), null when nothing is staged. */
    val staged: StateFlow<WallpaperEntry?>
    suspend fun entries(): List<WallpaperEntry>
    /** Shows a wallpaper in the previews only; the system wallpaper stays as it is until [commitStaged]. */
    suspend fun stage(entry: WallpaperEntry, dark: Boolean): Boolean
    /** Sets the previewed wallpaper on the system and returns it (null when nothing was staged). */
    suspend fun commitStaged(): WallpaperEntry?
    /** Drops the preview and brings back the real wallpaper. */
    fun discardStaged()
    suspend fun thumbnail(entry: WallpaperEntry, dark: Boolean, width: Int): Bitmap?
    /** Returns at once: the choice is shown right away and the system wallpaper is set in the background. */
    suspend fun setWallpaper(entry: WallpaperEntry, dark: Boolean): Boolean
    /** Decodes both the light and the dark picture of a wallpaper into the caches so a theme change is instant. */
    fun prefetch(entry: WallpaperEntry)
    /** Keeps a wallpaper that was set outside the app (key "id:...") as a Gallery picture, so a screen can bring it back. */
    suspend fun saveCurrent(): WallpaperEntry?
    /** Waits until the wallpaper that was asked for is set on the system. */
    suspend fun awaitApplied()
    /** Takes over what Thunder Styles says is on (a design set from Styles itself), so the key is its design and not "id:N". */
    suspend fun syncWithStyles()
    /** The system theme changed: the design applied last switches to its light / dark picture (like Styles' Auto light / dark). */
    suspend fun onNight(dark: Boolean)
    /** What the lock screen shows right now as a picture (null when it cannot be read). */
    suspend fun currentPicture(): Bitmap?
    /** Whether the wallpaper that was applied last was the dark picture (null when never applied from this app). */
    fun appliedDark(): Boolean?
    fun refreshKey(): String
    fun screenOf(key: String): WallpaperScreen?
    fun bind(key: String, screen: WallpaperScreen)
    suspend fun addPhoto(uri: Uri): WallpaperEntry?
    /** A screen handed over by Styles must not be bound to whichever wallpaper happens to be current. */
    fun suppressBinding()
    fun bindingSuppressed(): Boolean
}
