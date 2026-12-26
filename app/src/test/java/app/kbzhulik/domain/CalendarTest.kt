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
        val dates = service.calendarMarks(february)
        val day = "2024-02-29"
        assertEquals(emptySet(), dates.first().keys)
        val id = service.saveProduct(ProductInput(null, "Вода", 0.0, 0.0, 0.0, 0.0))
        val first = service.addEntry(day, FoodKind.Product, id, 100.0)
        val second = service.addEntry(day, FoodKind.Product, id, 200.0)
        assertEquals(setOf(day), dates.first().keys)
        service.setWeight(day, 75.0)
        assertEquals(setOf(day), dates.first().keys)
        service.deleteEntry(first.id)
        service.deleteEntry(second.id)
        assertEquals(setOf(day), dates.first().keys)
        service.setWeight(day, null)
        assertEquals(emptySet(), dates.first().keys)
    }

    @Test
    fun leapMonthAndRestoredData() = runTest {
        for (day in listOf("2024-01-31", "2024-02-01", "2024-02-29", "2024-03-01")) {
            service.setWeight(day, 75.0)
        }
        val backup = service.exportBackup()
        service.setWeight("2024-02-29", null)
        service.setWeight("2024-02-15", 71.0)
        assertEquals(setOf("2024-02-01", "2024-02-15"), service.calendarMarks(february).first().keys)
        service.importBackup(backup)
        assertEquals(setOf("2024-02-01", "2024-02-29"), service.calendarMarks(february).first().keys)
    }

    @Test
    fun exactThresholdsBeforeRounding() {
        val goals = mapOf(NutrientMetric.Calories to GoalCondition(GoalMode.Range, 100.0, 200.0))
        fun mark(value: Double) = GoalAssessment.calendarMark(goals, Nutrients(value, 0.0, 0.0, 0.0), true)
        for (value in listOf(Math.nextDown(80.0), 80.0, 240.0)) assertEquals(CalendarMark.Major, mark(value))
        for (value in listOf(Math.nextUp(80.0), 81.0, 239.0, Math.nextDown(240.0))) {
            assertEquals(CalendarMark.Minor, mark(value))
        }
        for (value in listOf(100.0, 200.0)) assertEquals(CalendarMark.Met, mark(value))
    }

    @Test
    fun historicalGoalsMidnightAndPriority() = runTest {
        val day = "2024-02-28"
        val next = "2024-02-29"
        val id = service.saveProduct(ProductInput(null, "Каша", 80.0, 11.0, 0.0, 0.0))
        for (date in listOf(day, next)) service.addEntry(date, FoodKind.Product, id, 100.0)
        service.setWeight("2024-02-01", 75.0)
        service.setGoal(NutrientMetric.Calories, GoalCondition(GoalMode.Minimum, lower = 100.0), "2024-01-01")
        service.setGoal(NutrientMetric.Calories, GoalCondition(GoalMode.None), next)
        assertEquals(CalendarMark.Unrated, service.calendarMarks(february, day).first()[day])
        val marks = service.calendarMarks(february, next).first()
        assertEquals(CalendarMark.Major, marks[day])
        assertEquals(CalendarMark.Unrated, marks[next])
        assertEquals(CalendarMark.Unrated, marks["2024-02-01"])
        service.setGoal(NutrientMetric.Protein, GoalCondition(GoalMode.Maximum, upper = 10.0), day)
        val mixed = service.calendarMarks(february, next).first()
        assertEquals(CalendarMark.Major, mixed[day])
        assertEquals(CalendarMark.Minor, mixed[next])
        service.setGoal(NutrientMetric.Protein, GoalCondition(GoalMode.Maximum, upper = 12.0), day)
        assertEquals(CalendarMark.Unrated, service.calendarMarks(february, next).first()[next])
        assertEquals(CalendarMark.Met, service.calendarMarks(february, "2024-03-01").first()[next])
    }

    @Test
    fun localYearBoundary() = runTest {
        val instant = Instant.parse("2025-01-01T01:00:00Z")
        for (zone in listOf("America/Los_Angeles", "Asia/Yekaterinburg")) {
            service.setWeight(DateKeys.today(Clock.fixed(instant, ZoneId.of(zone))), 75.0)
        }
        assertEquals(setOf("2024-12-31"), service.calendarMarks(YearMonth.of(2024, 12)).first().keys)
        assertEquals(setOf("2025-01-01"), service.calendarMarks(YearMonth.of(2025, 1)).first().keys)
    }

    @Test
    fun goalStatisticsAcrossMonthsAndFilters() = runTest {
        val first = "2024-02-28"
        val leap = "2024-02-29"
        val today = "2024-03-02"
        val dates = february.atDay(27)..february.plusMonths(1).atDay(2)
        val food = service.saveProduct(ProductInput(null, "Каша", 80.0, 12.0, 0.0, 0.0))
        for (day in listOf(first, leap, today)) service.addEntry(day, FoodKind.Product, food, 100.0)
        service.setWeight("2024-03-01", 70.0)
        service.setWeight("2024-02-26", 71.0)
        service.setGoal(NutrientMetric.Calories, GoalCondition(GoalMode.Minimum, lower = 100.0), first)
        service.setGoal(NutrientMetric.Calories, GoalCondition(GoalMode.Minimum, lower = 85.0), leap)
        service.setGoal(NutrientMetric.Protein, GoalCondition(GoalMode.Maximum, upper = 10.0), first)
        service.setGoal(NutrientMetric.Protein, GoalCondition(GoalMode.Maximum, upper = 12.0), leap)
        val all = service.goalMarks(dates, today)
        val calendar = service.calendarMarks(february, today).first() +
            service.calendarMarks(february.plusMonths(1), today).first()
        assertEquals(calendar.filterKeys { java.time.LocalDate.parse(it) in dates }, all)
        assertEquals(setOf(first, leap, "2024-03-01", today), all.keys)
        for (metric in NutrientMetric.entries) {
            val marks = service.goalMarks(dates, today, metric)
            assertEquals(all.keys, marks.keys)
            assertEquals(CalendarMark.Unrated, marks["2024-03-01"])
            when (metric) {
                NutrientMetric.Calories -> {
                    assertEquals(CalendarMark.Major, marks[first])
                    assertEquals(CalendarMark.Minor, marks[leap])
                    assertEquals(CalendarMark.Unrated, marks[today])
                }
                NutrientMetric.Protein -> {
                    assertEquals(CalendarMark.Major, marks[first])
                    assertEquals(CalendarMark.Met, marks[leap])
                    assertEquals(CalendarMark.Met, marks[today])
                }
                else -> assertEquals(setOf(CalendarMark.Unrated), marks.values.toSet())
            }
        }
        assertEquals(mapOf(leap to CalendarMark.Minor), service.goalMarks(february.atEndOfMonth()..february.atEndOfMonth(), today))
    }
}
