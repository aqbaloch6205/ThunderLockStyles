package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.repository.FaceDataRepository

class RefreshWeatherUseCase(private val repository: FaceDataRepository) {
    suspend operator fun invoke() = repository.refreshWeather()
}
