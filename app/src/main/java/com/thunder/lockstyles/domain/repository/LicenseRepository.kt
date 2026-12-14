package com.thunder.lockstyles.domain.repository

import com.thunder.lockstyles.domain.model.License

interface LicenseRepository {
    suspend fun licenses(): List<License>
}
