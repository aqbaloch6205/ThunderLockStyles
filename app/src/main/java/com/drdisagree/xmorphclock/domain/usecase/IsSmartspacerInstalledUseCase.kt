package com.drdisagree.xmorphclock.domain.usecase

import com.drdisagree.xmorphclock.domain.repository.SmartspacerRepository

class IsSmartspacerInstalledUseCase(private val repository: SmartspacerRepository) {
    operator fun invoke(): Boolean = repository.isInstalled()
}
