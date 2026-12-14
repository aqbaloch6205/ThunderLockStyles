package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.SettingsRepository

class SetOnboardingDoneUseCase(private val repository: SettingsRepository) {
    suspend operator fun invoke(done: Boolean) = repository.setOnboardingDone(done)
}
