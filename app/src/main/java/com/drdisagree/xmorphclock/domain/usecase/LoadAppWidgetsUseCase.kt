package com.drdisagree.xmorphclock.domain.usecase

import com.drdisagree.xmorphclock.domain.model.AppWidgetOption
import com.drdisagree.xmorphclock.domain.repository.AppWidgetRepository

class LoadAppWidgetsUseCase(private val repository: AppWidgetRepository) {
    suspend operator fun invoke(): List<AppWidgetOption> = repository.options()
}
