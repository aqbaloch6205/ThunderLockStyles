package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.FaceDataRepository

class SetWeatherLocationUseCase(private val repository: FaceDataRepository) {
    suspend operator fun invoke(query: String?): Boolean = repository.setWeatherLocation(query)
}
