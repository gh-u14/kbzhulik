package app.kbzhulik.ui.food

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
                AddFoodContent(FoodListState(foods), "2026-12-20", {}, { selected = it }, {})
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
}
