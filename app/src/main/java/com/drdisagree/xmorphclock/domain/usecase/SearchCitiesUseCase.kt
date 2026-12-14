package com.drdisagree.xmorphclock.domain.usecase

import com.drdisagree.xmorphclock.domain.model.CityMatch
import com.drdisagree.xmorphclock.domain.repository.FaceDataRepository

class SearchCitiesUseCase(private val repository: FaceDataRepository) {
    suspend operator fun invoke(query: String): List<CityMatch> = repository.searchCities(query)
}
