package app.kbzhulik.ui.diary

import app.kbzhulik.domain.GoalCondition
import app.kbzhulik.domain.GoalMode
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

class VisibleScaleTest {
    private fun bars(vararg values: Double?) = values.mapIndexed { i, value ->
        ChartBar(LocalDate.of(2026, 1, 1).plusDays(i.toLong()), value, null, false)
    }

    @Test
    fun peakLeavesAndReturnsAtFractionalOffsets() {
        val series = bars(900.0, 10.0, 20.0, 800.0)
        val window = ChartViewport(series.size, 2)
        fun scale(offset: Float) = series.slice(window.visible(offset)).nutrientScale()
        assertEquals(900.0, scale(0.99f).ticks.first())
        assertEquals(listOf(20.0, 10.0, 0.0), scale(1f).ticks)
        assertEquals(800.0, scale(1.01f).ticks.first())
        assertEquals(scale(0f), scale(0.5f))
        assertEquals(1..3, ChartViewport(4, 3).visible(1f))
    }

    @Test
    fun visibleGoalAndEnabledAverageCanRaiseCeilingIndependently() {
        val series = bars(null, 10.0).toMutableList()
        series[0] = series[0].copy(goal = GoalCondition(GoalMode.Minimum, lower = 70.0))
        assertEquals(80.0, series.nutrientScale().ticks.first())
        assertEquals(70.0, series.nutrientScale(false).ticks.first())
        val visible = series.slice(ChartViewport(2, 1).visible(1f))
        assertEquals(10.0, visible.nutrientScale().ticks.first())
        assertEquals(120.0, visible.nutrientScale(average = 120.0).ticks.first())
    }

    @Test
    fun onlyVisiblePartOfPeriodTrendExpandsFlatWindow() {
        val series = bars(150.0, 70.0, 70.0, 70.0)
        val window = ChartViewport(4, 2)
        val flat = requireNotNull(series.visibleWeightScale(window, 2f, null))
        assertEquals(ChartScale(70.0, 0.3), flat)
        val trend = requireNotNull(series.weightTrend())
        val scale = requireNotNull(series.visibleWeightScale(window, 2f, trend))
        assertTrue(scale.ticks.first() < trend.firstKg)
        assertTrue(scale.ticks.last() < trend.lastKg)
        assertTrue(scale.ticks.first() > (trend.firstKg + trend.lastKg) / 2)
        assertTrue(requireNotNull(series.visibleWeightScale(window, 0f, null)).ticks.first() > 150)
    }

    @Test
    fun gapUsesConnectingSegmentAndOuterEmptySlotsStayScrollable() {
        val series = bars(null, 60.0, null, null, null, 80.0, null)
        val window = ChartViewport(series.size, 1)
        for (trend in listOf(null, series.weightTrend())) {
            assertNull(series.visibleWeightScale(window, 0f, trend))
            assertNull(series.visibleWeightScale(window, 6f, trend))
            assertEquals(ChartScale(70.0, 3.0), series.visibleWeightScale(window, 3f, trend))
        }
        assertEquals(ChartScale(60.0, 0.3), series.visibleWeightScale(window, 1f, null))
        assertNull(bars(null).visibleWeightScale(ChartViewport(1, 1), 0f, null))
    }
}
