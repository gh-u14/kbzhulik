package app.kbzhulik.data

import app.kbzhulik.data.LauncherIcon.Dark
import app.kbzhulik.data.LauncherIcon.Green
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LauncherIconsTest {
    private val active = mutableSetOf(Green)
    private var writes = 0

    private fun icons() = LauncherIcons(active::contains) { next, old ->
        writes++
        active.add(next)
        active.remove(old)
    }

    @Test fun switchBothWaysAndReadAfterRecreation() {
        assertEquals(Green, icons().current())
        assertEquals(Dark, icons().select(Dark))
        assertEquals(Dark, icons().current())
        assertEquals(Green, icons().select(Green))
        assertEquals(setOf(Green), active)
    }

    @Test fun repeatSelectionDoesNotWrite() {
        icons().select(Green)
        icons().select(Dark)
        icons().select(Dark)
        assertEquals(1, writes)
    }

    @Test fun rejectedChangeKeepsPreviousIcon() {
        val icons = LauncherIcons(active::contains) { _, _ -> throw SecurityException() }
        assertEquals(Green, icons.select(Dark))
    }

    @Test fun partialChangeRestoresPreviousIcon() {
        val icons = LauncherIcons(active::contains) { next, old ->
            active.add(next)
            if (old == Green) throw SecurityException()
            active.remove(old)
        }
        assertEquals(Green, icons.select(Dark))
        assertEquals(setOf(Green), active)
    }

    @Test fun ambiguousStateCanBeRepaired() {
        active.add(Dark)
        assertNull(icons().current())
        assertEquals(Dark, icons().select(Dark))
        assertEquals(setOf(Dark), active)
    }

    @Test fun unreadableStateDoesNotClaimSuccess() {
        val icons = LauncherIcons({ throw SecurityException() }) { _, _ -> throw SecurityException() }
        assertNull(icons.select(Dark))
    }
}
