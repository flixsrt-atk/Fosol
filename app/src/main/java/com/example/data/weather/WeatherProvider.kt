package com.example.data.weather

const val OPEN_METEO_ATTRIBUTION = "Weather data by Open-Meteo.com"

interface WeatherProvider {
    val attributionText: String
    suspend fun fetchForecast(
        latitude: Double,
        longitude: Double,
        locationLabel: String
    ): Result<WeatherReport>
}

class OpenMeteoWeatherProvider(
    private val repository: WeatherRepository = WeatherRepository()
) : WeatherProvider {
    override val attributionText: String = OPEN_METEO_ATTRIBUTION

    override suspend fun fetchForecast(
        latitude: Double,
        longitude: Double,
        locationLabel: String
    ): Result<WeatherReport> = repository.fetchLiveWeather(
        latitude = latitude,
        longitude = longitude,
        locationLabel = locationLabel
    )
}
