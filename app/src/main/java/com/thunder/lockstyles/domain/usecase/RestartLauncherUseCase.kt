package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.StatusRepository

class RestartLauncherUseCase(private val repository: StatusRepository) {
    suspend operator fun invoke(packageName: String): Boolean = repository.restartLauncher(packageName)
}
