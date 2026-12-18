package com.example.data.repository

import com.example.data.local.entity.BodyMeasurementEntity
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ceil

enum class TrendWindow(val days: Int) { WEEK(7), MONTH(30), QUARTER(90) }

data class WeightPoint(val date: LocalDate, val kg: Float)

data class WeightTrend(
    val window: TrendWindow,
    val points: List<WeightPoint>,
    val latest: WeightPoint?,
    val changeKg: Float?,
    val weeklyRateKg: Double?,
    val movingAverage: List<WeightPoint>,
    val etaDate: LocalDate?
) {
    val enoughData: Boolean get() = changeKg != null
}

object WeightTrends {
    fun compute(measurements: List<BodyMeasurementEntity>, today: LocalDate, window: TrendWindow, targetKg: Float?): WeightTrend {
        val start = today.minusDays(window.days - 1L)
        val points = measurements.asSequence()
            .filter { it.weightKg.isFinite() && it.weightKg > 0 }
            .sortedByDescending { it.id }.distinctBy { it.date }
            .mapNotNull { measurement ->
                val date = runCatching { LocalDate.parse(measurement.date) }.getOrNull() ?: return@mapNotNull null
                if (date in start..today) WeightPoint(date, measurement.weightKg) else null
            }.sortedBy(WeightPoint::date).toList()
        val latest = points.lastOrNull()
        val change = if (points.size >= 2 && latest != null) latest.kg - points.first().kg else null
        val rate = weeklyRate(points)
        val average = points.mapIndexed { index, point ->
            val cutoff = point.date.minusDays(6)
            val trailing = points.subList(0, index + 1).asReversed().takeWhile { it.date >= cutoff }
            WeightPoint(point.date, trailing.map(WeightPoint::kg).average().toFloat())
        }
        return WeightTrend(window, points, latest, change, rate, average, estimateDate(latest, targetKg, rate, today))
    }

    private fun weeklyRate(points: List<WeightPoint>): Double? {
        if (points.size < 3) return null
        val origin = points.first().date.toEpochDay()
        if (points.last().date.toEpochDay() - origin < 5) return null
        val meanDay = points.map { it.date.toEpochDay() - origin }.average()
        val meanWeight = points.map(WeightPoint::kg).average()
        var covariance = 0.0
        var variance = 0.0
        for (point in points) {
            val dayOffset = point.date.toEpochDay() - origin - meanDay
            covariance += dayOffset * (point.kg - meanWeight)
            variance += dayOffset * dayOffset
        }
        return 7 * covariance / variance
    }

    private fun estimateDate(latest: WeightPoint?, target: Float?, rate: Double?, today: LocalDate): LocalDate? {
        if (latest == null || target == null || !target.isFinite() || target <= 0 || rate == null || abs(rate) < 0.05) return null
        val days = ceil((target.toDouble() - latest.kg) * 7 / rate)
        val limit = today.plusYears(3).toEpochDay() - latest.date.toEpochDay()
        if (days <= 0 || days > limit) return null
        return latest.date.plusDays(days.toLong()).takeIf { it > today }
    }
}