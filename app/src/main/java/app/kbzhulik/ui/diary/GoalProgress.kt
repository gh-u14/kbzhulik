package app.kbzhulik.ui.diary

import androidx.annotation.StringRes
import app.kbzhulik.R
import app.kbzhulik.domain.*

internal fun DayData.goalTotals(): Nutrients? =
    if (entries.isEmpty()) null else Nutrition.summarize(entries)

internal data class GoalProgress(
    val fraction: Float,
    val marker: Float?,
    @StringRes val message: Int,
    val difference: Double? = null,
)

internal fun goalProgress(condition: GoalCondition, value: Double?, completed: Boolean): GoalProgress {
    val end = condition.upper ?: condition.lower ?: return GoalProgress(0f, null, R.string.goals_unset)
    val fraction = ((value ?: 0.0) / end).coerceIn(0.0, 1.0).toFloat()
    val marker = if (condition.mode == GoalMode.Range) (requireNotNull(condition.lower) / end).toFloat() else null
    fun result(@StringRes message: Int, difference: Double? = null) =
        GoalProgress(fraction, marker, message, difference)

    if (value == null) return result(R.string.goals_no_food)
    val status = GoalAssessment.status(condition, value, hasFood = true, isCompletedDay = completed)
    return when (condition.mode) {
        GoalMode.None -> result(R.string.goals_unset)
        GoalMode.Minimum -> when {
            value > end -> result(R.string.goals_over_min, value - end)
            status == GoalStatus.Met -> result(R.string.goals_min_met)
            else -> result(R.string.goals_to_min, end - value)
        }
        GoalMode.Maximum -> when {
            value > end -> result(R.string.goals_over_limit, value - end)
            value == end -> result(R.string.goals_at_limit)
            status == GoalStatus.Met -> result(R.string.goals_limit_met)
            else -> result(R.string.goals_to_limit, end - value)
        }
        GoalMode.Range -> when {
            value > end -> result(R.string.goals_over_range, value - end)
            status == GoalStatus.Met -> result(R.string.goals_in_range)
            else -> result(R.string.goals_to_range, requireNotNull(condition.lower) - value)
        }
    }
}
