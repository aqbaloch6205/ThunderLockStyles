package com.thunder.lockstyles.domain.repository

import android.graphics.Bitmap
import kotlinx.coroutines.flow.Flow

interface WallpaperRepository {
    val wallpaper: Flow<Bitmap?>
    val isLive: Flow<Boolean>

    /** The wallpaper as the app itself reads it (no lockscreen frame needed); what the preview shows until a frame arrives. */
    val roots: Flow<Bitmap>
    suspend fun onLockscreenFrame(scale: Float): Bitmap?
    suspend fun lastFrame(): Bitmap?
}
