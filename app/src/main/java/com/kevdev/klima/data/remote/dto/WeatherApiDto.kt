package com.kevdev.klima.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class WeatherApiResponse(
    val current: WeatherApiCurrent? = null,
    val forecast: WeatherApiForecast? = null,
    val error: WeatherApiError? = null,
)

@Serializable
internal data class WeatherApiError(
    val code: Int? = null,
    val message: String? = null,
)

@Serializable
internal data class WeatherApiCurrent(
    @SerialName("temp_c") val temperature: Double? = null,
    @SerialName("feelslike_c") val feelsLike: Double? = null,
    @SerialName("wind_kph") val windKph: Double? = null,
    @SerialName("precip_mm") val precipitationMm: Double? = null,
    val condition: WeatherApiCondition? = null,
)

@Serializable
internal data class WeatherApiCondition(
    val text: String? = null,
    val code: Int? = null,
)

@Serializable
internal data class WeatherApiForecast(
    @SerialName("forecastday") val days: List<WeatherApiDay> = emptyList(),
)

@Serializable
internal data class WeatherApiDay(
    val date: String? = null,
    val day: WeatherApiDaySummary? = null,
    val hour: List<WeatherApiHour> = emptyList(),
)

@Serializable
internal data class WeatherApiDaySummary(
    @SerialName("maxtemp_c") val maxC: Double? = null,
    @SerialName("mintemp_c") val minC: Double? = null,
    @SerialName("daily_chance_of_rain") val chanceOfRain: Int? = null,
    @SerialName("totalprecip_mm") val totalPrecipitationMm: Double? = null,
    val condition: WeatherApiCondition? = null,
)

@Serializable
internal data class WeatherApiHour(
    @SerialName("time_epoch") val timeEpoch: Long? = null,
    @SerialName("temp_c") val temperature: Double? = null,
    @SerialName("chance_of_rain") val chanceOfRain: Int? = null,
    val condition: WeatherApiCondition? = null,
)
