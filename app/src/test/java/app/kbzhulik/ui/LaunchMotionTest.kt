package app.kbzhulik.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LaunchMotionTest {
    @Test
    fun startsAtSystemIconAndFinishesTransparent() {
        assertEquals(LaunchFrame(1f, 0f, 1f), launchFrame(0f))
        val peak = launchFrame(0.42f)
        assertEquals(1.14f, peak.scale, 0.001f)
        assertTrue(peak.opacity in 0.5f..0.99f)
        val end = launchFrame(1f)
        assertEquals(120f, end.rotation)
        assertEquals(0f, end.opacity)
        assertTrue(end.scale < 1f)
    }

    @Test
    fun turnsAndFadesWithoutReversingOrFlashing() {
        val frames = (0..100).map { launchFrame(it / 100f) }
        frames.zipWithNext().forEachIndexed { index, (a, b) ->
            assertTrue(b.rotation >= a.rotation)
            assertTrue(b.opacity <= a.opacity)
            assertTrue(if (index < 42) b.scale >= a.scale else b.scale <= a.scale)
        }
    }
}
