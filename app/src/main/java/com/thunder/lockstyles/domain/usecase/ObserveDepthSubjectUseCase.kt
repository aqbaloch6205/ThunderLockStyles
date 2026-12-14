package com.thunder.lockstyles.domain.usecase

import android.graphics.Bitmap
import com.thunder.lockstyles.domain.repository.DepthRepository
import kotlinx.coroutines.flow.Flow

class ObserveDepthSubjectUseCase(private val repository: DepthRepository) {
    operator fun invoke(): Flow<Bitmap?> = repository.subject
}
