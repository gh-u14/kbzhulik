package app.kbzhulik.ui.diary

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import app.kbzhulik.domain.*
import app.kbzhulik.ui.theme.KbzhulikTheme
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test

class StatisticsChartGestureTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun swipesDoNotSelectAndAdjacentTapsUseTheScrolledDates() {
        val today = LocalDate.parse("2026-12-20")
        val range = StatisticsSelection(StatisticsPeriod.Custom, today, today.minusDays(364))
        val data = StatisticsWindow(range, today).calculate(
            mapOf(today.toString() to Nutrients.Zero.copy(kcal = 4200.0)), emptyList(), emptyList(),
        )
        val viewport = ChartViewport(365, 60)
        var first by mutableIntStateOf(viewport.lastStart)
        var selected by mutableIntStateOf(364)
        lateinit var page: androidx.compose.foundation.ScrollState
        ui.setContent {
            KbzhulikTheme {
                page = rememberScrollState()
                Column(Modifier.width(300.dp).verticalScroll(page)) {
                    StatisticsChart(
                        data, StatisticsMetric.Calories, true, selected, true, false, {}, WeightLine.None, {},
                        viewport, first, { first = it }, {}, { selected = it }, {},
                    )
                    Spacer(Modifier.height(800.dp))
                }
            }
        }
        val plot = ui.onNodeWithTag("statisticsPlot")
        plot.performTouchInput { swipeRight() }
        ui.runOnIdle {
            assertTrue(first < viewport.lastStart)
            assertEquals(364, selected)
        }
        for (i in 28..29) {
            plot.performTouchInput { click(Offset((i + 0.5f) * width / 60, centerY)) }
            ui.runOnIdle { assertEquals(first + i, selected) }
        }
        plot.performTouchInput { swipeUp() }
        ui.runOnIdle {
            assertTrue(page.value > 0)
            assertEquals(first + 29, selected)
        }
    }
}
