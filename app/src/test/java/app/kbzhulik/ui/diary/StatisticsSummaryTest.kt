package app.kbzhulik.ui.diary

import app.kbzhulik.domain.*
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import org.junit.Test

class StatisticsSummaryTest {
    private val service = DiaryService(InMemoryDiaryStore())
    private val product = ProductInput(name = "Тест", kcal = 100.0, protein = 10.0, fat = 0.0, carbs = 5.0)

    @Test
    fun currentWeekUsesMatchingDaysAndMatchesChartAndDiary() = runTest {
        val id = service.saveProduct(product)
        val today = "2026-06-02"
        for ((date, portion) in listOf(
            "2026-05-25" to 50.0, "2026-05-26" to 150.0, "2026-05-27" to 500.0,
            "2026-06-01" to 100.0, today to 200.0,
        )) service.addEntry(date, FoodKind.Product, id, portion)
        val data = service.loadStatistics(today, StatisticsPeriod.Week, today)
        assertEquals("01.06.2026 – 02.06.2026", data.included?.summaryDates())
        assertEquals("25.05.2026 – 26.05.2026", data.previous?.summaryDates())
        val stats = data.nutrients.getValue(NutrientMetric.Calories)
        assertEquals(100.0, stats.previousAverage)
        assertEquals(150.0, stats.average)
        assertEquals(50.0, stats.change)
        val bars = data.bars(StatisticsMetric.Calories).filter { it.value != null }
        assertEquals(stats.average, bars.mapNotNull { it.value }.average())
        for (bar in bars) {
            val day = service.loadDay(DateKeys.format(bar.date))
            assertEquals(Nutrition.summarize(day.entries).kcal, bar.value)
        }
    }

    @Test
    fun mondayWithoutPreviousFoodAndWithOneWeighing() = runTest {
        val date = "2026-06-01"
        service.addEntry(date, FoodKind.Product, service.saveProduct(product), 100.0)
        service.setWeight(date, 70.5)
        val data = service.loadStatistics(date, StatisticsPeriod.Week, date)
        assertEquals("01.06.2026", data.included?.summaryDates())
        assertEquals("25.05.2026", data.previous?.summaryDates())
        assertNull(data.nutrients.getValue(NutrientMetric.Protein).change)
        assertNull(data.nutrients.getValue(NutrientMetric.Protein).goals.fraction)
        assertEquals(service.loadDay(date).weight, data.weight.first)
        assertEquals(data.weight.average, data.bars(StatisticsMetric.Weight).first().value)
        assertNull(data.weight.change)
    }

    @Test
    fun changeRoundsMagnitudeBeforeApplyingSign() {
        assertEquals("−3", StatisticsMetric.Calories.signedChange(-2.5))
        assertEquals("+2,5", StatisticsMetric.Protein.signedChange(2.5))
        assertEquals("−0,1", StatisticsMetric.Weight.signedChange(-0.1))
        assertEquals("0,0", StatisticsMetric.Fat.signedChange(-0.01))
    }
}
