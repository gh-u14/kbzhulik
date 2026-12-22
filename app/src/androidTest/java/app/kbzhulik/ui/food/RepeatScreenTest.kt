package app.kbzhulik.ui.food

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.kbzhulik.data.AppDatabase
import app.kbzhulik.data.RoomDiaryStore
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.ManualMeal
import app.kbzhulik.ui.theme.KbzhulikTheme
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class RepeatScreenTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun keyboardAdvancesPastRemoveButtonsAndKeepsLastRowVisible() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val service = DiaryService(RoomDiaryStore(db))
            val ids = runBlocking {
                (1..20).map { service.saveManual("2026-12-01", ManualMeal(kcal = 10.0), "Еда $it").id }
            }
            val vm = ui.runOnIdle { RepeatViewModel(service, ids) }
            ui.setContent { KbzhulikTheme { RepeatScreen(vm, {}, {}) } }
            ui.waitUntil(5000) { !vm.state.value.loading }
            val fields = ui.onAllNodes(hasSetTextAction())
            fields[0].performClick()
            for (index in 0 until ids.lastIndex) {
                fields[index].performImeAction()
                fields[index + 1].assertIsFocused()
            }
            fields[ids.lastIndex].assertIsDisplayed().performTextReplacement("35")
            ui.onNodeWithText("Добавить все").assertIsDisplayed()
            ui.runOnIdle { assertEquals(35.0, vm.state.value.rows.last().grams) }
            assertEquals(20, runBlocking { service.loadDay("2026-12-01").entries.size })
        } finally {
            db.close()
        }
    }
}
