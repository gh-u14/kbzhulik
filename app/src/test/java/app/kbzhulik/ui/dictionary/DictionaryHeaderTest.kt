package app.kbzhulik.ui.dictionary

import kotlin.test.Test
import kotlin.test.assertEquals

class DictionaryHeaderTest {
    @Test
    fun followsScrollInBothDirections() {
        for ((offset, progress) in listOf(0 to 0f, -90 to 0.5f, -180 to 1f, -90 to 0.5f, 0 to 0f)) {
            assertEquals(progress, dictionaryHeaderProgress(0, offset, 228, 48))
        }
    }

    @Test
    fun statusBarDoesNotShiftCollapseOrBlurThresholds() {
        for (inset in listOf(0, 24, 52)) {
            val expanded = 228 + inset
            val pinned = 48 + inset
            assertEquals(0.5f, dictionaryHeaderProgress(0, -90, expanded, pinned))
            assertEquals(1f, dictionaryHeaderProgress(0, -180, expanded, pinned))
            assertEquals(0.5f, dictionaryBlurIntensity(true, 0, expanded - 196 - pinned, 32))
        }
    }

    @Test
    fun tallerFiltersDelayPinningUntilOnlyOneRowRemains() {
        assertEquals(0.5f, dictionaryHeaderProgress(0, -138, 324, 48))
        assertEquals(1f, dictionaryHeaderProgress(0, -276, 324, 48))
    }

    @Test
    fun staysPinnedBeyondHeaderAndClampsOverscroll() {
        assertEquals(1f, dictionaryHeaderProgress(0, -200, 228, 48))
        assertEquals(1f, dictionaryHeaderProgress(12, 0, 80, 48))
        assertEquals(0f, dictionaryHeaderProgress(0, 10, 228, 48))
    }

    @Test
    fun settlesToNearestEndIncludingOddDistances() {
        assertEquals(-89, dictionarySnapDelta(89, 180))
        assertEquals(90, dictionarySnapDelta(90, 180))
        assertEquals(-90, dictionarySnapDelta(90, 181))
        assertEquals(90, dictionarySnapDelta(91, 181))
        assertEquals(1, dictionarySnapDelta(275, 276))
    }

    @Test
    fun leavesRestingStatesAndLongFlingsAlone() {
        for (offset in listOf(-1, 0, 180, 181, 500)) {
            assertEquals(0, dictionarySnapDelta(offset, 180))
        }
        assertEquals(0, dictionarySnapDelta(1, 0))
    }

    @Test
    fun blurTracksCardsPassingBehindPinnedActionsInBothDirections() {
        for ((remaining, alpha) in listOf(180 to 0f, 0 to 0f, -16 to 0.5f, -40 to 1f, -8 to 0.25f)) {
            assertEquals(alpha, dictionaryBlurIntensity(true, 0, remaining, 32))
        }
        assertEquals(1f, dictionaryBlurIntensity(true, 1, 20, 32))
    }

    @Test
    fun emptyResultsNeverBlur() {
        assertEquals(0f, dictionaryBlurIntensity(false, 0, -32, 32))
        assertEquals(0f, dictionaryBlurIntensity(false, 1, 0, 32))
    }
}
