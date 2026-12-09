package com.kevdev.klima.ui.format

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val SPANISH: Locale = Locale.forLanguageTag("es-AR")
private val DAY_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE d MMM", SPANISH)

/** Whole-degree temperature, e.g. `24°`. */
fun formatTemperature(value: Double?): String =
    value?.let { "${it.roundToInt()}°" } ?: PLACEHOLDER

/** Precipitation in millimetres with one decimal, e.g. `0,0 mm`. */
fun formatPrecipitationMm(value: Double?): String =
    value?.let { String.format(SPANISH, "%.1f mm", it) } ?: PLACEHOLDER

/**
 * Rain cell used by the comparison matrix.
 *
 * When the provider exposes a rain probability it wins; otherwise (e.g. MET Norway's
 * `/compact` endpoint) the accumulated precipitation is shown so the cell never looks empty.
 */
fun formatRainValue(probabilityPct: Int?, precipitationMm: Double?): String = when {
    probabilityPct != null -> "${probabilityPct}%"
    precipitationMm != null -> formatPrecipitationMm(precipitationMm)
    else -> PLACEHOLDER
}

fun formatWind(kmh: Double?): String =
    kmh?.let { "${it.roundToInt()} km/h" } ?: PLACEHOLDER

/** `Hoy`, `Mañana` or a short Spanish date like `jue 11 dic`. */
fun formatDayLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Hoy"
    today.plusDays(1) -> "Mañana"
    else -> DAY_FORMATTER.format(date).replaceFirstChar { it.uppercase(SPANISH) }
}

const val PLACEHOLDER = "—"
