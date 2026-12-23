package app.kbzhulik.widget

import app.kbzhulik.domain.Format
import app.kbzhulik.domain.GoalCondition
import app.kbzhulik.domain.NutrientMetric
import app.kbzhulik.domain.Nutrients

internal data class WidgetMetric(val metric: NutrientMetric, val text: String, val progress: Float?)

internal fun widgetMetrics(totals: Nutrients, goals: Map<NutrientMetric, GoalCondition>) =
    NutrientMetric.entries.map { metric ->
        val value = metric.valueIn(totals)
        val text = if (metric == NutrientMetric.Calories || value >= 999.95) {
            Format.kcal(value)
        } else {
            Format.macro(value).removeSuffix(",0")
        }
        WidgetMetric(metric, text, goals[metric]?.fraction(value))
    }
