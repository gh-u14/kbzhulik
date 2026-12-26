package app.kbzhulik.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import app.kbzhulik.domain.FoodKind

// Lucide SVGs adapted for Compose. https://github.com/lucide-icons/lucide/tree/main/icons
// ISC and Feather MIT notices are bundled in assets/lucide-LICENSE.txt.
internal object AppIcons {
    val Pencil by lazy {
        icon("Pencil", "M3 21l1-5L17 3a2 2 0 0 1 3 0l1 1a2 2 0 0 1 0 3L8 20Z M14 6l5 5")
    }

    val Copy by lazy {
        icon("Copy", "M11 8h9q2 0 2 2v10q0 2-2 2h-9q-2 0-2-2V10q0-2 2-2Z",
            "M5 16H4q-2 0-2-2V4q0-2 2-2h10q2 0 2 2v1")
    }

    val Calculator by lazy {
        icon("Calculator", "M6 2h12q2 0 2 2v16q0 2-2 2H6q-2 0-2-2V4q0-2 2-2Z M8 6h8",
            "M8 11h.1 M12 11h.1 M16 11h.1 M8 15h.1 M12 15h.1 M16 15v4 M8 19h.1 M12 19h.1")
    }

    val Hand by lazy {
        icon("Hand", "M6 13V6a1.5 1.5 0 0 1 3 0v5 M9 6V3.5a1.5 1.5 0 0 1 3 0V11 M12 5a1.5 1.5 0 0 1 3 0v6 M15 7a1.5 1.5 0 0 1 3 0v7a7 7 0 0 1-12 5l-4-6a1.6 1.6 0 0 1 2.5-2L6 13")
    }

    val Standard = 24.dp
    val Auxiliary = 20.dp
    val Small = 16.dp

    fun forFood(kind: FoodKind): ImageVector = when (kind) {
        FoodKind.Product -> Apple
        FoodKind.Recipe -> ChefHat
    }

    // Метки состава: гантель, капля, колос и шевроны калорийности.
    val Protein by lazy { icon("Protein", "M2 9v6 M6 6v12 M18 6v12 M22 9v6 M2 12h20", strokeWidth = 2.6f) }
    val Fat by lazy { icon("Fat", "M12 2C10 6 4 10 4 14a8 8 0 0 0 16 0c0-4-6-8-8-12Z M8 14q0 3 3 4") }
    val Carbs by lazy {
        icon("Carbs", "M12 22V9 M12 10Q6 6 12 2Q18 6 12 10Z M12 14Q5 14 4 8Q11 8 12 14Z M12 14Q19 14 20 8Q13 8 12 14Z",
            "M12 20Q5 20 4 14Q11 14 12 20Z M12 20Q19 20 20 14Q13 14 12 20Z")
    }
    val LowCalorie by lazy { icon("LowCalorie", "M4 8L12 16L20 8", strokeWidth = 2.5f) }
    val HighCalorie by lazy { icon("HighCalorie", "M5 10L12 3L19 10 M5 21L12 14L19 21", strokeWidth = 3.5f) }

    val WeightPoints by lazy { icon("WeightPoints", "M4 17v0.1 M12 6v0.1 M20 12v0.1", strokeWidth = 4f) }
    val WeightTrend by lazy { icon("WeightTrend", "M3 18l3 -2 M10.5 13l3 -2 M18 8l3 -2", strokeWidth = 2.5f) }
    val WeightRolling by lazy { icon("WeightRolling", "M2 17C7 17 7 9 12 13S18 18 22 15 M14 3h7l-4 8") }

    val GoalMet by lazy { icon("GoalMet", "M3 12l6 6L21 5", strokeWidth = 3.5f) }
    val GoalFarBelow by lazy { icon("GoalFarBelow", "M12 2v19 M5 7l7 7 7 -7 M5 14l7 7 7 -7", strokeWidth = 3.2f) }
    val GoalBelow by lazy { icon("GoalBelow", "M12 3v18 M4 13l8 8 8 -8", strokeWidth = 3.5f) }
    val GoalAbove by lazy { icon("GoalAbove", "M12 3v11 M12 20v0.1", strokeWidth = 4f) }
    val GoalFarAbove by lazy { icon("GoalFarAbove", "M7 3v11 M7 20v0.1 M17 3v11 M17 20v0.1", strokeWidth = 4f) }

    val Notebook by lazy {
        icon(
            "Notebook",
            "M6 2h12a2 2 0 0 1 2 2v16a2 2 0 0 1 -2 2H6a2 2 0 0 1 -2 -2V4a2 2 0 0 1 2 -2Z",
            "M2 6h4 M2 10h4 M2 14h4 M2 18h4",
        )
    }

    val Archive by lazy {
        icon(
            "Archive",
            "M3 3h18a1 1 0 0 1 1 1v3a1 1 0 0 1 -1 1H3a1 1 0 0 1 -1 -1V4a1 1 0 0 1 1 -1Z",
            "M4 8v11a2 2 0 0 0 2 2h12a2 2 0 0 0 2 -2V8",
            "M10 12h4",
        )
    }

    val SearchX by lazy {
        icon(
            "SearchX",
            "M21 21l-4.34 -4.34",
            "M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0Z",
            "M9 9l4 4 M13 9l-4 4",
        )
    }

    val History by lazy {
        icon(
            "History",
            "M3 12a9 9 0 1 0 9 -9 9.75 9.75 0 0 0 -6.74 2.74L3 8",
            "M3 3v5h5",
            "M12 7v5l4 2",
        )
    }

