package com.drdisagree.xmorphclock.domain.usecase

import android.graphics.Bitmap
import com.drdisagree.xmorphclock.domain.repository.AppWidgetRepository

class LoadAppWidgetPreviewUseCase(private val repository: AppWidgetRepository) {
    suspend operator fun invoke(provider: String): Bitmap? = repository.preview(provider)
}
