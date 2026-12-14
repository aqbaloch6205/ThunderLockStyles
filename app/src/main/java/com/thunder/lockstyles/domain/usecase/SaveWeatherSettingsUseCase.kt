package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.WeatherSettings
import com.thunder.lockstyles.domain.repository.FaceDataRepository

class SaveWeatherSettingsUseCase(private val repository: FaceDataRepository) {
    suspend operator fun invoke(settings: WeatherSettings) = repository.saveWeatherSettings(settings)
}
