package com.example.data.weather

import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.model.GrowthStage

object WeatherRiskScorer {
    /**
     * Scores disease-spread and spray risk for a specific farm using live weather metrics plus
     * farm crop type, growth stage sensitivity, recent severe disease history, and active plans.
     */
    fun scoreFarmRisk(
        report: WeatherReport,
        farm: FarmRecord?,
        recentSevereCount: Int = 0,
        openPlansCount: Int = 0
    ): Pair<WeatherRiskLevel, Boolean> {
        val (baseRisk, spraySuitable) = WeatherRepository.computeCropWeatherRisk(
            humidityPercent = report.humidityPercent,
            precipitationMm = report.precipitationMm,
            rainProbPercent = report.rainProbPercent,
            windSpeedKmh = report.windSpeedKmh
        )

        var points = when (baseRisk) {
            WeatherRiskLevel.HIGH -> 4
            WeatherRiskLevel.MODERATE -> 2
            WeatherRiskLevel.LOW -> 0
        }

        if (farm != null) {
            val crop = farm.cropEnum()
            val stage = farm.growthStageEnum()
            val humidOrRainy = report.humidityPercent >= 78 || report.rainProbPercent >= 50 || report.precipitationMm >= 2.0
            val coolFoggyBlightWindow = report.temperatureC in 12.0..24.0 && report.humidityPercent >= 80
            val blastConduciveWindow = report.temperatureC in 20.0..29.0 && report.humidityPercent >= 78

            if ((crop == CropType.POTATO || crop == CropType.VEGETABLES) && coolFoggyBlightWindow) {
                points += 2
            }
            if ((crop == CropType.RICE || crop == CropType.WHEAT) && blastConduciveWindow) {
                points += 2
            }
            if ((stage == GrowthStage.FLOWERING || stage == GrowthStage.FRUITING || stage == GrowthStage.SEEDLING) && humidOrRainy) {
                points += 1
            }
        }

        if (recentSevereCount > 0 && (report.humidityPercent >= 72 || report.rainProbPercent >= 40)) {
            points += 1
        }
        if (openPlansCount > 0 && report.precipitationMm >= 1.5) {
            points += 1
        }

        val finalRisk = when {
            points >= 4 -> WeatherRiskLevel.HIGH
            points >= 2 -> WeatherRiskLevel.MODERATE
            else -> WeatherRiskLevel.LOW
        }
        return finalRisk to spraySuitable
    }
}
