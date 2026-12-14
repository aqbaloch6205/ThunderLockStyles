package com.thunder.lockstyles.domain.repository

import android.content.IntentSender
import android.graphics.Bitmap
import com.thunder.lockstyles.domain.model.AppWidgetOption
import com.thunder.lockstyles.domain.model.AppWidgetRef

interface AppWidgetRepository {
    suspend fun options(): List<AppWidgetOption>
    suspend fun preview(provider: String): Bitmap?
    suspend fun setup(ref: AppWidgetRef): IntentSender?
    suspend fun sync(keys: Set<String>, inUse: Boolean)
}
