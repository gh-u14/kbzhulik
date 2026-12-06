package app.kbzhulik.domain

import java.time.Clock
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class CalendarTest {
    private val service = DiaryService(InMemoryDiaryStore())
    private val february = YearMonth.of(2024, 2)

    @Test
    fun singleMarkUntilLastSourceIsRemoved() = runTest {
        val dates = service.filledDates(february)
        val day = "2024-02-29"
        assertEquals(emptySet(), dates.first())
        val id = service.saveProduct(ProductInput(null, "Вода", 0.0, 0.0, 0.0, 0.0))
        val first = service.addEntry(day, FoodKind.Product, id, 100.0)
        val second = service.addEntry(day, FoodKind.Product, id, 200.0)
        assertEquals(setOf(day), dates.first())
        service.setWeight(day, 75.0)
        assertEquals(setOf(day), dates.first())
        service.deleteEntry(first.id)
        service.deleteEntry(second.id)
        assertEquals(setOf(day), dates.first())
        service.setWeight(day, null)
        assertEquals(emptySet(), dates.first())
    }

    @Test
    fun leapMonthAndRestoredData() = runTest {
        for (day in listOf("2024-01-31", "2024-02-01", "2024-02-29", "2024-03-01")) {
            service.setWeight(day, 75.0)
        }
        val backup = service.exportBackup()
        service.setWeight("2024-02-29", null)
        service.setWeight("2024-02-15", 71.0)
        assertEquals(setOf("2024-02-01", "2024-02-15"), service.filledDates(february).first())
        service.importBackup(backup)
        assertEquals(setOf("2024-02-01", "2024-02-29"), service.filledDates(february).first())
    }

    @Test
    fun localYearBoundary() = runTest {
        val instant = Instant.parse("2025-01-01T01:00:00Z")
        for (zone in listOf("America/Los_Angeles", "Asia/Yekaterinburg")) {
            service.setWeight(DateKeys.today(Clock.fixed(instant, ZoneId.of(zone))), 75.0)
        }
        assertEquals(setOf("2024-12-31"), service.filledDates(YearMonth.of(2024, 12)).first())
        assertEquals(setOf("2025-01-01"), service.filledDates(YearMonth.of(2025, 1)).first())
    }
}
