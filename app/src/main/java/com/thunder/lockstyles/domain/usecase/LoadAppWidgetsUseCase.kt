package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.AppWidgetOption
import com.thunder.lockstyles.domain.repository.AppWidgetRepository

class LoadAppWidgetsUseCase(private val repository: AppWidgetRepository) {
    suspend operator fun invoke(): List<AppWidgetOption> = repository.options()
}
