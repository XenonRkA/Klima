package com.kevdev.klima.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class MetNorwayResponse(
    val properties: MetNorwayProperties? = null,
)

@Serializable
internal data class MetNorwayProperties(
    val timeseries: List<MetNorwayEntry> = emptyList(),
)

@Serializable
internal data class MetNorwayEntry(
    val time: String? = null,
    val data: MetNorwayData = MetNorwayData(),
)

@Serializable
internal data class MetNorwayData(
    val instant: MetNorwayInstant? = null,
    @SerialName("next_1_hours") val next1Hours: MetNorwayPeriod? = null,
    @SerialName("next_6_hours") val next6Hours: MetNorwayPeriod? = null,
    @SerialName("next_12_hours") val next12Hours: MetNorwayPeriod? = null,
)

@Serializable
internal data class MetNorwayInstant(
    val details: MetNorwayDetails = MetNorwayDetails(),
)

@Serializable
internal data class MetNorwayPeriod(
    val summary: MetNorwaySummary? = null,
    val details: MetNorwayDetails = MetNorwayDetails(),
)

@Serializable
internal data class MetNorwaySummary(
    @SerialName("symbol_code") val symbolCode: String? = null,
)

@Serializable
internal data class MetNorwayDetails(
    @SerialName("air_temperature") val airTemperature: Double? = null,
    @SerialName("relative_humidity") val relativeHumidity: Double? = null,
    @SerialName("wind_speed") val windSpeed: Double? = null,
    @SerialName("precipitation_amount") val precipitationAmount: Double? = null,
    @SerialName("probability_of_precipitation") val probabilityOfPrecipitation: Double? = null,
)
