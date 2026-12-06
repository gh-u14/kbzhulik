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
}
