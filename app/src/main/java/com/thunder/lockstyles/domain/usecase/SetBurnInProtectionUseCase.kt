package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.SettingsRepository

class SetBurnInProtectionUseCase(private val repository: SettingsRepository) {
    suspend operator fun invoke(enabled: Boolean) = repository.setBurnInProtection(enabled)
}
