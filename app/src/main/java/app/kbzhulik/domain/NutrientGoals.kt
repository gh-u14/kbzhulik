package app.kbzhulik.domain

enum class NutrientMetric(val key: String) {
    Calories("kcal"),
    Protein("protein"),
    Fat("fat"),
    Carbs("carbs");

    fun valueIn(totals: Nutrients): Double = when (this) {
        Calories -> totals.kcal
        Protein -> totals.protein
        Fat -> totals.fat
        Carbs -> totals.carbs
    }
}

enum class GoalMode(val key: String) {
    None("none"),
    Minimum("minimum"),
    Maximum("maximum"),
    Range("range"),
}

data class GoalCondition(
    val mode: GoalMode,
    val lower: Double? = null,
    val upper: Double? = null,
) {
    /** Доля шкалы до верхней границы или минимума. Без цели шкалы нет. */
    fun fraction(value: Double?): Float? {
        val end = upper ?: lower ?: return null
        return ((value ?: 0.0) / end).coerceIn(0.0, 1.0).toFloat()
    }

    fun isValid(): Boolean {
        val validLower = lower?.let { it.isFinite() && it > 0 } == true
        val validUpper = upper?.let { it.isFinite() && it > 0 } == true
        return when (mode) {
            GoalMode.None -> lower == null && upper == null
            GoalMode.Minimum -> validLower && upper == null
            GoalMode.Maximum -> lower == null && validUpper
            GoalMode.Range -> lower != null && upper != null && validLower && validUpper && lower <= upper
        }
    }
}

data class GoalChange(val metric: NutrientMetric, val date: String, val condition: GoalCondition)

/** Оставляет начало каждого непрерывного периода, включая явное отключение. */
internal fun List<GoalChange>.mergeGoalPeriods(): List<GoalChange> {
    val last = mutableMapOf<NutrientMetric, GoalCondition>()
    return sortedWith(compareBy({ it.metric.key }, { it.date })).filter {
        last.put(it.metric, it.condition) != it.condition
    }
}

enum class GoalStatus { Unrated, Met, Below, FarBelow, Above, FarAbove }

enum class CalendarMark { Unrated, Met, Minor, Major }

object GoalAssessment {
    private val farBelowMultiplier = "0.80".toBigDecimal()

    fun calendarMark(
        goals: Map<NutrientMetric, GoalCondition>,
        totals: Nutrients,
        completed: Boolean,
    ): CalendarMark {
        val statuses = goals.filterValues { it.mode != GoalMode.None }.map { (metric, goal) ->
            status(goal, metric.valueIn(totals), hasFood = true, isCompletedDay = completed)
        }
        return when {
            statuses.any { it == GoalStatus.FarBelow || it == GoalStatus.FarAbove } -> CalendarMark.Major
            statuses.any { it == GoalStatus.Below || it == GoalStatus.Above } -> CalendarMark.Minor
            statuses.isNotEmpty() && statuses.all { it == GoalStatus.Met } -> CalendarMark.Met
            else -> CalendarMark.Unrated
        }
    }

    private val farAboveMultiplier = "1.20".toBigDecimal()

    /** Передавать исходный итог дня. [isCompletedDay] означает дату раньше сегодняшней. */
    fun status(
        condition: GoalCondition?,
        value: Double,
        hasFood: Boolean,
        isCompletedDay: Boolean,
    ): GoalStatus {
        if (!hasFood || condition == null || !condition.isValid()) return GoalStatus.Unrated

        val upper = condition.upper
        if (upper != null && value > upper) {
            val threshold = upper.toBigDecimal().multiply(farAboveMultiplier).toDouble()
            return if (value >= threshold) GoalStatus.FarAbove else GoalStatus.Above
        }

        val lower = condition.lower
        if (isCompletedDay && lower != null && value < lower) {
            val threshold = lower.toBigDecimal().multiply(farBelowMultiplier).toDouble()
            return if (value <= threshold) GoalStatus.FarBelow else GoalStatus.Below
        }

        val met = when (condition.mode) {
            GoalMode.None -> false
            GoalMode.Minimum, GoalMode.Range -> value >= requireNotNull(condition.lower)
            GoalMode.Maximum -> value == upper || (isCompletedDay && value < requireNotNull(upper))
        }
        return if (met) GoalStatus.Met else GoalStatus.Unrated
    }
}
