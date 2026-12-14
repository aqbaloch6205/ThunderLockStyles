package com.thunder.lockstyles.domain.usecase

import com.thunder.lockstyles.domain.model.CityMatch
import com.thunder.lockstyles.domain.repository.FaceDataRepository

class SearchCitiesUseCase(private val repository: FaceDataRepository) {
    suspend operator fun invoke(query: String): List<CityMatch> = repository.searchCities(query)
}
