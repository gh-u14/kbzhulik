package app.kbzhulik.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/** Общая подложка дневника и словаря. Источник — только список под шапкой. */
@Composable
internal fun Modifier.pinnedHeaderGlass(state: HazeState, intensity: () -> Float): Modifier {
    val glass = MaterialTheme.colorScheme.surface.copy(alpha = 0.80f)
    val style = remember(glass) {
        HazeStyle(
            backgroundColor = Color.Transparent,
            tints = listOf(HazeTint(glass)),
            blurRadius = 20.dp,
            noiseFactor = 0f,
            fallbackTint = HazeTint(glass),
        )
    }
    return hazeEffect(state = state, style = style) {
        val amount = intensity()
        alpha = amount
        blurEnabled = amount > 0f
    }
}
