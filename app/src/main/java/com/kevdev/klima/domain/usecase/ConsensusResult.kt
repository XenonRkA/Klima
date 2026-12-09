package com.kevdev.klima.domain.usecase

/**
 * How much the sources agree on the current temperature and rain outlook.
 */
enum class ConsensusConfidence {
    HIGH,
    MEDIUM,
    LOW,
}

/**
 * Aggregated temperature across the sources that returned a forecast.
 */
data class TemperatureConsensus(
    val minC: Double,
    val maxC: Double,
    val averageC: Double,
    val spreadC: Double,
    val sourceCount: Int,
)

/**
 * Outcome of the rain vote. A source "predicts rain" when the documented rule in
 * `docs/WEATHER_SOURCES.md` holds (probability >= 40%, precipitation >= 0.5 mm, or a wet
 * condition when neither numeric field is available).
 */
enum class RainOutcome {
    ALL_RAIN,
    ALL_DRY,
    MAJORITY_RAIN,
    MAJORITY_DRY,
    SPLIT,
}

data class RainConsensus(
    val outcome: RainOutcome,
    val rainSources: Int,
    val drySources: Int,
    val totalSources: Int,
) {
    val rainShare: Float
        get() = if (totalSources == 0) 0f else rainSources.toFloat() / totalSources
}

/**
 * Typed, provider-independent insight. Spanish copy lives in `strings.xml` so the domain
 * layer never hardcodes presentation text.
 */
sealed interface ConsensusInsight {
    data class TemperatureRange(val minC: Double, val maxC: Double) : ConsensusInsight

    data class RainAgreement(val rainSources: Int, val totalSources: Int) : ConsensusInsight

    data class RainMajority(val rainSources: Int, val drySources: Int) : ConsensusInsight

    data class RainDisagreement(val rainSources: Int, val drySources: Int) : ConsensusInsight

    data object DryAgreement : ConsensusInsight

    data class PartialCoverage(val available: Int, val expected: Int) : ConsensusInsight
}

/**
 * Full consensus snapshot for one location at one point in time.
 */
data class ConsensusResult(
    val temperature: TemperatureConsensus,
    val rain: RainConsensus,
    val confidence: ConsensusConfidence,
    val availableSources: Int,
    val failedSources: Int,
    val insights: List<ConsensusInsight>,
)
