package app.kbzhulik.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.kbzhulik.data.LauncherIcon
import app.kbzhulik.domain.ThemeMode
import app.kbzhulik.ui.theme.KbzhulikTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LauncherIconPickerTest {
    @get:Rule val ui = createComposeRule()

    @Test fun changingAndCancellingDraftDoesNotApplyIt() {
        var current by mutableStateOf(LauncherIcon.Green)
        val writes = mutableListOf<LauncherIcon>()
        ui.setContent {
            KbzhulikTheme(palette = ThemeMode.System.palette(false)) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    LauncherIconPicker(current) {
                        writes.add(it)
                        current = it
                    }
                }
            }
        }
        ui.onNodeWithContentDescription("К с вилкой").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Мятный").performScrollTo().performClick()
        ui.onNodeWithText("Тёмная").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Мятный").assertIsSelected()
        ui.onNodeWithContentDescription("Чёрный").performScrollTo().performClick()
        ui.onNodeWithText("Тёмная").assertIsSelected()
        ui.onNodeWithText("Отмена").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Тарелка").assertIsSelected()
        ui.onNodeWithText("Зелёная").assertIsSelected()
        ui.onNodeWithContentDescription("Кремовый").assertIsSelected()
        ui.onNodeWithText("Применить").assertIsNotEnabled()
        ui.runOnIdle { assertEquals(0, writes.size) }

        ui.onNodeWithContentDescription("Хвойный").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Чаша с графиком").performScrollTo().performClick()
        ui.onNodeWithText("Стекло").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Чаша с графиком").assertIsSelected()
        ui.onNodeWithContentDescription("Пламя с листом").performScrollTo().performClick()
        ui.onNodeWithText("Стекло").assertIsSelected()
        ui.onNodeWithContentDescription("Хвойный").assertIsSelected()
        ui.onNodeWithText("Применить").performScrollTo().performClick()
        ui.onNodeWithText("Применить").assertIsNotEnabled()
        ui.runOnIdle { assertEquals(listOf(LauncherIcon.FlameGlassPine), writes) }
    }
}
