package com.kevdev.klima.domain.usecase

import com.kevdev.klima.domain.model.SourceForecast
import com.kevdev.klima.domain.model.SourceForecastResult

/**
 * Computes the consensus across every source that returned a forecast.
 *
 * The rain vote follows the rule documented in `docs/WEATHER_SOURCES.md`: a source predicts
 * rain when `rainProbabilityPct >= 40`, or `precipitationMm >= 0.5`, or (only when neither
 * numeric field is available) its condition is [com.kevdev.klima.domain.model.WeatherCondition.isWet].
 *
 * Returns `null` when no source produced a temperature, so the UI can skip the banner.
 */
class ComputeConsensusUseCase {

    operator fun invoke(results: List<SourceForecastResult>): ConsensusResult? {
        val successes = results.filterIsInstance<SourceForecastResult.Success>()
        val temperatures = successes.mapNotNull { it.forecast.currentTempC }
        if (temperatures.isEmpty()) return null

        val failures = results.count { it is SourceForecastResult.Failure }
        val expectedSources = results.size

        val temperature = TemperatureConsensus(
            minC = temperatures.min(),
            maxC = temperatures.max(),
            averageC = temperatures.average(),
            spreadC = temperatures.max() - temperatures.min(),
            sourceCount = temperatures.size,
        )

        val rainFlags = successes.map { it.forecast.predictsRain() }
        val rainSources = rainFlags.count { it }
        val drySources = rainFlags.count { !it }
        val rain = RainConsensus(
            outcome = rainOutcome(rainSources, drySources),
            rainSources = rainSources,
            drySources = drySources,
            totalSources = rainFlags.size,
        )

        return ConsensusResult(
            temperature = temperature,
            rain = rain,
            confidence = confidence(temperature, rain),
            availableSources = successes.size,
            failedSources = failures,
            insights = buildInsights(
                temperature = temperature,
                rain = rain,
                availableSources = successes.size,
                expectedSources = expectedSources,
            ),
        )
    }

    private fun rainOutcome(rainSources: Int, drySources: Int): RainOutcome = when {
        rainSources == 0 && drySources == 0 -> RainOutcome.SPLIT
        drySources == 0 -> RainOutcome.ALL_RAIN
        rainSources == 0 -> RainOutcome.ALL_DRY
        rainSources > drySources -> RainOutcome.MAJORITY_RAIN
        drySources > rainSources -> RainOutcome.MAJORITY_DRY
        else -> RainOutcome.SPLIT
    }

    private fun confidence(
        temperature: TemperatureConsensus,
        rain: RainConsensus,
    ): ConsensusConfidence {
        val temperatureConfidence = when {
            temperature.sourceCount >= MIN_STRONG_SAMPLE && temperature.spreadC <= HIGH_SPREAD_C ->
                ConsensusConfidence.HIGH

            temperature.sourceCount >= MIN_ANY_SAMPLE && temperature.spreadC <= MEDIUM_SPREAD_C ->
                ConsensusConfidence.MEDIUM

            else -> ConsensusConfidence.LOW
        }

        // A tie on rain is material: two sources say it rains and two say it does not.
        return when {
            rain.outcome == RainOutcome.SPLIT -> ConsensusConfidence.LOW
            rain.outcome == RainOutcome.MAJORITY_RAIN ||
                rain.outcome == RainOutcome.MAJORITY_DRY ->
                // Cap at MEDIUM without "improving" a LOW result (enum ordinals are not a rank).
                if (temperatureConfidence == ConsensusConfidence.HIGH) {
                    ConsensusConfidence.MEDIUM
                } else {
                    temperatureConfidence
                }

            else -> temperatureConfidence
        }
    }

    private fun buildInsights(
        temperature: TemperatureConsensus,
        rain: RainConsensus,
        availableSources: Int,
        expectedSources: Int,
    ): List<ConsensusInsight> = buildList {
        add(ConsensusInsight.TemperatureRange(temperature.minC, temperature.maxC))

        when (rain.outcome) {
            RainOutcome.ALL_RAIN -> add(
                ConsensusInsight.RainAgreement(rain.rainSources, rain.totalSources),
            )

            RainOutcome.MAJORITY_RAIN -> add(
                ConsensusInsight.RainMajority(rain.rainSources, rain.drySources),
            )

            RainOutcome.ALL_DRY -> add(ConsensusInsight.DryAgreement)

            RainOutcome.MAJORITY_DRY -> add(
                ConsensusInsight.RainMajority(rain.rainSources, rain.drySources),
            )

            RainOutcome.SPLIT -> add(
                ConsensusInsight.RainDisagreement(rain.rainSources, rain.drySources),
            )
        }

        if (availableSources < expectedSources) {
            add(ConsensusInsight.PartialCoverage(availableSources, expectedSources))
        }
    }

    companion object {
        const val RAIN_PROBABILITY_THRESHOLD = 40
        const val RAIN_MM_THRESHOLD = 0.5

        private const val MIN_ANY_SAMPLE = 2
        private const val MIN_STRONG_SAMPLE = 3
        private const val HIGH_SPREAD_C = 3.0
        private const val MEDIUM_SPREAD_C = 6.0
    }
}

/**
 * Applies the documented rain rule to a single normalized forecast.
 */
internal fun SourceForecast.predictsRain(): Boolean {
    val probability = rainProbabilityPct
    val precipitation = precipitationMm

    return when {
        probability != null &&
            probability >= ComputeConsensusUseCase.RAIN_PROBABILITY_THRESHOLD -> true

        precipitation != null &&
            precipitation >= ComputeConsensusUseCase.RAIN_MM_THRESHOLD -> true

        // Numeric rain fields unavailable: fall back to the provider's condition.
        probability == null && precipitation == null && condition.isWet -> true

        else -> false
    }
}
