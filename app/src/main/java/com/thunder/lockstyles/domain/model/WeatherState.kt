package com.thunder.lockstyles.domain.model

data class WeatherState(
    val settings: WeatherSettings = WeatherSettings(),
    val snapshot: WeatherSnapshot? = null,
    val status: WeatherStatus = WeatherStatus.IDLE
)
