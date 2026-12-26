package app.kbzhulik.ui.diary

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import app.kbzhulik.domain.*
import app.kbzhulik.domain.ThemeMode
import app.kbzhulik.ui.theme.KbzhulikTheme
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test

class StatisticsChartGestureTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun foodChartShowsThirtyDaysAndKeepsSelectedDate() {
        val start = LocalDate.of(2026, 10, 1)
        val day = FoodDay(start.plusDays(30), 1, 150.0, Nutrients(270.0, 10.0, 5.0, 20.0))
        val data = FoodStatistics("Рис", start, 31, listOf(day))
        var metric by mutableStateOf<StatisticsMetric?>(null)
        var opened: String? = null
        ui.setContent {
            KbzhulikTheme {
                FoodChart(data, metric, { metric = it }, { opened = it })
            }
        }
        ui.onNodeWithText("На экране: 30").assertIsDisplayed()
        ui.onNodeWithText("150,0 г").assertIsDisplayed()
        ui.onNodeWithText("ккал").performClick()
        ui.onNodeWithText("270 ккал").performClick()
        ui.runOnIdle { assertEquals("2026-10-31", opened) }
        ui.onNodeWithContentDescription("Предыдущая точка").performClick()
        ui.onNodeWithText("Нет записей").assertIsDisplayed()
    }

    private fun bounds(text: String) = ui.onNodeWithText(text, useUnmergedTree = true).apply {
        val layouts = mutableListOf<TextLayoutResult>()
        performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertTrue(!layouts.single().hasVisualOverflow, text)
    }.getUnclippedBoundsInRoot()

    @Test
    fun frequencyColumnsStayAlignedOnNarrowCards() {
        val today = LocalDate.parse("2026-12-20")
        val longName = "Овсяная каша с яблоками и корицей"
        val foods = listOf(365, 123, 80, 52, 9, 1).mapIndexed { index, days ->
            FoodFrequency(FoodRef(FoodKind.Product, "$index"), if (index == 0) longName else "Еда $index", days, 365)
        }
        var dark by mutableStateOf(false)
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                KbzhulikTheme(palette = ThemeMode.System.palette(dark)) {
                    Column(Modifier.width(280.dp).verticalScroll(rememberScrollState())) {
                        FrequencyRanking(foods, emptyList(), today.minusDays(364)..today)
                    }
                }
            }
        }
        fun checkRow(name: String, days: Int, percent: String) {
            val label = bounds(name)
            val count = bounds(days.toString())
            val share = bounds(percent)
            val layouts = mutableListOf<TextLayoutResult>()
            ui.onNodeWithText(days.toString(), useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val line = layouts.single()
            assertEquals(line.size.width.toFloat(), line.getLineLeft(0) + line.getLineRight(0), 1f)
            assertEquals(label.top, count.top)
            assertEquals(count.top, share.top)
            assertTrue(label.right < count.left && count.right < share.left)
            assertEquals(bounds("из 365 дней").left, count.left)
            assertEquals(bounds("из 365 дней").right, count.right)
            assertEquals(bounds("%").right, share.right)
        }
        for (theme in listOf(false, true)) {
            ui.runOnIdle { dark = theme }
            assertEquals(bounds("Название").top, bounds("из 365 дней").top)
            assertEquals(bounds("Название").top, bounds("%").top)
            assertEquals(bounds("Название").left, bounds(longName).left)
            checkRow(longName, 365, "100")
            assertTrue(bounds(longName).bottom > bounds("365").bottom)
            checkRow("Еда 4", 9, "2,5")
            ui.onNodeWithText("Еда 5").assertDoesNotExist()
            ui.onNodeWithText("Показать все (6)").performScrollTo().performClick()
            checkRow("Еда 5", 1, "0,3")
            ui.onNodeWithText("По продуктам").performScrollTo().performClick().assertIsSelected()
            ui.onNodeWithText("Не удалось определить продукты за этот период.").assertExists()
            ui.onNodeWithText("Как в дневнике").performScrollTo().performClick().assertIsSelected()
            ui.onNodeWithText("Еда 5").assertExists()
            ui.onNodeWithText("Свернуть").performScrollTo().performClick()
            ui.onNodeWithText("Еда 5").assertDoesNotExist()
        }
    }

    @Test
    fun sourceColumnsStayAlignedOnNarrowCards() {
        val today = LocalDate.parse("2026-12-20")
        val longName = "Овсяная каша с яблоками и корицей"
        val sources = listOf(89.5, 10.1, 0.1, 0.1, 0.1, 0.1).mapIndexed { index, percent ->
            NutrientSource(FoodRef(FoodKind.Product, "$index"), when (index) {
                0 -> longName
                1 -> "Рис"
                else -> "Еда $index"
            }, if (index == 0) 1234567.8 else index.toDouble(), percent / 100)
        }
        var dark by mutableStateOf(false)
        var metric by mutableStateOf(StatisticsMetric.Calories)
        var single by mutableStateOf(false)
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                KbzhulikTheme(palette = ThemeMode.System.palette(dark)) {
                    Column(Modifier.width(280.dp).verticalScroll(rememberScrollState())) {
                        SourceRanking("Источники", if (single) listOf(sources.first().copy(fraction = 1.0)) else sources,
                            metric, today..today)
                    }
                }
            }
        }
        for (theme in listOf(false, true)) {
            for (choice in StatisticsMetric.entries.filter { it.nutrient != null }) {
                ui.runOnIdle { dark = theme; metric = choice; single = false }
                val unit = if (choice == StatisticsMetric.Calories) "ккал" else "г"
                fun amount(index: Int) = bounds(choice.format(sources[index].amount))
                ui.onNodeWithText("Абсолютные").assertIsSelected()
                ui.onNodeWithText("Относительные").performScrollTo().performClick().assertIsSelected()
                val first = amount(0)
                val share = bounds("89,5")
                assertEquals(bounds("Название").top, bounds(unit).top)
                assertEquals(bounds(unit).top, bounds("%").top)
                assertEquals(bounds("Название").left, bounds(longName).left)
                assertEquals(bounds(unit).right, first.right)
                assertEquals(bounds("%").right, share.right)
                assertTrue(bounds(unit).bottom < first.top)
                assertEquals(bounds(longName).top, first.top)
                assertEquals(first.top, share.top)
                assertTrue(bounds(longName).right < first.left && first.right < share.left)
                assertEquals(first.right, amount(1).right)
                assertEquals(share.right, bounds("10,1").right)
                ui.onNodeWithText("Еда 5").assertDoesNotExist()
                ui.onNodeWithText("Показать все (6)").performScrollTo().performClick()
                assertEquals(first.right, amount(5).right)
                ui.onNodeWithText("Свернуть").performScrollTo().performClick()
                ui.onNodeWithText("Относительные").assertIsSelected()
                ui.onNodeWithText("Абсолютные").performScrollTo().performClick()
                ui.runOnIdle { single = true }
                assertEquals(amount(0).top, bounds("100").top)
            }
        }
    }

    @Test
    fun macroChartFitsNarrowCardsWithLargeText() {
        var dark by mutableStateOf(false)
        var shares by mutableStateOf<MacroShares?>(null)
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                KbzhulikTheme(palette = ThemeMode.System.palette(dark)) {
                    Column(Modifier.width(280.dp).verticalScroll(rememberScrollState())) {
                        CalorieCharts(shares?.let { CalorieSplit(1500.0, 500.0) }, shares, "2145", goalFraction = 0.75f)
                    }
                }
            }
        }
        for (theme in listOf(false, true)) {
            ui.runOnIdle { dark = theme; shares = MacroShares(0.001, 0.25, 0.749) }
            for (text in listOf("2145", "ккал", "Белки", "Жиры", "Углеводы", "0,1\u00a0%", "25\u00a0%", "74,9\u00a0%",
                "Словарь", "Ручной ввод", "1500\u00a0ккал · 75\u00a0%", "500\u00a0ккал · 25\u00a0%")) {
                val layouts = mutableListOf<TextLayoutResult>()
                ui.onNodeWithText(text, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
                    .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                assertTrue(!layouts.single().hasVisualOverflow, text)
            }
            ui.runOnIdle { shares = MacroShares(1.0, 0.0, 0.0) }
            ui.onNodeWithText("100\u00a0%").performScrollTo().assertIsDisplayed()
            ui.runOnIdle { shares = null }
            ui.onNodeWithText("Нет данных о БЖУ за этот период").assertIsDisplayed()
            ui.onNodeWithText("Нет данных о калориях за этот период").performScrollTo().assertIsDisplayed()
            ui.onNodeWithText("2145").assertDoesNotExist()
        }
    }

    @Test
    fun intervalTabsFitAndSwitchOnNarrowChartsWithLargeText() {
        val today = LocalDate.parse("2026-12-20")
        val range = StatisticsSelection(StatisticsPeriod.Custom, today, today.minusDays(59))
        val data = StatisticsWindow(range, today).calculate(
            mapOf(today.toString() to Nutrients(420.0, 20.0, 12.0, 60.0)),
            listOf(WeightRecord(today.toString(), 70.0, 1)), emptyList(),
        )
        var interval by mutableStateOf(StatisticsInterval.Day)
        var metric by mutableStateOf(StatisticsMetric.Calories)
        var dark by mutableStateOf(false)
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                KbzhulikTheme(palette = ThemeMode.System.palette(dark)) {
                    Column(Modifier.width(280.dp).verticalScroll(rememberScrollState())) {
                        val grouped = data.copy(interval = interval)
                        val viewport = ChartViewport(grouped.points.size, 30)
                        StatisticsChart(
                            grouped, metric, true, grouped.points.lastIndex, true, false, {}, WeightLine.None, {},
                            viewport, viewport.lastStart, {}, {}, {}, {}, onInterval = { interval = it },
                        )
                    }
                }
            }
        }
        val tabs = mapOf(
            "Неделя" to StatisticsInterval.Week,
            "Месяц" to StatisticsInterval.Month,
            "День" to StatisticsInterval.Day,
        )
        for (theme in listOf(false, true)) {
            for (item in listOf(StatisticsMetric.Calories, StatisticsMetric.Weight)) {
                ui.runOnIdle { dark = theme; metric = item }
                for ((label, expected) in tabs) {
                    ui.onNodeWithText(label).assertIsDisplayed().performClick().assertIsSelected()
                    ui.runOnIdle { assertEquals(expected, interval) }
                    val layouts = mutableListOf<TextLayoutResult>()
                    ui.onNodeWithText(label, useUnmergedTree = true)
                        .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                    assertTrue(!layouts.single().hasVisualOverflow)
                }
            }
        }
    }

    @Test
    fun weightModesFitOneRowAndExposeSelectionAndTooltips() {
        var dark by mutableStateOf(false)
        var interval by mutableStateOf(StatisticsInterval.Day)
        var selected by mutableStateOf(WeightLine.None)
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                KbzhulikTheme(palette = ThemeMode.System.palette(dark)) {
                    Column(Modifier.width(160.dp)) {
                        WeightLineSelector(interval, selected.forInterval(interval, WeightLine.None)) { selected = it }
                    }
                }
            }
        }
        val labels = listOf("Без линии", "Тренд", "Среднее за 7 дней")
        for (theme in listOf(false, true)) {
            ui.runOnIdle { dark = theme }
            val buttons = labels.map { ui.onNodeWithContentDescription(it) }
            val top = buttons.first().getUnclippedBoundsInRoot().top
            for ((index, button) in buttons.withIndex()) {
                button.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                assertEquals(top, button.getUnclippedBoundsInRoot().top)
                button.performClick().assertIsSelected()
                buttons.filter { it != button }.forEach { it.assertIsNotSelected() }
                button.performTouchInput { longClick() }
                ui.onNodeWithText(labels[index]).assertIsDisplayed()
                ui.mainClock.advanceTimeBy(2000)
            }
            for (group in listOf(StatisticsInterval.Week, StatisticsInterval.Month)) {
                ui.runOnIdle { interval = group }
                buttons.first().assertIsSelected()
                buttons[1].assertIsDisplayed()
                buttons.last().assertDoesNotExist()
            }
            ui.runOnIdle { interval = StatisticsInterval.Day }
            buttons.last().assertIsSelected()
        }
    }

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
                        viewport, first, { first = it }, {}, { selected = it }, {}, onInterval = {},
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