    val CircleAlert by lazy {
        icon(
            "CircleAlert",
            "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0Z",
            "M12 8v4 M12 16h.01",
        )
    }

    val NotebookPen by lazy {
        icon(
            "NotebookPen",
            "M13.4 2H6a2 2 0 0 0 -2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2 -2v-7.4",
            "M2 6h4",
            "M2 10h4",
            "M2 14h4",
            "M2 18h4",
            "M21.378 5.626a1 1 0 1 0 -3.004 -3.004l-5.01 5.012a2 2 0 0 0 -.506 .854l-.837 2.87a.5 .5 0 0 0 .62 .62l2.87 -.837a2 2 0 0 0 .854 -.506z",
        )
    }

    val BookOpen by lazy {
        icon(
            "BookOpen",
            "M12 7v14",
            "M3 18a1 1 0 0 1 -1 -1V4a1 1 0 0 1 1 -1h5a4 4 0 0 1 4 4 4 4 0 0 1 4 -4h5a1 1 0 0 1 1 1v13a1 1 0 0 1 -1 1h-6a3 3 0 0 0 -3 3 3 3 0 0 0 -3 -3z",
        )
    }

    val Settings by lazy {
        icon(
            "Settings",
            "M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1 -2.33 4.033 2.34 2.34 0 0 0 -3.319 1.915 2.34 2.34 0 0 1 -4.659 0 2.34 2.34 0 0 0 -3.32 -1.915 2.34 2.34 0 0 1 -2.33 -4.033 2.34 2.34 0 0 0 0 -3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319 -1.915",
            "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0Z",
        )
    }

    val ChartColumn by lazy {
        icon(
            "ChartColumn",
            "M3 3v16a2 2 0 0 0 2 2h16",
            "M18 17V9",
            "M13 17V5",
            "M8 17v-3",
        )
    }

    val ArrowLeft by lazy {
        icon(
            "ArrowLeft",
            "M12 19l-7 -7 7 -7",
            "M19 12H5",
            autoMirror = true,
        )
    }

    val ChevronLeft by lazy {
        icon(
            "ChevronLeft",
            "M15 18l-6 -6 6 -6",
            autoMirror = true,
        )
    }

    val ChevronRight by lazy {
        icon(
            "ChevronRight",
            "M9 18l 6 -6 -6 -6",
            autoMirror = true,
        )
    }

    val Trash2 by lazy {
        icon(
            "Trash2",
            "M10 11v6",
            "M14 11v6",
            "M19 6v14a2 2 0 0 1 -2 2H7a2 2 0 0 1 -2 -2V6",
            "M3 6h18",
            "M8 6V4a2 2 0 0 1 2 -2h4a2 2 0 0 1 2 2v2",
        )
    }

    val ListFilter by lazy { icon("ListFilter", "M3 6h18 M7 12h10 M10 18h4") }
    val Plus by lazy { icon("Plus", "M5 12h14 M12 5v14") }

    val Search by lazy {
        icon(
            "Search",
            "M21 21l-4.34 -4.34",
            "M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0Z",
        )
    }

    val X by lazy {
        icon(
            "X",
            "M18 6 6 18",
            "M6 6l 12 12",
        )
    }

    val Apple by lazy {
        icon(
            "Apple",
            "M12 6.528V3a1 1 0 0 1 1 -1h0",
            "M18.237 21A15 15 0 0 0 22 11a6 6 0 0 0 -10 -4.472A6 6 0 0 0 2 11a15.1 15.1 0 0 0 3.763 10 3 3 0 0 0 3.648 .648 5.5 5.5 0 0 1 5.178 0A3 3 0 0 0 18.237 21",
        )
    }

    val ChefHat by lazy {
        icon(
            "ChefHat",
            "M17 21a1 1 0 0 0 1 -1v-5.35c0 -.457 .316 -.844 .727 -1.041a4 4 0 0 0 -2.134 -7.589 5 5 0 0 0 -9.186 0 4 4 0 0 0 -2.134 7.588c.411 .198 .727 .585 .727 1.041V20a1 1 0 0 0 1 1Z",
            "M6 17h12",
        )
    }

    val Vibrate by lazy {
        icon("Vibrate", "M8 4h8v16H8Z M5 7v10 M2 10v4 M19 7v10 M22 10v4")
    }

    val Palette by lazy {
        icon(
            "Palette",
            "M12 22a1 1 0 0 1 0 -20 10 9 0 0 1 10 9 5 5 0 0 1 -5 5h-2.25a1.75 1.75 0 0 0 -1.4 2.8l.3 .4a1.75 1.75 0 0 1 -1.4 2.8z",
            "M13 6.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0Z",
            "M17 10.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0Z",
            "M6 12.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0Z",
            "M8 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0Z",
        )
    }

    val DatabaseBackup by lazy {
        icon(
            "DatabaseBackup",
            "M3 5a9 3 0 1 0 18 0a9 3 0 1 0 -18 0Z",
            "M3 12a9 3 0 0 0 5 2.69",
            "M21 9.3V5",
            "M3 5v14a9 3 0 0 0 6.47 2.88",
            "M12 12v4h4",
            "M13 20a5 5 0 0 0 9 -3 4.5 4.5 0 0 0 -4.5 -4.5c-1.33 0 -2.54 .54 -3.41 1.41L12 16",
        )
    }

    private fun icon(
        name: String,
        vararg paths: String,
        autoMirror: Boolean = false,
        strokeWidth: Float = 2f,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = Standard,
        defaultHeight = Standard,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror,
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(paths.joinToString(" ")).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}
