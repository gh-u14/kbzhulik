package app.kbzhulik.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import app.kbzhulik.KbzhulikActivity
import app.kbzhulik.R
import app.kbzhulik.appContainer
import app.kbzhulik.domain.AccentPosition
import app.kbzhulik.domain.NutrientMetric
import app.kbzhulik.ui.theme.DarkColors
import app.kbzhulik.ui.theme.LightColors
import app.kbzhulik.ui.theme.NutrientAccent
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private fun Context.launchAction(action: String): PendingIntent {
    val intent = Intent(this, KbzhulikActivity::class.java).apply {
        this.action = action
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    }
    return PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
}

private fun bar(progress: Float, color: Int, track: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(120, 10, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = track
    canvas.drawRoundRect(0f, 0f, 120f, 10f, 5f, 5f, paint)
    paint.color = color
    canvas.drawRoundRect(0f, 0f, 120f * progress, 10f, 5f, 5f, paint)
    return bitmap
}

internal fun widgetBackgroundAlpha(transparency: Int): Int =
    ((100 - transparency.coerceIn(0, 100)) * 255 + 50) / 100

internal fun Context.todayViews(
    day: LocalDate,
    metrics: List<WidgetMetric>?,
    preview: Boolean = false,
): RemoteViews {
    val prefs = appContainer.themePreferences
    val dark = prefs.mode.value.isDark(
        resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES,
    )
    val colors = if (dark) DarkColors else LightColors
    val position = prefs.accentPosition.value
    val line = when (position) {
        AccentPosition.Top -> R.id.widget_top
        AccentPosition.Center -> R.id.widget_center
        else -> R.id.widget_bottom
    }
    return RemoteViews(packageName, R.layout.widget_today).apply {
        setImageViewResource(R.id.widget_background, if (dark) R.drawable.widget_dark else R.drawable.widget_light)
        setInt(R.id.widget_background, "setImageAlpha", widgetBackgroundAlpha(prefs.widgetTransparency.value))
        if (!preview) {
            setOnClickPendingIntent(R.id.widget_root, launchAction(Intent.ACTION_MAIN))
            setOnClickPendingIntent(R.id.widget_add, launchAction("app.kbzhulik.shortcut.add"))
        }
        setTextColor(R.id.widget_plus, colors.primary.toArgb())
        setTextColor(R.id.widget_date, colors.onSurfaceVariant.toArgb())
        setTextViewText(R.id.widget_date, day.format(DateTimeFormatter.ofPattern("dd.MM")))
        removeAllViews(R.id.widget_metrics)
        for (metric in NutrientMetric.entries) {
            val item = metrics?.first { it.metric == metric }
            val label = when (metric) {
                NutrientMetric.Calories -> R.string.total_kcal
                NutrientMetric.Protein -> R.string.diary_total_protein_short
                NutrientMetric.Fat -> R.string.diary_total_fat_short
                NutrientMetric.Carbs -> R.string.diary_total_carbs_short
            }
            val accent = if (position == AccentPosition.None) colors.onSurfaceVariant
                else when (metric) {
                    NutrientMetric.Calories -> NutrientAccent.Calories
                    NutrientMetric.Protein -> NutrientAccent.Protein
                    NutrientMetric.Fat -> NutrientAccent.Fat
                    NutrientMetric.Carbs -> NutrientAccent.Carbs
                }.color(dark)
            val column = RemoteViews(packageName, R.layout.widget_metric).apply {
                setTextViewText(R.id.widget_label, getString(label))
                setTextColor(R.id.widget_label, (if (item?.progress == null) accent else colors.onSurfaceVariant).toArgb())
                val text = item?.text ?: "—"
                setTextViewText(R.id.widget_value, if (text.length > 5) getString(R.string.widget_large) else text)
                setContentDescription(R.id.widget_value, text)
                setTextColor(R.id.widget_value, colors.onSurface.toArgb())
                val fraction = item?.progress
                if (fraction != null) {
                    setViewVisibility(line, View.VISIBLE)
                    setImageViewBitmap(line, bar(fraction, accent.toArgb(), colors.outlineVariant.toArgb()))
                }
            }
            addView(R.id.widget_metrics, column)
        }
    }
}
