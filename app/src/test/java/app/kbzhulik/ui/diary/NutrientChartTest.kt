package app.kbzhulik.ui.diary

import app.kbzhulik.domain.*
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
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
    fun gradientFadesTowardAllowedValuesAndStaysInsidePlot() {
        assertEquals(70f, GoalMode.Minimum.fadeEnd(90f, 10f, 170f))
        assertEquals(110f, GoalMode.Maximum.fadeEnd(90f, 10f, 170f))
        assertEquals(170f, GoalMode.Maximum.fadeEnd(165f, 10f, 170f))
        val bars = listOf(ChartBar(date, null, minimum, false))
        assertTrue(bars.nutrientScale(true).fraction(500.0) <= 0.875)
        assertEquals(1.0, bars.nutrientScale(false).fraction(500.0))
    }

    @Test
    fun averageUsesFoodDaysIncludingTodayEvenWhenBarsRepresentMonths() = runTest {
        val today = "2026-02-04"
        val service = DiaryService(InMemoryDiaryStore())
        val id = service.saveProduct(ProductInput(name = "Тест", kcal = 250.25, protein = 10.1, fat = 0.0, carbs = 20.0))
        service.addEntry("2026-01-01", FoodKind.Product, id, 100.0)
        service.addEntry("2026-02-02", FoodKind.Product, id, 100.0)
        service.setWeight("2026-02-03", 75.0)
        service.addEntry(today, FoodKind.Product, id, 200.0)
        service.addEntry("2026-02-05", FoodKind.Product, id, 100.0)
        val metric = StatisticsMetric.Calories
        for (period in listOf(StatisticsPeriod.Week, StatisticsPeriod.Year)) {
            val data = service.loadStatistics(today, period, today)
            val count = if (period == StatisticsPeriod.Week) 2 else 3
            assertEquals(250.25 * (count + 1) / count, metric.average(data))
            for (item in StatisticsMetric.entries.filter { it.nutrient != null }) {
                assertEquals(data.nutrients.getValue(item.nutrient!!).average, item.average(data))
            }
        }
    }

    @Test
    fun averageAndMatchingGoalUseTheSameHeight() {
        val data = StatisticsWindow(StatisticsPeriod.Week, date, date).calculate(
            mapOf(date.toString() to food), emptyList(),
            listOf(GoalChange(NutrientMetric.Calories, date.toString(), GoalCondition(GoalMode.Minimum, lower = 300.0))),
        )
        val metric = StatisticsMetric.Calories
        val bars = data.bars(metric)
        val scale = bars.nutrientScale()
        assertEquals(scale.fraction(bars.first { it.date == date }.goal!!.lower!!), scale.fraction(metric.average(data)!!))
    }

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
    fun axisFitsGoalsAndUsesTheSamePositionsAsBars() {
        val goal = GoalCondition(GoalMode.Maximum, upper = 2141.0)
        val bars = listOf(ChartBar(date, 1100.0, goal, false))
        val scale = bars.nutrientScale()
        assertEquals(listOf("2200", "1100", "0"), scale.ticks.map(StatisticsMetric.Calories::axisLabel))
        assertEquals(listOf(1.0, 0.5, 0.0), scale.ticks.map(scale::fraction))
        assertTrue(scale.fraction(2141.0) < 1.0)
    }

    @Test
    fun zeroAndSmallValuesKeepThreeDistinctLabels() {
        for (metric in StatisticsMetric.entries.filter { it.nutrient != null }) {
            val bars = listOf(ChartBar(date, 0.0, null, false))
            val ticks = bars.nutrientScale().ticks.map(metric::axisLabel)
            assertEquals(listOf("2", "1", "0"), ticks)
        }
        val grams = listOf(ChartBar(date, 12.5, null, false)).nutrientScale()
        assertEquals(listOf("14", "7", "0"), grams.ticks.map(StatisticsMetric.Protein::axisLabel))
        assertEquals("12,5", StatisticsMetric.Protein.format(12.5))
        assertEquals("72,5", StatisticsMetric.Weight.axisLabel(72.5))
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
