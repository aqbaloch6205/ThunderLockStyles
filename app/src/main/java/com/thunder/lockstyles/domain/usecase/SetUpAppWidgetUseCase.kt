package com.thunder.lockstyles.domain.usecase

import android.content.IntentSender
import com.thunder.lockstyles.domain.model.AppWidgetRef
import com.thunder.lockstyles.domain.repository.AppWidgetRepository

class SetUpAppWidgetUseCase(private val repository: AppWidgetRepository) {
    suspend operator fun invoke(ref: AppWidgetRef): IntentSender? = repository.setup(ref)
}
