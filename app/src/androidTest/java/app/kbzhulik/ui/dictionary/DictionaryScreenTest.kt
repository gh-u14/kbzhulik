package app.kbzhulik.ui.dictionary

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.ui.food.FoodListState
import app.kbzhulik.ui.theme.KbzhulikTheme
import org.junit.Rule
import org.junit.Test

class DictionaryScreenTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun menuSurvivesEmptyResultsAndHeaderExpansionWithIconsHidden() {
        val foods = (1..50).map {
            FoodSummary(FoodKind.Product, "$it", "Еда $it", false, null, Nutrients.Zero)
        }
        val state = mutableStateOf(FoodListState(foods))
        ui.setContent {
            KbzhulikTheme {
                DictionaryContent(
                    state.value, false,
                    { state.value = state.value.copy(type = it) },
                    { state.value = state.value.copy(classes = it) },
                    {}, {}, {}, {}, {},
                )
            }
        }
        val button = ui.onNodeWithContentDescription("Фильтр по типу и классам")
        button.assertIsNotSelected().performClick()
        ui.onNodeWithText("Продукты").performClick()
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(30)
        ui.onNodeWithContentDescription("Поиск по словарю").assertIsDisplayed()
        button.assertIsSelected().performClick()
        ui.onNodeWithText("Белковый").performScrollTo().performClick()
        ui.onNodeWithText("Ничего не нашли", substring = true).assertIsDisplayed()
        ui.onNodeWithText("Сбросить классы").performScrollTo().performClick()
        ui.onNodeWithText("Продукты").performScrollTo().assertIsSelected().performClick()
        ui.onNode(hasSetTextAction()).assertIsDisplayed()
        ui.onNodeWithText("Еда 1").assertIsDisplayed()
    }

    @Test
    fun tapOpensEditorAndLongPressOffersCopy() {
        val food = FoodSummary(FoodKind.Product, "1", "Молоко", false, null, Nutrients.Zero)
        val opened = mutableListOf<FoodSummary>()
        val copied = mutableListOf<FoodSummary>()
        val stats = mutableListOf<FoodSummary>()
        ui.setContent {
            KbzhulikTheme {
                DictionaryContent(
                    FoodListState(listOf(food)), false, {}, {}, {}, {},
                    onStatistics = { stats.add(it) }, onOpen = { opened.add(it) }, onCopy = { copied.add(it) }, onOpenArchive = {},
                )
            }
        }
        val card = ui.onNodeWithText(food.name)
        card.performTouchInput { click() }
        card.performTouchInput { longClick() }
        ui.onNodeWithText("Копировать").assertIsDisplayed()
        ui.runOnIdle {
            org.junit.Assert.assertEquals(listOf(food), opened)
            org.junit.Assert.assertTrue(copied.isEmpty())
        }
        ui.onNodeWithText("Копировать").performClick()
        ui.onNodeWithText("Копировать").assertDoesNotExist()
        card.performTouchInput { longClick() }
        ui.onNodeWithText("Статистика").performClick()
        ui.runOnIdle {
            org.junit.Assert.assertEquals(listOf(food), copied)
            org.junit.Assert.assertEquals(listOf(food), opened)
            org.junit.Assert.assertEquals(listOf(food), stats)
        }
    }
}
