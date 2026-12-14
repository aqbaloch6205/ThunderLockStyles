package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.License
import com.thunder.lockstyles.domain.repository.LicenseRepository

class GetLicensesUseCase(private val repository: LicenseRepository) {
    suspend operator fun invoke(): List<License> = repository.licenses()
}
