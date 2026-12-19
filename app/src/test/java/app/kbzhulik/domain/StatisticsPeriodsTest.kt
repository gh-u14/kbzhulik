package app.kbzhulik.domain

import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.Test

class StatisticsPeriodsTest {
    private val today = LocalDate.parse("2024-03-01")
    private val presets = listOf(
        StatisticsPeriod.Last7 to 7L,
        StatisticsPeriod.Last14 to 14L,
        StatisticsPeriod.Last30 to 30L,
        StatisticsPeriod.Last60 to 60L,
        StatisticsPeriod.Last90 to 90L,
    )

    @Test
    fun presetsEndTodayAndCompareWithEqualImmediatelyPrecedingIntervals() {
        val old = StatisticsSelection(StatisticsPeriod.Month, today.minusYears(1))
        for ((period, length) in presets) {
            val selection = old.choose(period, today)
            val window = StatisticsWindow(selection, today)
            assertEquals(today.minusDays(length - 1)..today, window.dates)
            assertEquals(window.dates, window.included)
            assertEquals(length, window.dates.calendarDays())
            assertEquals(length, window.previous!!.calendarDays())
            assertEquals(window.dates.start.minusDays(1), window.previous.endInclusive)
            assertTrue(LocalDate.parse("2024-02-29") in window.dates)
            assertEquals(length.toInt(), window.calculate(emptyMap(), emptyList(), emptyList()).points.size)
            assertEquals(window.previous, selection.moved(-1, today)?.dates)
            assertEquals(selection, selection.moved(-1, today)?.moved(1, today))
            assertNull(selection.moved(1, today))
        }
        assertEquals(LocalDate.parse("2023-12-03"), old.choose(StatisticsPeriod.Last90, today).dates.start)
    }

    @Test
    fun customRangeValidatesInclusiveLengthAndDatesWithoutRestrictingCalendarYear() {
        val one = today..today
        assertTrue(validStatisticsDates(one.start, one.endInclusive, today))
        val max = today.minusDays(364)..today
        assertTrue(validStatisticsDates(max.start, max.endInclusive, today))
        assertFalse(validStatisticsDates(today.minusDays(365), today, today))
        assertFalse(validStatisticsDates(today, today.minusDays(1), today))
        assertFalse(validStatisticsDates(today, today.plusDays(1), today))
        assertFailsWith<IllegalArgumentException> {
            StatisticsSelection(StatisticsPeriod.Custom, today, today.minusDays(365))
        }
        for (range in listOf(one, max)) {
            val selection = StatisticsSelection(StatisticsPeriod.Custom, range.endInclusive, range.start)
            val window = StatisticsWindow(selection, today)
            val data = window.calculate(emptyMap(), emptyList(), emptyList())
            assertEquals(range, data.dates)
            assertEquals(range.calendarDays().toInt(), data.points.size)
            assertEquals(range.start, data.points.first().dates.start)
            assertEquals(range.endInclusive, data.points.last().dates.endInclusive)
            assertEquals(range.calendarDays(), data.previous!!.calendarDays())
            assertEquals(range.start.minusDays(1), data.previous.endInclusive)
            assertEquals(selection, selection.moved(-1, today)?.moved(1, today))
        }
        val year = StatisticsWindow(StatisticsPeriod.Year, today, today.plusYears(1))
            .calculate(emptyMap(), emptyList(), emptyList())
        assertEquals(366, year.days.size)
        assertEquals(29, year.points[1].dates.calendarDays().toInt())
    }

    @Test
    fun bothNutrientsAndWeightUseExactlyTheSelectedAndPreviousDates() = runTest {
        val service = DiaryService(InMemoryDiaryStore())
        val id = service.saveProduct(ProductInput(name = "Тест", kcal = 100.0, protein = 10.0, fat = 0.0, carbs = 5.0))
        val start = LocalDate.parse("2024-02-28")
        val end = today
        val dates = listOf(
            start.minusDays(4) to 800.0, // до предыдущего
            start.minusDays(3) to 100.0,
            start.minusDays(1) to 300.0,
            start to 200.0,
            end to 400.0,
            end.plusDays(1) to 900.0, // будущее
        )
        dates.forEachIndexed { index, (day, grams) ->
            service.addEntry(day.toString(), FoodKind.Product, id, grams)
            service.setWeight(day.toString(), 60.0 + index)
        }
        val selection = StatisticsSelection(StatisticsPeriod.Custom, end, start)
        val data = service.loadStatistics(selection, today.toString())
        assertEquals(start..end, data.included)
        assertEquals(start.minusDays(3)..start.minusDays(1), data.previous)
        assertEquals(3, data.points.size)
        assertEquals(listOf(200.0, null, 400.0), data.points.map { it.nutrients?.kcal })
        assertEquals(listOf(63.0, null, 64.0), data.points.map { it.weightKg })
        assertEquals(2, data.foodDays)
        val kcal = data.nutrients.getValue(NutrientMetric.Calories)
        assertEquals(300.0, kcal.average)
        assertEquals(200.0, kcal.previousAverage)
        assertEquals(100.0, kcal.change)
        assertEquals(2, data.weight.count)
        assertEquals(63.5, data.weight.average)
        assertEquals(61.5, data.weight.previousAverage)
        assertEquals(2.0, data.weight.averageChange)
        assertEquals(start.toString(), data.weight.first?.date)
        assertEquals(end.toString(), data.weight.last?.date)
    }

    @Test
    fun serviceRejectsFutureCustomSelectionAndAllowsSingleDay() = runTest {
        val service = DiaryService(InMemoryDiaryStore())
        val next = today.plusDays(1)
        val error = assertFailsWith<DomainException> {
            service.loadStatistics(StatisticsSelection(StatisticsPeriod.Custom, next, today), today.toString())
        }
        assertEquals(DomainError.InvalidDate, error.error)
        val single = service.loadStatistics(StatisticsSelection(StatisticsPeriod.Custom, today, today), today.toString())
        assertEquals(today..today, single.included)
        assertEquals(today.minusDays(1)..today.minusDays(1), single.previous)
        assertEquals(1, single.points.size)
    }
}
