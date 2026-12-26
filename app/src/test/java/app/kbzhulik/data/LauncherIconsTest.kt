package app.kbzhulik.data

import app.kbzhulik.data.LauncherIcon.Dark
import app.kbzhulik.data.LauncherIcon.Green
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LauncherIconsTest {
    private val active = mutableSetOf(Green.alias)
    private var writes = 0

    private fun icons() = LauncherIcons(active::contains) { next, old ->
        writes++
        active.add(next)
        active.removeAll(old)
    }

    @Test fun everyPairHasItsOwnResourceAndAlias() {
        val variants = IconBackground.entries.flatMap { background ->
            IconDrawing.entries.map { LauncherIcon.find(it, background) }
        }
        assertEquals(24, variants.map { it.alias }.distinct().size)
        assertEquals(24, variants.map { it.mipmap }.distinct().size)
        assertEquals("MainActivity", LauncherIcon.find(IconDrawing.Green, IconBackground.Cream).alias)
        assertEquals("DarkLauncher", LauncherIcon.find(IconDrawing.Dark, IconBackground.Graphite).alias)
    }

    @Test fun everyTransitionKeepsExactlyOneLauncher() {
        for (from in LauncherIcon.byAlias.keys) {
            for (to in LauncherIcon.entries) {
                active.clear()
                active.add(from)
                assertEquals(to, icons().select(to))
                assertEquals(to, icons().current())
            }
        }
    }

    @Test fun previousAliasRemainsLaunchableUntilAnotherVariantIsApplied() {
        assertEquals(40, LauncherIcon.byAlias.size)
        active.clear()
        active.add("DarkWineLauncher")
        assertEquals(LauncherIcon.DarkNavy, icons().current())
        assertEquals(LauncherIcon.DarkNavy, icons().select(LauncherIcon.DarkNavy))
        assertEquals(0, writes)
        assertEquals(LauncherIcon.GlassNavy, icons().select(LauncherIcon.GlassNavy))
        assertEquals(setOf("GlassNavyLauncher"), active)
    }

    @Test fun switchBothWaysAndReadAfterRecreation() {
        assertEquals(Green, icons().current())
        assertEquals(Dark, icons().select(Dark))
        assertEquals(Dark, icons().current())
        assertEquals(Green, icons().select(Green))
        assertEquals(setOf(Green.alias), active)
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
            if (Green.alias in old) throw SecurityException()
            active.removeAll(old)
        }
        assertEquals(Green, icons.select(Dark))
        assertEquals(setOf(Green.alias), active)
    }

    @Test fun ambiguousStateCanBeRepaired() {
        active.addAll(LauncherIcon.byAlias.keys)
        assertNull(icons().current())
        assertEquals(Dark, icons().select(Dark))
        assertEquals(setOf(Dark.alias), active)
    }

    @Test fun unreadableStateDoesNotClaimSuccess() {
        val icons = LauncherIcons({ throw SecurityException() }) { _, _ -> throw SecurityException() }
        assertNull(icons.select(Dark))
    }
}
