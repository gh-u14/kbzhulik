package app.kbzhulik.ui.diary

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import app.kbzhulik.R
import app.kbzhulik.domain.CalendarMark
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.ui.theme.KbzhulikTheme
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test

class DateDialogTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun marksAndSelectionSurviveMonthAndThemeChanges() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var opened = false
        var dark by mutableStateOf(false)
        val current = "2024-02-01"
        val marks = mapOf(
            current to CalendarMark.Major,
            "2024-02-02" to CalendarMark.Minor,
            "2024-02-03" to CalendarMark.Met,
            "2024-02-04" to CalendarMark.Unrated,
        )
        ui.setContent {
            KbzhulikTheme(darkTheme = dark) {
                DateDialog(current, current, { month, _ ->
                    flowOf(marks.filterKeys { it.startsWith(month.toString()) })
                }, onStatistics = { opened = true }, onDismiss = {}, onSelected = { error("Unexpected date change") })
            }
        }
        fun checkMarks() {
            val today = context.getString(R.string.calendar_today, DateKeys.formatLong(current))
            val selected = context.getString(R.string.calendar_filled, today, context.getString(R.string.calendar_major))
            ui.onNodeWithContentDescription(selected).assertIsSelected()
            for (id in listOf(R.string.calendar_minor, R.string.calendar_met, R.string.calendar_unrated)) {
                ui.onNodeWithContentDescription(context.getString(id), substring = true).assertExists()
            }
            ui.onNodeWithContentDescription(DateKeys.formatLong("2024-02-05")).assertExists()
        }
        checkMarks()
        ui.onNodeWithContentDescription(context.getString(R.string.calendar_next)).performClick()
        ui.onNodeWithContentDescription(DateKeys.formatLong("2024-03-01")).assertExists()
        ui.onNodeWithContentDescription(context.getString(R.string.goal_stats)).performClick()
        ui.runOnIdle {
            check(opened)
            dark = true
        }
        ui.onNodeWithContentDescription(context.getString(R.string.calendar_previous)).performClick()
        checkMarks()
    }
}
