package com.drdisagree.xmorphclock.domain.usecase

import android.content.IntentSender
import com.drdisagree.xmorphclock.domain.model.AppWidgetRef
import com.drdisagree.xmorphclock.domain.repository.AppWidgetRepository

class SetUpAppWidgetUseCase(private val repository: AppWidgetRepository) {
    suspend operator fun invoke(ref: AppWidgetRef): IntentSender? = repository.setup(ref)
}
