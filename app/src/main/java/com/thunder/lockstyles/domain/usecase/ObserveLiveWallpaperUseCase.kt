package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.WallpaperRepository
import kotlinx.coroutines.flow.Flow

class ObserveLiveWallpaperUseCase(private val repository: WallpaperRepository) {
    operator fun invoke(): Flow<Boolean> = repository.isLive
}
