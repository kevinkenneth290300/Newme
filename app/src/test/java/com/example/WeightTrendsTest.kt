package com.example

import com.example.data.local.entity.BodyMeasurementEntity
import com.example.data.repository.TrendWindow
import com.example.data.repository.WeightTrends
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class WeightTrendsTest {
    private val today = LocalDate.of(2026, 3, 10)
    private fun at(ago: Long, kg: Float, id: Long = 1) = BodyMeasurementEntity(id = id, date = today.minusDays(ago).toString(), weightKg = kg)
    private fun trend(vararg rows: BodyMeasurementEntity, target: Float? = null, window: TrendWindow = TrendWindow.MONTH) =
        WeightTrends.compute(rows.toList(), today, window, target)

    @Test fun `empty input is unknown`() {
        val result = trend()
        assertTrue(result.points.isEmpty())
        assertNull(result.latest)
        assertNull(result.changeKg)
        assertNull(result.weeklyRateKg)
        assertNull(result.etaDate)
        assertFalse(result.enoughData)
    }

    @Test fun `one point has a latest but no change`() {
        val result = trend(at(0, 70f), target = 65f)
        assertEquals(70f, result.latest?.kg)
        assertNull(result.changeKg)
        assertNull(result.weeklyRateKg)
        assertEquals(result.points, result.movingAverage)
    }

    @Test fun `largest id wins for duplicate date`() {
        val result = trend(at(0, 70f, 4), at(0, 80f, 2), at(2, 73f))
        assertEquals(listOf(73f, 70f), result.points.map { it.kg })
        assertEquals(-3f, result.changeKg)
        assertTrue(result.enoughData)
    }

    @Test fun `week includes six days ago but not seven`() {
        assertEquals(listOf(72f, 70f), trend(at(7, 75f), at(6, 72f), at(0, 70f), window = TrendWindow.WEEK).points.map { it.kg })
    }

    @Test fun `month and quarter have separate inclusive cutoffs`() {
        val rows = arrayOf(at(90, 90f), at(89, 80f), at(30, 75f), at(29, 72f), at(0, 70f))
        assertEquals(-2f, trend(*rows, window = TrendWindow.MONTH).changeKg)
        assertEquals(-10f, trend(*rows, window = TrendWindow.QUARTER).changeKg)
    }

    @Test fun `future rows do not contribute`() {
        assertEquals(today.minusDays(1), trend(at(-1, 80f), at(1, 71f)).latest?.date)
    }

    @Test fun `nonfinite and nonpositive weights are ignored`() {
        assertEquals(listOf(71f), trend(at(0, Float.NaN), at(1, Float.POSITIVE_INFINITY), at(2, 0f), at(3, -1f), at(5, 71f)).points.map { it.kg })
    }

    @Test fun `trailing average uses calendar days with gaps`() {
        val result = trend(at(10, 100f), at(6, 72f), at(2, 69f), at(0, 69f))
        assertEquals(listOf(100f, 86f, 70.5f, 70f), result.movingAverage.map { it.kg })
    }

    @Test fun `irregular rising series is one kilogram per week`() {
        val result = trend(at(21, 60f), at(14, 61f), at(0, 63f), target = 65f)
        assertEquals(1.0, result.weeklyRateKg!!, 1e-8)
        assertEquals(today.plusDays(14), result.etaDate)
    }

    @Test fun `falling series is minus two kilograms per week`() {
        val result = trend(at(14, 74f), at(7, 72f), at(0, 70f), target = 68f)
        assertEquals(-2.0, result.weeklyRateKg!!, 1e-8)
        assertEquals(today.plusDays(7), result.etaDate)
    }

    @Test fun `least squares uses the intermediate points rather than endpoints`() {
        val result = trend(at(7, 70f), at(6, 74f), at(0, 73f))
        assertEquals(133.0 / 86.0, result.weeklyRateKg!!, 1e-8)
    }

    @Test fun `flat series has zero rate and no ETA`() {
        val result = trend(at(14, 70f), at(7, 70f), at(0, 70f), target = 72f)
        assertEquals(0.0, result.weeklyRateKg!!, 0.0)
        assertNull(result.etaDate)
    }

    @Test fun `short spans and only two days do not yield a rate`() {
        assertNull(trend(at(4, 71f), at(2, 70f), at(0, 69f)).weeklyRateKg)
        assertNull(trend(at(14, 71f), at(0, 69f)).weeklyRateKg)
    }

    @Test fun `wrong direction and already reached target have no ETA`() {
        val rows = arrayOf(at(14, 68f), at(7, 69f), at(0, 70f))
        assertNull(trend(*rows, target = 60f).etaDate)
        assertNull(trend(*rows, target = 70f).etaDate)
        assertNull(trend(*rows).etaDate)
    }

    @Test fun `slow or distant projections have no ETA`() {
        assertNull(trend(at(14, 70f), at(7, 70.01f), at(0, 70.02f), target = 71f).etaDate)
        assertNull(trend(at(14, 70f), at(7, 70.10f), at(0, 70.20f), target = 100f).etaDate)
    }
}