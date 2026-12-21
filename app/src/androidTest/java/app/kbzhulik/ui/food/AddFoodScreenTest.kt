package app.kbzhulik.ui.food

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.ui.theme.KbzhulikTheme
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.Test

class AddFoodScreenTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun searchStaysVisibleAndClearingRestoresRecentFoods() {
        val foods = (1..55).map {
            FoodSummary(FoodKind.Product, "$it", "Еда $it", false, it.toLong(), Nutrients.Zero)
        }
        var selected: FoodSummary? = null
        ui.setContent {
            KbzhulikTheme {
                AddFoodContent(FoodListState(foods), "2026-12-20", true, {}, { selected = it }, {})
            }
        }
        val search = ui.onNode(hasSetTextAction())
        val top = search.getUnclippedBoundsInRoot().top
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(50)
        assertEquals(top, search.getUnclippedBoundsInRoot().top)
        ui.onNodeWithText("Еда 6").performClick()
        ui.runOnIdle { assertEquals(foods[5], selected) }
        search.performTextInput("нет совпадений")
        ui.onNodeWithText("Ничего не нашли", substring = true).assertIsDisplayed()
        ui.onNodeWithText("Добавить в словарь").assertDoesNotExist()
        ui.onNodeWithContentDescription("Очистить поиск").performClick()
        ui.onNodeWithText("Недавние").assertIsDisplayed()
        ui.onNodeWithText("Еда 55").assertIsDisplayed()
    }

    @Test
    fun labelsFollowSettingInRecentFoodsAndSearchResults() {
        val product = FoodSummary(FoodKind.Product, "1", "Творог", false, 1L, Nutrients(110.0, 18.0, 3.0, 2.0))
        val recipe = FoodSummary(FoodKind.Recipe, "2", "Омлет", false, null, Nutrients(75.0, 12.0, 2.0, 1.0))
        val state = FoodListState(listOf(product, recipe))
        val showLabels = mutableStateOf(true)
        var selected: FoodSummary? = null
        ui.setContent {
            KbzhulikTheme {
                AddFoodContent(state, "2026-12-21", showLabels.value, {}, { selected = it }, {})
            }
        }
        ui.onNode(hasText(product.name) and hasText("Белковый") and hasText("· 110 ккал / 100 г")).assertIsDisplayed()
        ui.onNode(hasSetTextAction()).performTextInput(recipe.name)
        ui.onNode(hasText("Белковый") and hasText("Низкокалорийный") and hasText("· 75 ккал / 100 г")).assertIsDisplayed()
        ui.runOnIdle { showLabels.value = false }
        ui.onNodeWithText("Белковый").assertDoesNotExist()
        ui.onNodeWithText("Низкокалорийный").assertDoesNotExist()
        ui.onNodeWithText("75 ккал / 100 г").performClick()
        ui.runOnIdle { assertEquals(recipe, selected) }
        ui.onNodeWithContentDescription("Очистить поиск").performClick()
        ui.onNodeWithText("110 ккал / 100 г").assertIsDisplayed()
    }
}
