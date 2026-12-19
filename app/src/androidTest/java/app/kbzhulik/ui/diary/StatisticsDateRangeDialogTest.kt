package app.kbzhulik.ui.diary

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import app.kbzhulik.R
import app.kbzhulik.ui.theme.KbzhulikTheme
import java.time.LocalDate
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.Test

class StatisticsDateRangeDialogTest {
    @get:Rule val ui = createComposeRule()

    private val today = LocalDate.parse("2024-03-01")
    private fun text(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    @Test
    fun cancelDoesNotApplyRange() {
        val original = today.minusDays(6)..today
        var committed by mutableStateOf(original)
        var visible by mutableStateOf(true)
        ui.setContent {
            KbzhulikTheme {
                if (visible) StatisticsDateRangeDialog(
                    initial = today.minusDays(364)..today,
                    today = today,
                    onDismiss = { visible = false },
                    onSelected = { committed = it; visible = false },
                )
            }
        }
        ui.onNodeWithText(text(R.string.cancel)).performClick()
        ui.runOnIdle {
            assertEquals(false, visible)
            assertEquals(original, committed)
        }
    }

    @Test
    fun aSingleLeapDayCanBeConfirmed() {
        val leap = today.minusDays(1)
        var committed: ClosedRange<LocalDate>? = null
        ui.setContent {
            KbzhulikTheme {
                StatisticsDateRangeDialog(leap..leap, today, onDismiss = {}, onSelected = { committed = it })
            }
        }
        ui.onNodeWithText(text(R.string.diary_pick_confirm)).assertIsEnabled().performClick()
        ui.runOnIdle { assertEquals(leap..leap, committed) }
    }
}
