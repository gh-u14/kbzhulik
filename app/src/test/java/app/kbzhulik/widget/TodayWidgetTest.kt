package app.kbzhulik.widget

import app.kbzhulik.domain.*
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class TodayWidgetTest {
    @Test fun backgroundTransparencyCoversFullRange() {
        assertEquals(255, widgetBackgroundAlpha(0))
        assertEquals(128, widgetBackgroundAlpha(50))
        assertEquals(0, widgetBackgroundAlpha(100))
        assertEquals(101, (0..100).map(::widgetBackgroundAlpha).distinct().size)
    }

    @Test fun emptyDayShowsZerosWithOnlyConfiguredTracks() {
        val goals = mapOf(NutrientMetric.Protein to GoalCondition(GoalMode.Minimum, lower = 100.0))
        val items = widgetMetrics(Nutrients.Zero, goals)
        assertEquals(List(4) { "0" }, items.map { it.text })
        assertEquals(listOf(null, 0f, null, null), items.map { it.progress })
    }

    @Test fun usesUnroundedValuesForProgressAndCapsAtGoal() {
        val goals = mapOf(
            NutrientMetric.Calories to GoalCondition(GoalMode.Maximum, upper = 2000.0),
            NutrientMetric.Carbs to GoalCondition(GoalMode.Range, 100.0, 200.0),
        )
        val items = widgetMetrics(Nutrients(999.6, 12.35, 1000.7, 210.0), goals)
        assertEquals(listOf("1000", "12,4", "1001", "210"), items.map { it.text })
        assertEquals(listOf(0.4998f, null, null, 1f), items.map { it.progress })
    }

    @Test fun nextLocalDayRespectsClockChanges() {
        for ((date, hours) in listOf("2026-03-29" to 23L, "2026-10-25" to 25L)) {
            val now = LocalDate.parse(date).atStartOfDay(ZoneId.of("Europe/Berlin"))
            assertEquals(hours, Duration.between(now.toInstant(), Instant.ofEpochMilli(nextMidnight(now))).toHours())
        }
    }
}
