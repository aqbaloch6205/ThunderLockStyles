package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.HomeLauncher
import com.thunder.lockstyles.domain.repository.StatusRepository

class GetHomeLauncherUseCase(private val repository: StatusRepository) {
    operator fun invoke(): HomeLauncher? = repository.homeLauncher()
}
