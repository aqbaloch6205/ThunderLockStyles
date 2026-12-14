package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.SmartspacerRepository

class IsSmartspacerInstalledUseCase(private val repository: SmartspacerRepository) {
    operator fun invoke(): Boolean = repository.isInstalled()
}
