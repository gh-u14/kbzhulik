package app.kbzhulik.ui.diary

import kotlin.test.Test
import kotlin.test.assertEquals

class DiaryHeaderBlurTest {
    @Test
    fun emptyDayStaysClear() {
        assertEquals(0f, diaryHeaderBlurIntensity(hasEntries = false, firstVisibleItemIndex = 0, firstVisibleOffsetDp = 40f))
        assertEquals(0f, diaryHeaderBlurIntensity(hasEntries = false, firstVisibleItemIndex = 2, firstVisibleOffsetDp = 0f))
    }

    @Test
    fun intensityFollowsScrollTable() {
        assertEquals(0f, diaryHeaderBlurIntensity(true, 0, 0f))
        assertEquals(0.25f, diaryHeaderBlurIntensity(true, 0, 8f))
        assertEquals(0.5f, diaryHeaderBlurIntensity(true, 0, 16f))
        assertEquals(0.75f, diaryHeaderBlurIntensity(true, 0, 24f))
        assertEquals(1f, diaryHeaderBlurIntensity(true, 0, 32f))
        assertEquals(1f, diaryHeaderBlurIntensity(true, 0, 48f))
    }

    @Test
    fun pastFirstItemKeepsFullIntensity() {
        assertEquals(1f, diaryHeaderBlurIntensity(true, 1, 0f))
        assertEquals(1f, diaryHeaderBlurIntensity(true, 3, 12f))
    }
}
