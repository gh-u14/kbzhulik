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
import androidx.compose.ui.test.onNodeWithText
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
import org.junit.Rule
import org.junit.Test

class FoodLabelsTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun labelsShareTheCardNodeAndDisappearWhenHidden() {
        val name = "Запеканка с орехами и сухофруктами"
        val values = Nutrients(350.0, 20.0, 15.0, 30.0)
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
}
