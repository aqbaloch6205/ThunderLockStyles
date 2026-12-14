package com.thunder.lockstyles.domain.usecase

import android.graphics.Bitmap
import com.thunder.lockstyles.domain.repository.WallpaperRepository
import kotlinx.coroutines.flow.Flow

class ObserveWallpaperUseCase(private val repository: WallpaperRepository) {
    operator fun invoke(): Flow<Bitmap?> = repository.wallpaper
}
