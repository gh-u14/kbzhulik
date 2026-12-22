package app.kbzhulik.ui.settings

import app.kbzhulik.domain.GoalStatus
import app.kbzhulik.domain.NutrientMetric
import kotlin.test.Test
import kotlin.test.assertEquals

class CompletedDayExampleTest {
    @Test
    fun progressAndSignsAreIndependent() {
        val example = CompletedDayExample
        for (lines in listOf(false, true)) {
            for (signs in listOf(false, true)) {
                val fractions = NutrientMetric.entries.map { metric ->
                    example.goals(lines)[metric]?.fraction(metric.valueIn(example.totals))
                }
                val statuses = NutrientMetric.entries.map { example.statuses(signs)?.get(it) }
                assertEquals(if (lines) listOf(0.75f, 1f, 1f, null) else List(4) { null }, fractions)
                assertEquals(
                    if (signs) listOf(GoalStatus.FarBelow, GoalStatus.Met, GoalStatus.FarAbove, null)
                    else List(4) { null },
                    statuses,
                )
            }
        }
    }
}
