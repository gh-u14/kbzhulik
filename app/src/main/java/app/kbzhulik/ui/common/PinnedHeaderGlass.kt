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

// Непрозрачная основа под размываемым контентом скрывает резкий оригинал в просветах списка.
@Composable
internal fun panelGlassStyle(tint: Color, tintAlpha: Float): HazeStyle {
    val surface = MaterialTheme.colorScheme.surface
    return remember(surface, tint, tintAlpha) {
        HazeStyle(
            backgroundColor = surface,
            tints = listOf(HazeTint(tint.copy(alpha = tintAlpha))),
            blurRadius = 20.dp,
            noiseFactor = 0f,
            fallbackTint = HazeTint(tint),
        )
    }
}

@Composable
internal fun Modifier.pinnedHeaderGlass(state: HazeState, intensity: () -> Float): Modifier {
    val style = panelGlassStyle(MaterialTheme.colorScheme.surface, tintAlpha = 0.80f)
    return hazeEffect(state = state, style = style) {
        val amount = intensity()
        alpha = amount
        blurEnabled = amount > 0f
    }
}
