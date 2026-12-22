package app.kbzhulik.ui.diary

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import app.kbzhulik.R
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodLabel
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.ui.common.FoodCard
import app.kbzhulik.ui.theme.KbzhulikTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FoodLabelsTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun labelsShareTheCardNodeAndDisappearWhenHidden() {
        val name = "Запеканка с орехами и сухофруктами"
        val values = Nutrients(410.0, 20.0, 15.0, 30.0)
        val food = FoodSummary(FoodKind.Recipe, "1", name, false, null, values)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val titles = listOf(R.string.label_protein, R.string.label_fat, R.string.label_carbs,
            R.string.label_high_calorie).map { context.getString(it) }
        val labels = listOf(FoodLabel.Protein, FoodLabel.Fat, FoodLabel.Carbs, FoodLabel.HighCalorie)
        var kind by mutableStateOf(FoodKind.Recipe)
        var diary by mutableStateOf(false)
        var count by mutableStateOf(0)
        ui.setContent {
            KbzhulikTheme(darkTheme = diary, coloredFoodLabels = kind == FoodKind.Recipe) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.6f)) {
                    Box(Modifier.width(250.dp)) {
                        val shown = labels.take(count).toSet()
                        if (diary) EntryCard(name, 100.0, values, compact = true, labels = shown, onEdit = {})
                        else FoodCard(food.copy(kind = kind), name, {}, shown)
                    }
                }
            }
        }
        fun bounds(text: String) = ui.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        for (cardKind in listOf(FoodKind.Product, FoodKind.Recipe, null)) {
            for (size in listOf(0, 1, 2, 3, 4, 0)) {
                ui.runOnIdle {
                    diary = cardKind == null
                    kind = cardKind ?: FoodKind.Recipe
                    count = size
                }
                ui.onNodeWithText(name).assertIsDisplayed()
                titles.take(size).forEach { ui.onNode(hasText(name) and hasText(it)).assertIsDisplayed() }
                titles.drop(size).forEach { ui.onNodeWithText(it).assertDoesNotExist() }
                if (cardKind != null) {
                    val calories = bounds(if (size == 0) "410 ккал / 100 г" else "· 410 ккал / 100 г")
                    val title = bounds(name)
                    assertTrue(title.bottom <= calories.top)
                    if (size == 0) assertEquals(title.left, calories.left, 1f)
                    var left = title.left
                    for (label in titles.take(size)) {
                        val icon = bounds(label)
                        assertTrue(icon.left >= left && icon.right < calories.left)
                        assertEquals(calories.center.y, icon.center.y, 1f)
                        left = icon.right
                    }
                }
            }
        }
    }

    @Test
    fun statisticsButtonIsIndependentInBothCardLayouts() {
        var compact by mutableStateOf(true)
        var opens = 0
        val name = "Запеканка с орехами, сухофруктами и шоколадной глазурью"
        ui.setContent {
            KbzhulikTheme {
                Box(Modifier.width(280.dp)) {
                    EntryCard(
                        name, 100.0, Nutrients.Zero, compact,
                        onEdit = { error("edit") }, onDelete = { error("delete") },
                        onSelect = { error("select") }, onStatistics = { opens++ },
                    )
                }
            }
        }
        for (layout in listOf(true, false)) {
            ui.runOnIdle { compact = layout }
            ui.onNodeWithContentDescription("Статистика · $name").assertIsDisplayed().performClick()
        }
        ui.runOnIdle { assertEquals(2, opens) }
    }

    @Test
    fun compactCardFitsThreeLinesAtLargeFontScale() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val short = "Рис"
        val long = "Запеканка с орехами, сухофруктами и шоколадной глазурью"
        val full = FoodLabel.entries.toSet() - FoodLabel.LowCalorie
        var dark by mutableStateOf(false)
        var marked by mutableStateOf(false)
        var edits = 0
        var deletes = 0
        ui.setContent {
            KbzhulikTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.6f)) {
                    Box(Modifier.width(250.dp)) {
                        EntryCard(
                            if (marked) long else short, 125.5, Nutrients(512.6, 24.5, 12.3, 44.2),
                            compact = true, labels = if (marked) full else emptySet(),
                            onEdit = { edits++ }, onDelete = { deletes++ },
                        )
                    }
                }
            }
        }
        fun line(text: String, truncated: Boolean = false) = ui.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
                val results = mutableListOf<TextLayoutResult>()
                assertTrue(getLayout(results))
                val layout = results.single()
                assertEquals(1, layout.lineCount)
                assertEquals(truncated, layout.isLineEllipsized(0))
                if (!truncated) assertTrue(!layout.hasVisualOverflow)
            }.fetchSemanticsNode().boundsInRoot

        for (theme in listOf(false, true)) {
            for (show in listOf(false, true)) {
                ui.runOnIdle { dark = theme; marked = show }
                val title = line(if (show) long else short, truncated = show)
                val portion = line(if (show) "· 126 г · 513 ккал" else "126 г · 513 ккал")
                val macros = line("24,5 / 12,3 / 44,2")
                assertTrue(title.bottom <= portion.top && portion.bottom <= macros.top)
                if (show) {
                    val lastIcon = ui.onNodeWithText(context.getString(R.string.label_high_calorie),
                        useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                    assertTrue(lastIcon.right < portion.left)
                    assertEquals(lastIcon.center.y, portion.center.y, 1f)
                } else {
                    assertEquals(macros.left, portion.left, 0f)
                }
            }
        }
        ui.onNodeWithText(long).performClick()
        ui.onNodeWithContentDescription(context.getString(R.string.delete)).performClick()
        ui.runOnIdle {
            assertEquals(1, edits)
            assertEquals(1, deletes)
        }
    }

    @Test
    fun detailedLabelsPrecedePortionWithoutAddingHeight() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val titles = mapOf(
            FoodLabel.LowCalorie to R.string.label_low_calorie,
            FoodLabel.HighCalorie to R.string.label_high_calorie,
            FoodLabel.Protein to R.string.label_protein,
            FoodLabel.Fat to R.string.label_fat,
            FoodLabel.Carbs to R.string.label_carbs,
        )
        val name = "Рис с курицей"
        var labels by mutableStateOf(emptySet<FoodLabel>())
        var dark by mutableStateOf(false)
        var edits = 0
        var deletes = 0
        ui.setContent {
            KbzhulikTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.6f)) {
                    Box(Modifier.width(280.dp)) {
                        EntryCard(name, 100.0, Nutrients(410.0, 20.0, 15.0, 30.0), compact = false,
                            labels = labels, onEdit = { edits++ }, onDelete = { deletes++ })
                    }
                }
            }
        }
        fun height() = ui.onNodeWithText(name).fetchSemanticsNode().boundsInRoot.height
        val full = titles.keys - FoodLabel.LowCalorie
        for (theme in listOf(false, true)) {
            ui.runOnIdle { dark = theme; labels = emptySet() }
            ui.onNodeWithText("100 г", useUnmergedTree = true).assertIsDisplayed()
            val plain = height()
            for (shown in titles.keys.map { setOf(it) } + listOf(full)) {
                ui.runOnIdle { labels = shown }
                assertEquals(plain, height(), 0f)
                val portion = ui.onNodeWithText("· 100 г", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                for ((label, title) in titles) {
                    val icon = ui.onNodeWithText(context.getString(title), useUnmergedTree = true)
                    if (label !in shown) {
                        icon.assertDoesNotExist()
                        continue
                    }
                    val bounds = icon.fetchSemanticsNode().boundsInRoot
                    assertTrue(bounds.right < portion.left)
                    assertEquals(portion.center.y, bounds.center.y, 1f)
                }
            }
            ui.runOnIdle { labels = emptySet() }
            assertEquals(plain, height(), 0f)
        }
        ui.runOnIdle { labels = full }
        ui.onNodeWithText(name).performClick()
        ui.onNodeWithContentDescription(context.getString(R.string.delete)).performClick()
        ui.runOnIdle {
            assertEquals(1, edits)
            assertEquals(1, deletes)
        }
    }
}
