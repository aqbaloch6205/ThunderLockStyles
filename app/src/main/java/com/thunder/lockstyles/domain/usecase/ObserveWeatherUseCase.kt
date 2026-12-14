package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.WeatherState
import com.thunder.lockstyles.domain.repository.FaceDataRepository
import kotlinx.coroutines.flow.Flow

class ObserveWeatherUseCase(private val repository: FaceDataRepository) {
    operator fun invoke(): Flow<WeatherState> = repository.weather
}
