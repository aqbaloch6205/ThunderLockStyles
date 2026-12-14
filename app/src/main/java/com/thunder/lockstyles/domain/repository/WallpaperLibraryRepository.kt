package com.thunder.lockstyles.domain.repository

import android.graphics.Bitmap
import android.net.Uri
import com.thunder.lockstyles.domain.model.WallpaperEntry
import com.thunder.lockstyles.domain.model.WallpaperScreen
import kotlinx.coroutines.flow.StateFlow

interface WallpaperLibraryRepository {
    val currentKey: StateFlow<String>
    val linkedKeys: StateFlow<Set<String>>
    suspend fun entries(): List<WallpaperEntry>
    suspend fun thumbnail(entry: WallpaperEntry, dark: Boolean, width: Int): Bitmap?
    suspend fun setWallpaper(entry: WallpaperEntry, dark: Boolean): Boolean
    fun refreshKey(): String
    fun screenOf(key: String): WallpaperScreen?
    fun bind(key: String, screen: WallpaperScreen)
    suspend fun addPhoto(uri: Uri): WallpaperEntry?
    /** A screen handed over by Styles must not be bound to whichever wallpaper happens to be current. */
    fun suppressBinding()
    fun bindingSuppressed(): Boolean
}
