package app.kbzhulik.ui

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SectionSliderTest {
    private class Clock : MonotonicFrameClock {
        private var now = 0L
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(now.also { now += 16_000_000L })
    }

    @Test
    fun diaryKeepsDaysAndSettingsStopsAtEnd() {
        assertEquals(0f, sectionOffset(DiarySection, -0.4f))
        assertEquals(0f, sectionOffset(DiarySection, 0.4f))
        assertEquals(0f, sectionOffset(SettingsSection, -0.4f))
        assertEquals(1f, sectionOffset(SettingsSection, 2f))
    }

    @Test
    fun shortFlingAndReversal() {
        assertTrue(completeSwipe(-0.1f, -500f))
        assertFalse(completeSwipe(-0.8f, 500f))
        assertFalse(completeSwipe(0.49f, 0f))
        assertTrue(completeSwipe(0.5f, 0f))
        assertFalse(completeSwipe(0f, 900f))
    }

    @Test
    fun dictionaryPagesTouchAndIndicatorFollowsFinger() = runBlocking {
        val slider = SectionSlider(this, DictionarySection)
        assertTrue(slider.begin())
        for (distance in listOf(-0.25f, 0.25f)) {
            slider.drag(distance)
            assertEquals(if (distance < 0) SettingsSection else DiarySection, slider.target)
            assertEquals(1f - distance, slider.position)
            assertEquals(0.75f, slider.selectionFraction(DictionarySection))
            assertEquals(0.25f, slider.selectionFraction(slider.target))
            val other = if (distance < 0) DiarySection else SettingsSection
            assertEquals(0f, slider.selectionFraction(other))
            val gap = slider.offset(slider.target, 1081) - slider.offset(slider.current, 1081)
            assertEquals(if (distance < 0) 1081 else -1081, gap)
        }
    }

    @Test
    fun backFromSettingsSkipsDictionaryAndCanBeCancelled() = runBlocking(Clock()) {
        val slider = SectionSlider(this, SettingsSection)
        slider.begin()
        slider.back(0.5f)
        assertEquals(DiarySection, slider.target)
        assertEquals(-500, slider.offset(DiarySection, 1000))
        assertEquals(500, slider.offset(SettingsSection, 1000))
        assertEquals(0.5f, slider.selectionFraction(SettingsSection))
        assertEquals(0f, slider.selectionFraction(DictionarySection))
        assertEquals(0.5f, slider.selectionFraction(DiarySection))
        slider.settle(false)
        kotlinx.coroutines.yield()
        assertEquals(SettingsSection, slider.current)
        assertEquals(2f, slider.position)
        assertEquals(1f, slider.selectionFraction(SettingsSection))
        assertEquals(0f, slider.selectionFraction(DiarySection))
        assertFalse(slider.busy)
    }

    @Test
    fun allButtonPairsAndRepeatedTaps() = runBlocking(Clock()) {
        for (from in DiarySection..SettingsSection) {
            for (to in DiarySection..SettingsSection) {
                val slider = SectionSlider(this, from)
                slider.select(to)
                assertEquals(from != to, slider.busy)
                if (from != to) slider.select(from)
                assertEquals(to, slider.target)
                kotlinx.coroutines.yield()
                assertEquals(to, slider.current)
                assertEquals(to.toFloat(), slider.position)
                for (index in DiarySection..SettingsSection) {
                    assertEquals(if (index == to) 1f else 0f, slider.selectionFraction(index))
                }
            }
        }
    }
}
