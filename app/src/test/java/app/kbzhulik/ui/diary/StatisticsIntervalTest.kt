package app.kbzhulik.ui.diary

import app.kbzhulik.domain.*
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

class StatisticsIntervalTest {
    private val start = LocalDate.of(2025, 12, 31)
    private val end = LocalDate.of(2026, 1, 14)
    private val selection = StatisticsSelection(StatisticsPeriod.Custom, end, start)
    private val goal = GoalCondition(GoalMode.Minimum, lower = 200.0)
    private val data = StatisticsWindow(selection, end).calculate(
        mapOf(
            "2025-12-31" to Nutrients.Zero,
            "2026-01-02" to Nutrients(300.0, 30.0, 15.0, 10.0),
            "2026-01-14" to Nutrients(600.0, 60.0, 30.0, 20.0),
        ),
        listOf(WeightRecord("2026-01-01", 70.0, 1), WeightRecord("2026-01-04", 72.0, 2)),
        listOf(GoalChange(NutrientMetric.Calories, "2026-01-03", goal)),
    )

    @Test
    fun scalesKeepDatesAndDailySummaryAcrossYears() {
        for (interval in StatisticsInterval.entries) {
            val result = data.copy(interval = interval)
            assertEquals(selection.dates, result.dates)
            assertEquals(data.previous, result.previous)
            assertEquals(data.weight, result.weight)
            assertEquals(data.nutrients, result.nutrients)
            assertEquals(300.0, StatisticsMetric.Calories.average(result))
            assertEquals(71.0, StatisticsMetric.Weight.average(result))
            assertEquals(start, result.points.first().dates.start)
            assertEquals(end, result.points.last().dates.endInclusive)
            assertTrue(result.points.zipWithNext().all { (a, b) -> a.dates.endInclusive.plusDays(1) == b.dates.start })
        }
        assertEquals(15, data.points.size)
        val months = data.copy(interval = StatisticsInterval.Month).points
        assertEquals(listOf(0.0, 450.0), months.map { it.nutrients?.kcal })
        assertEquals(listOf(null, 71.0), months.map { it.weightKg })
        assertEquals(start..start, months.first().dates)
    }

    @Test
    fun weeksStartOnMondayAndKeepEmptySlotsAndIndependentCounts() {
        val weeks = data.copy(interval = StatisticsInterval.Week).points
        assertEquals(listOf(5L, 7L, 3L), weeks.map { it.dates.calendarDays() })
        assertEquals(LocalDate.of(2026, 1, 5), weeks[1].dates.start)
        assertEquals(Nutrients(150.0, 15.0, 7.5, 5.0), weeks.first().nutrients)
        assertEquals(listOf(2, 0, 1), weeks.map { it.foodDays })
        assertEquals(listOf(2, 0, 0), weeks.map { it.measurements })
        assertEquals(listOf(71.0, null, null), weeks.map { it.weightKg })
        assertNull(weeks[1].nutrients)
    }

    @Test
    fun goalChangesOnDaysWithoutFoodApplyOnlyToAffectedMetricAndInterval() {
        val weekly = data.copy(interval = StatisticsInterval.Week)
        val calories = weekly.bars(StatisticsMetric.Calories)
        assertTrue(calories.first().mixed)
        assertNull(calories.first().goal)
        assertEquals(goal, calories[1].goal)
        assertFalse(weekly.bars(StatisticsMetric.Protein).any { it.mixed })
        val monthly = data.copy(interval = StatisticsInterval.Month)
        assertEquals(listOf(false, true), monthly.bars(StatisticsMetric.Calories).map { it.mixed })
        assertFalse(data.bars(StatisticsMetric.Calories).any { it.mixed })
    }
}
