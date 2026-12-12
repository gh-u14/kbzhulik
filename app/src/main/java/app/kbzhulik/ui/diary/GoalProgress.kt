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
    val status: GoalStatus = GoalStatus.Unrated,
)

internal fun goalProgress(condition: GoalCondition, value: Double?, completed: Boolean): GoalProgress {
    val end = condition.upper ?: condition.lower ?: return GoalProgress(0f, null, R.string.goals_unset)
    val fraction = requireNotNull(condition.fraction(value))
    val marker = if (condition.mode == GoalMode.Range) (requireNotNull(condition.lower) / end).toFloat() else null
    if (value == null) return GoalProgress(fraction, marker, R.string.goals_no_food)
    val status = GoalAssessment.status(condition, value, hasFood = true, isCompletedDay = completed)
    fun result(@StringRes message: Int, difference: Double? = null) =
        GoalProgress(fraction, marker, message, difference, status)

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
