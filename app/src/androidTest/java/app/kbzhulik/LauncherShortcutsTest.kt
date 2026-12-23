package app.kbzhulik

import android.content.Intent
import android.content.pm.ShortcutManager
import android.view.KeyEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.ui.diary.DiaryViewModel
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.Test

class LauncherShortcutsTest {
    @get:Rule val ui = createEmptyComposeRule()

    @Test
    fun shortcutsOpenTodayOnceAndReturnToDiary() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val shortcuts = context.getSystemService(ShortcutManager::class.java)!!
            .manifestShortcuts.associateBy { it.id }
        val screens = mapOf(
            "add" to R.string.manual_action,
            "manual" to R.string.manual_title,
            "weight" to R.string.weight_done,
            "statistics" to R.string.diary_statistics,
        )
        assertEquals(screens.keys, shortcuts.keys)
        for ((id, label) in screens) {
            val launch = requireNotNull(shortcuts.getValue(id).intent)
            for (background in listOf(false, true)) {
                val previous = if (background) {
                    ActivityScenario.launch(KbzhulikActivity::class.java).apply {
                        onActivity { ViewModelProvider(it)[DiaryViewModel::class.java].setDate("2020-01-01") }
                        moveToState(Lifecycle.State.CREATED)
                    }
                } else null
                try {
                    ActivityScenario.launch<KbzhulikActivity>(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).use { scenario ->
                        val title = context.getString(label)
                        ui.waitUntil(5_000) {
                            ui.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
                        }
                        ui.onNodeWithText(title).assertIsDisplayed()
                        scenario.onActivity {
                            assertEquals(DateKeys.today(), ViewModelProvider(it)[DiaryViewModel::class.java].state.value.date)
                        }
                        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                        ui.waitForIdle()
                        ui.onNodeWithText(title).assertDoesNotExist()
                        scenario.recreate()
                        ui.onNodeWithText(context.getString(R.string.nav_diary)).assertIsDisplayed()
                        ui.onNodeWithText(title).assertDoesNotExist()
                    }
                } finally {
                    previous?.close()
                }
            }
        }
    }
}
