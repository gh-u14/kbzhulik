package app.kbzhulik.ui.settings

import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kbzhulik.R
import app.kbzhulik.ui.common.AppCard
import app.kbzhulik.ui.theme.AppSpacing
import app.kbzhulik.ui.theme.LocalAccentPosition
import app.kbzhulik.ui.theme.LocalKbzhulikDarkTheme
import app.kbzhulik.widget.todayViews
import app.kbzhulik.widget.widgetBackgroundAlpha
import app.kbzhulik.widget.widgetMetrics
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
internal fun WidgetTransparencyCard(viewModel: SettingsViewModel) {
    val saved by viewModel.widgetTransparency.collectAsStateWithLifecycle()
    var dragging by remember { mutableStateOf<Int?>(null) }
    val percent = dragging ?: saved
    val label = stringResource(R.string.widget_transparency)
    val dark = LocalKbzhulikDarkTheme.current
    val wallpaper = if (dark) listOf(Color(0xFF214941), Color(0xFF3C3454))
        else listOf(Color(0xFFACDCCA), Color(0xFFD8C9EB))

    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(AppSpacing.cardPadding)) {
            key(dark, LocalAccentPosition.current) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth()
                        .background(Brush.linearGradient(wallpaper), MaterialTheme.shapes.medium)
                        .padding(12.dp).height(60.dp),
                    factory = { context ->
                        val example = widgetMetrics(CompletedDayExample.totals, CompletedDayExample.goals(true))
                        context.todayViews(LocalDate.now(), example, preview = true).apply(context, FrameLayout(context))
                    },
                    update = { root ->
                        root.findViewById<ImageView>(R.id.widget_background).imageAlpha = widgetBackgroundAlpha(percent)
                    },
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = AppSpacing.group)) {
                Text(label, Modifier.weight(1f))
                Text(stringResource(R.string.widget_transparency_percent, percent), color = MaterialTheme.colorScheme.primary)
            }
            Slider(
                value = percent.toFloat(),
                onValueChange = { dragging = it.roundToInt() },
                valueRange = 0f..100f,
                onValueChangeFinished = {
                    dragging?.let(viewModel::setWidgetTransparency)
                    dragging = null
                },
                modifier = Modifier.semantics { contentDescription = label },
            )
        }
    }
}
