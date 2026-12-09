package com.kevdev.klima.domain.usecase

import com.kevdev.klima.domain.model.SourceError
import com.kevdev.klima.domain.model.SourceForecast
import com.kevdev.klima.domain.model.SourceForecastResult
import com.kevdev.klima.domain.model.WeatherCondition
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComputeConsensusUseCaseTest {

    private val useCase = ComputeConsensusUseCase()

    @Test
    fun `returns null when no source reports a temperature`() {
        assertNull(useCase(listOf(failure("a"), failure("b"))))
        assertNull(useCase(emptyList()))
        assertNull(useCase(listOf(success("a", temperature = null))))
    }

    @Test
    fun `summarizes full temperature agreement`() {
        val result = useCase(
            listOf(
                success("a", temperature = 24.0, rainProbability = 10),
                success("b", temperature = 24.4, rainProbability = 15),
                success("c", temperature = 24.2, rainProbability = 5),
                success("d", temperature = 24.1, rainProbability = 20),
            ),
        )!!

        assertEquals(24.0, result.temperature.minC, 0.001)
        assertEquals(24.4, result.temperature.maxC, 0.001)
        assertEquals(0.4, result.temperature.spreadC, 0.001)
        assertEquals(4, result.temperature.sourceCount)
        assertEquals(4, result.availableSources)
        assertEquals(0, result.failedSources)
        assertEquals(ConsensusConfidence.HIGH, result.confidence)
        assertEquals(RainOutcome.ALL_DRY, result.rain.outcome)
        assertTrue(result.insights.contains(ConsensusInsight.DryAgreement))
    }

    @Test
    fun `detects a two versus two rain split and degrades confidence`() {
        val result = useCase(
            listOf(
                success("a", temperature = 24.0, rainProbability = 80),
                success("b", temperature = 24.1, rainProbability = 60),
                success("c", temperature = 24.2, rainProbability = 10),
                success("d", temperature = 24.3, rainProbability = 0),
            ),
        )!!

        assertEquals(RainOutcome.SPLIT, result.rain.outcome)
        assertEquals(2, result.rain.rainSources)
        assertEquals(2, result.rain.drySources)
        assertEquals(ConsensusConfidence.LOW, result.confidence)
        assertTrue(result.insights.contains(ConsensusInsight.RainDisagreement(2, 2)))
    }

    @Test
    fun `counts rain when the precipitation threshold is met`() {
        val result = useCase(
            listOf(
                success("a", rainProbability = 5, precipitationMm = 0.0),
                success("b", rainProbability = 5, precipitationMm = 0.5),
                success("c", rainProbability = 5, precipitationMm = 2.0),
            ),
        )!!

        assertEquals(RainOutcome.MAJORITY_RAIN, result.rain.outcome)
        assertEquals(2, result.rain.rainSources)
        assertEquals(1, result.rain.drySources)
        assertEquals(ConsensusConfidence.MEDIUM, result.confidence)
        assertTrue(result.insights.contains(ConsensusInsight.RainMajority(2, 1)))
    }

    @Test
    fun `uses the probability threshold strictly`() {
        val below = useCase(listOf(success("a", rainProbability = 39)))!!
        val at = useCase(listOf(success("a", rainProbability = 40)))!!

        assertEquals(RainOutcome.ALL_DRY, below.rain.outcome)
        assertEquals(RainOutcome.ALL_RAIN, at.rain.outcome)
    }

    @Test
    fun `falls back to the condition when numeric rain fields are missing`() {
        val wet = success(
            sourceId = "met_norway",
            rainProbability = null,
            precipitationMm = null,
            condition = WeatherCondition.RAIN,
        )
        val dry = success(
            sourceId = "other",
            rainProbability = null,
            precipitationMm = null,
            condition = WeatherCondition.CLEAR,
        )

        val rainResult = useCase(listOf(wet))!!
        val dryResult = useCase(listOf(dry))!!

        assertEquals(RainOutcome.ALL_RAIN, rainResult.rain.outcome)
        assertEquals(RainOutcome.ALL_DRY, dryResult.rain.outcome)
    }

    @Test
    fun `does not use the condition when a numeric signal exists`() {
        val result = useCase(
            listOf(
                success(
                    sourceId = "met_norway",
                    rainProbability = null,
                    precipitationMm = 0.0,
                    condition = WeatherCondition.RAIN,
                ),
            ),
        )!!

        assertEquals(RainOutcome.ALL_DRY, result.rain.outcome)
    }

    @Test
    fun `flags partial coverage when a source fails`() {
        val result = useCase(
            listOf(
                success("a", temperature = 20.0),
                success("b", temperature = 21.0),
                success("c", temperature = 22.0),
                failure("d"),
            ),
        )!!

        assertEquals(3, result.availableSources)
        assertEquals(1, result.failedSources)
        assertTrue(result.insights.contains(ConsensusInsight.PartialCoverage(3, 4)))
        assertEquals(ConsensusConfidence.HIGH, result.confidence)
    }

    @Test
    fun `downgrades confidence when only two sources disagree strongly`() {
        val result = useCase(
            listOf(
                success("a", temperature = 10.0),
                success("b", temperature = 25.0),
            ),
        )!!

        assertEquals(15.0, result.temperature.spreadC, 0.001)
        assertEquals(ConsensusConfidence.LOW, result.confidence)
    }

    @Test
    fun `keeps confidence medium for a moderate spread with three sources`() {
        val result = useCase(
            listOf(
                success("a", temperature = 20.0),
                success("b", temperature = 23.0),
                success("c", temperature = 25.0),
                success("d", temperature = 24.0),
            ),
        )!!

        assertEquals(5.0, result.temperature.spreadC, 0.001)
        assertEquals(ConsensusConfidence.MEDIUM, result.confidence)
    }

    @Test
    fun `always includes the temperature range insight`() {
        val result = useCase(
            listOf(
                success("a", temperature = 18.0),
                success("b", temperature = 26.0),
            ),
        )!!

        assertTrue(result.insights.contains(ConsensusInsight.TemperatureRange(18.0, 26.0)))
    }

    @Test
    fun `reports all rain agreement when every source expects rain`() {
        val result = useCase(
            listOf(
                success("a", rainProbability = 90),
                success("b", rainProbability = 55),
                success("c", precipitationMm = 1.0),
                success("d", condition = WeatherCondition.STORM, rainProbability = null, precipitationMm = null),
            ),
        )!!

        assertEquals(RainOutcome.ALL_RAIN, result.rain.outcome)
        assertTrue(result.insights.contains(ConsensusInsight.RainAgreement(4, 4)))
    }

    private fun success(
        sourceId: String,
        temperature: Double? = 20.0,
        rainProbability: Int? = 0,
        precipitationMm: Double? = 0.0,
        condition: WeatherCondition = WeatherCondition.CLEAR,
    ): SourceForecastResult.Success = SourceForecastResult.Success(
        sourceId = sourceId,
        displayName = sourceId,
        forecast = SourceForecast(
            sourceId = sourceId,
            locationId = "santa_rosa",
            currentTempC = temperature,
            feelsLikeC = temperature,
            todayMaxC = temperature,
            todayMinC = temperature,
            rainProbabilityPct = rainProbability,
            precipitationMm = precipitationMm,
            windSpeedKmh = 10.0,
            condition = condition,
            hourly = emptyList(),
            daily = emptyList(),
            fetchedAt = Instant.parse("2026-12-09T15:00:00Z"),
        ),
        fromCache = false,
    )

    private fun failure(sourceId: String): SourceForecastResult.Failure =
        SourceForecastResult.Failure(
            sourceId = sourceId,
            displayName = sourceId,
            error = SourceError.NETWORK,
        )
}
