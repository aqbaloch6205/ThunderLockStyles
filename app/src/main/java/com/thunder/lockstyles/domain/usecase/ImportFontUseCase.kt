package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.UserFont
import com.thunder.lockstyles.domain.repository.FontRepository

class ImportFontUseCase(private val repository: FontRepository) {
    suspend operator fun invoke(uri: String): UserFont? = repository.import(uri)
}
