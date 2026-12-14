package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.CityMatch
import com.thunder.lockstyles.domain.repository.FaceDataRepository

class SetWeatherCityUseCase(private val repository: FaceDataRepository) {
    suspend operator fun invoke(city: CityMatch) = repository.setWeatherCity(city)
}
