package app.kbzhulik.ui.diary

import app.kbzhulik.domain.GoalCondition
import app.kbzhulik.domain.GoalMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GoalLinePreviewTest {
    @Test
    fun bothStylesShowTheSameWeekAndScaleWithValuesOnBothSidesOfTheLimit() {
        val bars = goalExampleBars
        assertEquals(7, bars.size)
        assertTrue(bars.zipWithNext().all { (a, b) -> a.date.plusDays(1) == b.date })
        assertTrue(bars.all { !it.mixed && it.goal == GoalCondition(GoalMode.Maximum, upper = 2000.0) })
        val values = bars.map { requireNotNull(it.value) }
        assertTrue(values.min() < 2000 && values.max() > 2000)
        assertEquals(bars.nutrientScale(false), bars.nutrientScale(true))
    }
}
