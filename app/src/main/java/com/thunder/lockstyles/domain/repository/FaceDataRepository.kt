package com.thunder.lockstyles.domain.repository

import com.thunder.lockstyles.domain.model.CityMatch
import com.thunder.lockstyles.domain.model.ClockFace
import com.thunder.lockstyles.domain.model.FaceData
import com.thunder.lockstyles.domain.model.WeatherSettings
import com.thunder.lockstyles.domain.model.WeatherState
import kotlinx.coroutines.flow.Flow

interface FaceDataRepository {
    val data: Flow<FaceData>
    val samples: Flow<FaceData>
    val weather: Flow<WeatherState>
    suspend fun saveWeatherSettings(settings: WeatherSettings)
    suspend fun refreshWeather()
    suspend fun setWeatherLocation(query: String?): Boolean
    suspend fun searchCities(query: String): List<CityMatch>
    suspend fun setWeatherCity(city: CityMatch)
    suspend fun prepare(face: ClockFace)
}
