package app.kbzhulik.ui.diary

import app.kbzhulik.domain.FoodDay
import app.kbzhulik.domain.FoodStatistics
import app.kbzhulik.domain.NutrientMetric
import app.kbzhulik.domain.Nutrients
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class ChartViewportTest {
    @Test
    fun foodChartKeepsEmptyDaysAndFractionalGramsWhenSwitchingMetrics() {
        val start = LocalDate.of(2026, 11, 30)
        val day = FoodDay(start.plusDays(29), 2, 55.25, Nutrients(90.0, 3.5, 0.0, 19.0))
        val data = FoodStatistics("Рис", start, 31, listOf(day))
        val mass = data.dailyBars(null)
        assertEquals(31, mass.size)
        assertEquals(30, ChartViewport(mass.size, 30).count)
        assertEquals(start, mass.first().date)
        assertEquals(null, mass[28].value)
        assertEquals(55.25, mass[29].value)
        assertEquals(null, mass.last().value)
        for (metric in NutrientMetric.entries) {
            val bars = data.dailyBars(metric)
            assertEquals(mass.map { it.date }, bars.map { it.date })
            assertEquals(metric.valueIn(day.nutrients), bars[29].value)
            assertEquals(null, bars[30].value)
        }
    }

    @Test
    fun scrollsAcrossTheYearAndStopsAtBothEnds() {
        val window = ChartViewport(365, 100)
        assertEquals(60, window.count)
        assertEquals(305, window.lastStart)
        var first = window.lastStart.toFloat()
        repeat(6) { first = window.scroll(first, 240f, 240) }
        assertEquals(0f, first)
        repeat(6) { first = window.scroll(first, -240f, 240) }
        assertEquals(305f, first)
    }

    @Test
    fun everySlotIsSelectableAfterScrollingOnANarrowScreen() {
        val window = ChartViewport(365, 60)
        for (start in listOf(0, 123, 305)) {
            repeat(60) { index ->
                assertEquals(start + index, window.index(start, (index + 0.5f) * 211 / 60, 211))
            }
            assertEquals(start + 59, window.index(start, 211f, 211))
        }
    }

    @Test
    fun shortSeriesAndSingleIntervalCannotScrollPastTheEnd() {
        for (total in listOf(1, 7, 12, 53)) {
            val window = ChartViewport(total, 60)
            assertEquals(total, window.count)
            assertEquals(0f, window.scroll(0f, -100f, 200))
        }
        assertEquals(1, ChartViewport(365, 0).count)
    }

    @Test
    fun resizingOrSteppingKeepsTheSelectionVisible() {
        for (count in 1..60) {
            val window = ChartViewport(365, count)
            for (selected in 0..364) {
                val first = window.showing(240, selected)
                assertTrue(first in 0..window.lastStart)
                assertTrue(selected in first until first + count)
            }
        }
        assertEquals(101, ChartViewport(365, 30).showing(100, 130))
    }
}
