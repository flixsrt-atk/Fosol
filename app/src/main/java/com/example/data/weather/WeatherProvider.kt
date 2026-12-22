package com.example.data.weather

const val MET_NORWAY_ATTRIBUTION = "Weather data from MET Norway"
const val MET_NORWAY_LICENSE_URL = "https://creativecommons.org/licenses/by/4.0/"

interface WeatherProvider {
    val attributionText: String
    suspend fun fetchForecast(
        latitude: Double,
        longitude: Double,
        locationLabel: String
    ): Result<WeatherReport>
}

class MetNorwayWeatherProvider(
    private val repository: WeatherRepository = WeatherRepository()
) : WeatherProvider {
    override val attributionText: String = MET_NORWAY_ATTRIBUTION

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
