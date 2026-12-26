package app.kbzhulik.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.kbzhulik.domain.ThemePalette
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThemePaletteTest {
    @Test
    fun amoledKeepsBlackSurfacesAndDistinctCards() {
        val colors = ThemePalette.Amoled.colors
        assertTrue(ThemePalette.Amoled.isDark)
        assertEquals(Color.Black, colors.background)
        assertEquals(Color.Black, colors.surface)
        assertEquals(DarkColors.onSurface, colors.onSurface)
        val layers = listOf(
            colors.surface, colors.surfaceContainerLow, colors.surfaceContainer,
            colors.surfaceContainerHigh, colors.surfaceContainerHighest,
        )
        assertTrue(layers.zipWithNext().all { (a, b) -> a.luminance() < b.luminance() })
        assertTrue(colors.surfaceContainer.luminance() < DarkColors.surfaceContainer.luminance())
    }
}
