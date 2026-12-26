package app.kbzhulik.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class ThemeModeTest {
    @Test
    fun `системная тема следует настройке устройства`() {
        assertEquals(ThemePalette.Dark, ThemeMode.System.palette(true))
        assertEquals(ThemePalette.Light, ThemeMode.System.palette(false))
    }

    @Test
    fun explicitThemeIgnoresSystem() {
        for (dark in listOf(false, true)) {
            assertEquals(ThemePalette.Light, ThemeMode.Light.palette(dark))
            assertEquals(ThemePalette.Dark, ThemeMode.Dark.palette(dark))
            assertEquals(ThemePalette.Amoled, ThemeMode.Amoled.palette(dark))
        }
    }

    @Test
    fun `ключ восстанавливает режим, неизвестный ключ даёт системную`() {
        ThemeMode.entries.forEach { assertEquals(it, ThemeMode.fromKey(it.key)) }
        assertEquals(ThemeMode.System, ThemeMode.fromKey(null))
        assertEquals(ThemeMode.System, ThemeMode.fromKey("sepia"))
    }
}
