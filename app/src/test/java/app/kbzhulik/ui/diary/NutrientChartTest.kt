package app.kbzhulik.ui.diary

import app.kbzhulik.domain.*
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

class NutrientChartTest {
    private val date = LocalDate.of(2026, 1, 1)
    private val food = Nutrients(300.0, 20.0, 10.0, 32.5)
    private val minimum = GoalCondition(GoalMode.Minimum, lower = 500.0)
    private val range = GoalCondition(GoalMode.Range, 400.0, 600.0)
    private val changes = listOf(
        GoalChange(NutrientMetric.Calories, "2026-01-15", minimum),
        GoalChange(NutrientMetric.Calories, "2026-03-16", range),
        GoalChange(NutrientMetric.Calories, "2026-05-01", GoalCondition(GoalMode.None)),
    )

    private fun snapshot(period: StatisticsPeriod) =
        StatisticsWindow(period, date, date.plusYears(1)).calculate(
            mapOf("2026-01-01" to food, "2026-01-02" to food, "2026-01-31" to Nutrients.Zero),
            emptyList(), changes,
        )

    @Test
    fun monthKeepsZeroAndGapsSeparateForEachMetric() {
        val month = snapshot(StatisticsPeriod.Month)
        for (metric in StatisticsMetric.entries.filter { it.nutrient != null }) {
            val bars = month.bars(metric)
            assertEquals(31, bars.size)
            assertEquals(metric.nutrient!!.valueIn(food), bars.first().value)
            assertEquals(bars.first().value, bars[1].value)
            assertNull(bars[2].value)
            assertEquals(0.0, bars.last().value)
        }
    }

    @Test
    fun goalAffectsScaleOnlyForItsMetricAndDates() {
        val month = snapshot(StatisticsPeriod.Month)
        val bars = month.bars(StatisticsMetric.Calories)
        assertNull(bars[13].goal)
        assertEquals(minimum, bars[14].goal)
        assertEquals(500.0, bars.chartCeiling())
        assertEquals(20.0, month.bars(StatisticsMetric.Protein).chartCeiling())
        assertEquals(1.0, bars.map { it.copy(value = 0.0, goal = null) }.chartCeiling())
        assertEquals(7, snapshot(StatisticsPeriod.Week).bars(StatisticsMetric.Fat).size)
    }

    @Test
    fun yearlyBarsUseDailyMeanAndOnlyUniformGoals() {
        val bars = snapshot(StatisticsPeriod.Year).bars(StatisticsMetric.Calories)
        assertEquals(12, bars.size)
        assertEquals(200.0, bars.first().value)
        assertTrue(bars.first().mixed)
        assertNull(bars.first().goal)
        assertEquals(minimum, bars[1].goal)
        assertTrue(bars[2].mixed)
        assertNull(bars[2].goal)
        assertEquals(range, bars[3].goal)
        assertFalse(bars[4].mixed)
        assertNull(bars[4].goal)
        assertEquals(600.0, bars.chartCeiling())
    }

    @Test
    fun entireColumnIsSelectableAndDraggingStopsAtEdges() {
        for (count in listOf(7, 12, 28, 29, 30, 31)) {
            for (i in 0 until count) {
                assertEquals(i, chartIndex((i + 0.5f) * 288 / count, 288, count))
            }
            assertEquals(0, chartIndex(-50f, 288, count))
            assertEquals(count - 1, chartIndex(300f, 288, count))
        }
    }
}
