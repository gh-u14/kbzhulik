package app.kbzhulik.ui.diary

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Три столбца. Заливка чёрная, как у Material Icons: `Icon` красит её цветом содержимого кнопки.
 */
internal val StatisticsIcon: ImageVector = ImageVector.Builder(
    name = "Statistics",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    addPath(
        pathData = PathParser().parsePathString(
            "M4,19H8V12H4Z M10,19H14V5H10Z M16,19H20V9H16Z",
        ).toNodes(),
        fill = SolidColor(Color.Black),
    )
}.build()
