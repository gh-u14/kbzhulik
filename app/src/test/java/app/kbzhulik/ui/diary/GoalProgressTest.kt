package app.kbzhulik.ui.diary

import app.kbzhulik.R
import app.kbzhulik.domain.*
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test

class GoalProgressTest {
    private val maximum = GoalCondition(GoalMode.Maximum, upper = 100.0)
    private val range = GoalCondition(GoalMode.Range, lower = 75.0, upper = 100.0)

    @Test
    fun diaryLinesUseTheSameScaleThroughoutAnimation() {
        val start = Nutrients.Zero
        val end = Nutrients(200.0, 0.0, 0.0, 0.0)
        val frame = interpolateTotals(start, end, 0.25f)
        for (condition in listOf(maximum, range, GoalCondition(GoalMode.Minimum, lower = 100.0))) {
            assertEquals(0.5f, condition.fraction(frame.kcal))
            assertEquals(goalProgress(condition, frame.kcal, false).fraction, condition.fraction(frame.kcal))
            assertEquals(1f, condition.fraction(end.kcal))
            assertEquals(0f, condition.fraction(null))
        }
        assertNull(GoalCondition(GoalMode.None).fraction(frame.kcal))
    }

    @Test
    fun cardSignsMatchDiaryForSelectedDate() {
        for (condition in listOf(maximum, range, GoalCondition(GoalMode.Minimum, lower = 100.0), GoalCondition(GoalMode.None))) {
            for (completed in listOf(true, false)) {
                for (value in listOf(null, 0.0, 95.0, 100.0, 105.0, 119.9, 120.0, 150.0)) {
                    val expected = GoalAssessment.status(condition, value ?: 0.0, value != null, completed)
                    assertEquals(expected, goalProgress(condition, value, completed).status)
                }
            }
        }
    }

    @Test
    fun minimumCapsFillAndKeepsSurplus() {
        val minimum = GoalCondition(GoalMode.Minimum, lower = 100.0)
        assertEquals(GoalProgress(0.5f, null, R.string.goals_to_min, 50.0), goalProgress(minimum, 50.0, false))
        assertEquals(R.string.goals_min_met, goalProgress(minimum, 100.0, false).message)
        assertEquals(GoalProgress(1f, null, R.string.goals_over_min, 7.0, GoalStatus.Met), goalProgress(minimum, 107.0, false))
    }

    @Test
    fun rangeIncludesBothEndsAndMarksLowerBound() {
        assertEquals(GoalProgress(0.5f, 0.75f, R.string.goals_to_range, 25.0), goalProgress(range, 50.0, false))
        for (value in listOf(75.0, 100.0)) {
            assertEquals(R.string.goals_in_range, goalProgress(range, value, false).message)
        }
        assertEquals(GoalProgress(1f, 0.75f, R.string.goals_over_range, 20.0, GoalStatus.FarAbove), goalProgress(range, 120.0, true))
        assertEquals(1f, goalProgress(range.copy(lower = 100.0), 100.0, false).marker)
    }

    @Test
    fun maximumDependsOnDateAndUnroundedTotal() {
        assertEquals(GoalProgress(0.88f, null, R.string.goals_to_limit, 12.0), goalProgress(maximum, 88.0, false))
        assertEquals(R.string.goals_limit_met, goalProgress(maximum, 88.0, true).message)
        assertEquals(R.string.goals_at_limit, goalProgress(maximum, 100.0, false).message)
        assertEquals(R.string.goals_over_limit, goalProgress(maximum, 100.001, true).message)
    }

    @Test
    fun noFoodDiffersFromFoodWithZeroForOneMetric() {
        for (weight in listOf(null, WeightRecord("2026-12-11", 70.0, 0L))) {
            val totals = DayData(emptyList(), weight).goalTotals()
            assertNull(totals)
            assertEquals(R.string.goals_no_food, goalProgress(maximum, totals?.fat, true).message)
        }
        assertEquals(R.string.goals_limit_met, goalProgress(maximum, 0.0, true).message)
    }

    @Test
    fun disablingOrChangingGoalRecomputesScale() {
        assertEquals(0.5f, goalProgress(maximum, 50.0, false).fraction)
        assertEquals(1f, goalProgress(maximum.copy(upper = 50.0), 50.0, false).fraction)
        assertEquals(GoalProgress(0f, null, R.string.goals_unset), goalProgress(GoalCondition(GoalMode.None), 50.0, false))
    }
}
