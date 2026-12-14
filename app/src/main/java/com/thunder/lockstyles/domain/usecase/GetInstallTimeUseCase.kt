package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.StatusRepository

class GetInstallTimeUseCase(private val repository: StatusRepository) {
    operator fun invoke(): Long = repository.installedAt()
}
