package app.kbzhulik.ui.diary

import app.kbzhulik.domain.*
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

class WeightChartTest {
    private val date = LocalDate.of(2026, 1, 1)
    private val metric = StatisticsMetric.Weight

    private fun snapshot(period: StatisticsPeriod, vararg measurements: Pair<Int, Double>) =
        StatisticsWindow(period, date, date.plusYears(1)).calculate(
            emptyMap(),
            measurements.map { (offset, kg) -> WeightRecord(date.plusDays(offset.toLong()).toString(), kg, 0) },
            listOf(GoalChange(NutrientMetric.Protein, date.toString(), GoalCondition(GoalMode.Minimum, lower = 90.0))),
        )

    @Test
    fun emptyPeriodHasNoScaleOrPointsWithValues() {
        val data = snapshot(StatisticsPeriod.Week)
        assertNull(metric.average(data))
        assertNull(data.bars(metric).weightScale())
    }

    @Test
    fun singleAndRepeatedMeasurementsStayCenteredWithoutFoodOrGoals() {
        for (count in 1..2) {
            val data = snapshot(StatisticsPeriod.Week, *Array(count) { it to 70.0 })
            val bars = data.bars(metric)
            assertEquals(0, data.foodDays)
            assertEquals(count, bars.count { it.value != null })
            assertTrue(bars.all { it.goal == null && !it.mixed })
            val scale = requireNotNull(bars.weightScale())
            assertEquals(0.5, scale.fraction(70.0))
            assertEquals(3, scale.ticks.map(Format::macro).distinct().size)
        }
    }

    @Test
    fun gapsPreserveCalendarPositionsAndSmallChangesRemainVisible() {
        val bars = snapshot(StatisticsPeriod.Month, 0 to 70.0, 29 to 70.1, 30 to 70.0).bars(metric)
        assertEquals(31, bars.size)
        assertTrue(bars.subList(1, 29).all { it.value == null })
        assertEquals(70.1, bars[chartIndex(295f, 310, 31)].value)
        assertEquals(date.plusDays(30), bars[chartIndex(305f, 310, 31)].date)
        val scale = requireNotNull(bars.weightScale())
        assertTrue(scale.fraction(70.1) - scale.fraction(70.0) > 0.1)
    }

    @Test
    fun yearUsesMonthlyMeansAndOpensTheSameMonth() {
        val data = snapshot(StatisticsPeriod.Year, 0 to 70.0, 1 to 70.1, 60 to 73.0)
        val bars = data.bars(metric)
        assertEquals(12, bars.size)
        assertEquals(70.05, requireNotNull(bars.first().value), 1e-9)
        assertNull(bars[1].value)
        assertEquals(73.0, bars[2].value)
        assertEquals(date.plusMonths(2), StatisticsPeriod.Month.dates(bars[2].date).start)
        assertEquals(71.033333333, requireNotNull(metric.average(data)), 1e-8)
        val scale = requireNotNull(bars.weightScale())
        assertTrue(scale.fraction(70.05) > 0 && scale.fraction(73.0) < 1)
    }

    @Test
    fun trendRequiresTwoDistinctPlottedDates() {
        assertNull(snapshot(StatisticsPeriod.Month).bars(metric).weightTrend())
        assertNull(snapshot(StatisticsPeriod.Year, 0 to 70.0, 1 to 71.0).bars(metric).weightTrend())
        val flat = snapshot(StatisticsPeriod.Week, 1 to 70.0, 3 to 70.0).bars(metric)
        assertEquals(WeightTrend(70.0, 70.0), flat.weightTrend())
    }

    @Test
    fun trendUsesCalendarSpacingAndMonthlyMeans() {
        val bars = snapshot(StatisticsPeriod.Month, 2 to 75.0, 4 to 74.0, 12 to 70.0).bars(metric)
        assertEquals(WeightTrend(75.0, 70.0), bars.weightTrend())
        val year = snapshot(StatisticsPeriod.Year, 0 to 70.0, 1 to 72.0, 60 to 73.0).bars(metric)
        assertEquals(WeightTrend(71.0, 73.0), year.weightTrend())
    }

    @Test
    fun regressionUsesIntermediateValuesAndFitsInsideScale() {
        val bars = snapshot(StatisticsPeriod.Week, 1 to 70.0, 2 to 70.0, 3 to 76.0).bars(metric)
        val trend = requireNotNull(bars.weightTrend())
        assertEquals(WeightTrend(69.0, 75.0), trend)
        val scale = requireNotNull(bars.weightScale(trend))
        assertTrue(scale.fraction(trend.firstKg) > 0.0)
        assertTrue(scale.fraction(76.0) < 1.0)
    }

    @Test
    fun rollingChoiceReturnsOnDaysAndNeverReplacesMeasurements() {
        val data = snapshot(StatisticsPeriod.Month, -2 to 60.0, -1 to 75.0, 0 to 78.0)
        val line = WeightLine.Rolling
        for (group in listOf(StatisticsInterval.Week, StatisticsInterval.Month)) {
            assertEquals(WeightLine.Trend, line.forInterval(group, WeightLine.Trend))
            assertEquals(WeightLine.None, line.forInterval(group, WeightLine.None))
            assertTrue(data.copy(interval = group).bars(metric, true).all { it.rollingKg == null })
        }
        assertEquals(line, line.forInterval(StatisticsInterval.Day, WeightLine.Trend))
        val bars = data.bars(metric, true)
        assertEquals(71.0, bars.first().rollingKg)
        assertEquals(data.bars(metric), bars.map { it.copy(rollingKg = null) })
    }

    @Test
    fun rollingSegmentsStopAtSevenDaysAndScaleIncludesClippedEdges() {
        val data = snapshot(StatisticsPeriod.Month,
            -2 to 90.0, -1 to 90.0, 0 to 60.0, 3 to 60.0, 6 to 60.0,
            13 to 60.0, 14 to 60.0, 15 to 60.0, 16 to 60.0)
        val bars = data.bars(metric, true)
        val segments = mutableListOf<Pair<Int, Int>>()
        bars.rollingSegments { start, end -> segments.add(start to end) }
        assertEquals(listOf(0 to 3, 3 to 6, 15 to 16), segments)
        val viewport = ChartViewport(bars.size, 1)
        fun scale(i: Float) = requireNotNull(bars.visibleWeightScale(viewport, i, null))
        assertTrue(scale(0f).ticks.first() > 80.0)
        assertTrue(scale(1f).ticks.first() > 78.0)
        assertEquals(ChartScale(60.0, 0.3), scale(15f))
        assertEquals(80.0, bars.first().rollingKg)
        val boundary = listOf(bars.first()) + List(6) { bars[1] } + bars[15]
        boundary.rollingSegments { _, _ -> error("Seven-day gap must break the line") }
    }
}
