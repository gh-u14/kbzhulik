package app.kbzhulik.ui.diary

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
        var diary by mutableStateOf(false)
        var count by mutableStateOf(0)
        ui.setContent {
            KbzhulikTheme(darkTheme = diary) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.6f)) {
                    Box(Modifier.width(250.dp)) {
                        val shown = labels.take(count).toSet()
                        if (diary) EntryCard(name, 100.0, values, compact = true, labels = shown, onEdit = {})
                        else FoodCard(food, name, {}, shown)
                    }
                }
            }
        }
        for (isDiary in listOf(false, true)) {
            for (size in listOf(0, 1, 2, 3, 4, 0)) {
                ui.runOnIdle { diary = isDiary; count = size }
                ui.onNodeWithText(name).assertIsDisplayed()
                titles.take(size).forEach { ui.onNode(hasText(name) and hasText(it)).assertIsDisplayed() }
                titles.drop(size).forEach { ui.onNodeWithText(it).assertDoesNotExist() }
            }
        }
    }

    @Test
    fun detailedLabelsStayBelowTheirOwnCells() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val cells = mapOf(
            FoodLabel.LowCalorie to (R.string.total_kcal to R.string.label_low_calorie),
            FoodLabel.HighCalorie to (R.string.total_kcal to R.string.label_high_calorie),
            FoodLabel.Protein to (R.string.total_protein to R.string.label_protein),
            FoodLabel.Fat to (R.string.total_fat to R.string.label_fat),
            FoodLabel.Carbs to (R.string.total_carbs to R.string.label_carbs),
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
        val full = cells.keys - FoodLabel.LowCalorie
        for (theme in listOf(false, true)) {
            ui.runOnIdle { dark = theme; labels = emptySet() }
            val plain = height()
            for (shown in cells.keys.map { setOf(it) } + listOf(full)) {
                ui.runOnIdle { labels = shown }
                assertTrue(height() > plain)
                for ((label, ids) in cells) {
                    val icon = ui.onNodeWithText(context.getString(ids.second), useUnmergedTree = true)
                    if (label !in shown) {
                        icon.assertDoesNotExist()
                        continue
                    }
                    val bounds = icon.fetchSemanticsNode().boundsInRoot
                    val caption = ui.onNodeWithText(context.getString(ids.first), useUnmergedTree = true)
                        .fetchSemanticsNode().boundsInRoot
                    assertEquals(caption.center.x, bounds.center.x, 1f)
                    assertTrue(bounds.top >= caption.bottom)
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
