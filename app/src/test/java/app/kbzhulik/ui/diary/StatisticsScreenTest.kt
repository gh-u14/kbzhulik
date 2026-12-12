package app.kbzhulik.ui.diary

import app.kbzhulik.domain.*
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.Test

class StatisticsScreenTest {
    @Test
    fun weekKeepsSelectedDayAcrossYearsAndScales() {
        val date = LocalDate.of(2026, 1, 1)
        val week = StatisticsPeriod.Week
        assertEquals("29.12.2025 – 04.01.2026", week.caption(date))
        assertEquals("Январь 2026", StatisticsPeriod.Month.caption(date))
        assertEquals("2026", StatisticsPeriod.Year.caption(date))
        assertEquals(LocalDate.of(2025, 12, 25), week.shift(date, -1))
        assertEquals(date, week.shift(week.shift(date, -1), 1))
    }

    @Test
    fun shiftsClampToLastAvailableDay() {
        val leap = LocalDate.of(2024, 2, 29)
        assertEquals(leap, StatisticsPeriod.Month.shift(LocalDate.of(2024, 1, 31), 1))
        assertEquals(LocalDate.of(2025, 2, 28), StatisticsPeriod.Year.shift(leap, 1))
        assertEquals(LocalDate.of(2025, 1, 31), StatisticsPeriod.Month.shift(LocalDate.of(2024, 12, 31), 1))
    }

    @Test
    fun emptyAndWeightOnlyWeeksHaveNoInventedCalories() = runTest {
        val service = DiaryService(InMemoryDiaryStore())
        val day = "2026-01-01"
        val empty = service.loadStatistics(day, StatisticsPeriod.Week, day)
        assertTrue(StatisticsMetric.entries.all { it.average(empty) == null })
        service.setWeight(day, 71.2)
        val data = service.loadStatistics(day, StatisticsPeriod.Week, day)
        assertEquals(71.2, StatisticsMetric.Weight.average(data))
        assertEquals("71,2", StatisticsMetric.Weight.format(71.2))
        assertNull(StatisticsMetric.Calories.average(data))
        assertEquals(listOf(71.2), data.points.mapNotNull(StatisticsMetric.Weight::value))
    }

    @Test
    fun selectedMetricUsesCorrespondingMonthlyValuesAndUnits() = runTest {
        val service = DiaryService(InMemoryDiaryStore())
        val id = service.saveProduct(ProductInput(name = "Тест", kcal = 120.5, protein = 10.1, fat = 0.0, carbs = 20.0))
        service.addEntry("2026-01-01", FoodKind.Product, id, 100.0)
        val data = service.loadStatistics("2026-02-01", StatisticsPeriod.Year, "2026-02-01")
        val expected = listOf("121", "10,1", "0,0", "20,0", null)
        assertEquals(expected, StatisticsMetric.entries.map { it.average(data)?.let(it::format) })
        assertEquals(expected, StatisticsMetric.entries.map { it.value(data.points.first())?.let(it::format) })
        assertTrue(StatisticsMetric.entries.all { it.value(data.points[1]) == null })
    }
}
