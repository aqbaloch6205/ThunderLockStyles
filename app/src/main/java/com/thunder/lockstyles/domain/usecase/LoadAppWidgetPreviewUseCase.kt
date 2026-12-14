package com.thunder.lockstyles.domain.usecase

import android.graphics.Bitmap
import com.thunder.lockstyles.domain.repository.AppWidgetRepository

class LoadAppWidgetPreviewUseCase(private val repository: AppWidgetRepository) {
    suspend operator fun invoke(provider: String): Bitmap? = repository.preview(provider)
}
