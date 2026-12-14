package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.UserFont
import com.thunder.lockstyles.domain.repository.FontRepository
import kotlinx.coroutines.flow.Flow

class ObserveUserFontsUseCase(private val repository: FontRepository) {
    operator fun invoke(): Flow<List<UserFont>> = repository.fonts
}
