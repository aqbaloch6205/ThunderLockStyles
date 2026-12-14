package com.drdisagree.xmorphclock.domain.usecase

import com.drdisagree.xmorphclock.domain.model.HomeLauncher
import com.drdisagree.xmorphclock.domain.repository.StatusRepository

class GetHomeLauncherUseCase(private val repository: StatusRepository) {
    operator fun invoke(): HomeLauncher? = repository.homeLauncher()
}
