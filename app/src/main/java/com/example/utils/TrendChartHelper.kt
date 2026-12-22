package com.example.utils

import com.example.constants.Translations
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

data class TrendBarPoint(
    val monthLabel: String,
    val value: Int,
    val startDate: LocalDate
)

data class TrendSeriesData(
    val points: List<TrendBarPoint>,
    val average: Float,
    val averageRounded: Int,
    val axisMin: Int,
    val axisMax: Int,
    val axisTicks: List<Int>,
    val isPartial: Boolean
)

object TrendChartHelper {
    const val MAX_BARS = 6
    const val MAX_BAR_HEIGHT_DP = 120f

    fun formatMonthAbbreviation(date: LocalDate, language: String): String {
        return when (language) {
            "English" -> date.format(DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH))
            else -> Translations.getMonthName(date.monthValue, language).take(3)
        }
    }

    fun normalizeHeightDp(
        value: Number,
        axisMin: Int,
        axisMax: Int,
        maxHeightDp: Float = MAX_BAR_HEIGHT_DP
    ): Float {
        val span = (axisMax - axisMin).toFloat()
        if (span <= 0f) return 0f
        val fraction = ((value.toFloat() - axisMin.toFloat()) / span).coerceIn(0f, 1f)
        return fraction * maxHeightDp
    }

    fun normalizeFraction(value: Number, axisMin: Int, axisMax: Int): Float {
        val span = (axisMax - axisMin).toFloat()
        if (span <= 0f) return 0f
        return ((value.toFloat() - axisMin.toFloat()) / span).coerceIn(0f, 1f)
    }

    fun buildCycleLengthTrend(
        pastCycles: List<PastCycleEntry>,
        fallbackStartDate: LocalDate,
        fallbackCycleLength: Int,
        language: String
    ): TrendSeriesData {
        val chronological = pastCycles.sortedBy { it.startDate }.takeLast(MAX_BARS)
        val rawPoints = if (chronological.isNotEmpty()) {
            chronological.map { entry ->
                TrendBarPoint(
                    monthLabel = formatMonthAbbreviation(entry.startDate, language),
                    value = entry.cycleLengthDays.coerceAtLeast(1),
                    startDate = entry.startDate
                )
            }
        } else {
            listOf(
                TrendBarPoint(
                    monthLabel = formatMonthAbbreviation(fallbackStartDate, language),
                    value = fallbackCycleLength.coerceAtLeast(1),
                    startDate = fallbackStartDate
                )
            )
        }

        val maxValue = rawPoints.maxOf { it.value }
        val axisMin = 15
        val axisMax = if (maxValue <= 35) 35 else (((maxValue + 4) / 5) * 5)
        val ticks = if (axisMax == 35) {
            listOf(35, 30, 25, 20)
        } else {
            val step = ((axisMax - axisMin) / 4).coerceAtLeast(5)
            listOf(axisMax, axisMax - step, axisMax - step * 2, axisMax - step * 3)
        }

        val avg = rawPoints.map { it.value }.average().toFloat()
        return TrendSeriesData(
            points = rawPoints,
            average = avg,
            averageRounded = avg.roundToInt(),
            axisMin = axisMin,
            axisMax = axisMax,
            axisTicks = ticks,
            isPartial = chronological.size < MAX_BARS
        )
    }

    fun buildPeriodDurationTrend(
        pastCycles: List<PastCycleEntry>,
        fallbackStartDate: LocalDate,
        fallbackPeriodDuration: Int,
        language: String
    ): TrendSeriesData {
        val chronological = pastCycles.sortedBy { it.startDate }.takeLast(MAX_BARS)
        val rawPoints = if (chronological.isNotEmpty()) {
            chronological.map { entry ->
                TrendBarPoint(
                    monthLabel = formatMonthAbbreviation(entry.startDate, language),
                    value = entry.periodDurationDays.coerceAtLeast(1),
                    startDate = entry.startDate
                )
            }
        } else {
            listOf(
                TrendBarPoint(
                    monthLabel = formatMonthAbbreviation(fallbackStartDate, language),
                    value = fallbackPeriodDuration.coerceAtLeast(1),
                    startDate = fallbackStartDate
                )
            )
        }

        val maxValue = rawPoints.maxOf { it.value }
        val axisMin = 0
        val axisMax = if (maxValue <= 8) 8 else (((maxValue + 1) / 2) * 2)
        val ticks = if (axisMax == 8) {
            listOf(8, 6, 4, 2)
        } else {
            val step = (axisMax / 4).coerceAtLeast(2)
            listOf(axisMax, axisMax - step, axisMax - step * 2, axisMax - step * 3)
        }

        val avg = rawPoints.map { it.value }.average().toFloat()
        return TrendSeriesData(
            points = rawPoints,
            average = avg,
            averageRounded = avg.roundToInt(),
            axisMin = axisMin,
            axisMax = axisMax,
            axisTicks = ticks,
            isPartial = chronological.size < MAX_BARS
        )
    }
}
