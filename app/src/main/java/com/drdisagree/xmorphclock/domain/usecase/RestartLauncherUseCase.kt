package com.drdisagree.xmorphclock.domain.usecase

import com.drdisagree.xmorphclock.domain.repository.StatusRepository

class RestartLauncherUseCase(private val repository: StatusRepository) {
    suspend operator fun invoke(packageName: String): Boolean = repository.restartLauncher(packageName)
}
