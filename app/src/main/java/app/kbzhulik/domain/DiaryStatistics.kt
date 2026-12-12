package app.kbzhulik.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters.previousOrSame

enum class StatisticsPeriod {
    Week, Month, Year;

    fun dates(date: LocalDate): ClosedRange<LocalDate> = when (this) {
        Week -> date.with(previousOrSame(DayOfWeek.MONDAY)).let { it..it.plusDays(6) }
        Month -> date.withDayOfMonth(1)..date.withDayOfMonth(date.lengthOfMonth())
        Year -> date.withDayOfYear(1)..date.withDayOfYear(date.lengthOfYear())
    }
}

data class StatisticsPoint(
    val dates: ClosedRange<LocalDate>,
    val nutrients: Nutrients?,
    val weightKg: Double?,
    val foodDays: Int,
    val measurements: Int,
)

data class StatisticsDay(
    val date: LocalDate,
    val nutrients: Nutrients?,
    val goals: Map<NutrientMetric, GoalCondition>,
) {
    fun status(metric: NutrientMetric, completed: Boolean) = GoalAssessment.status(
        goals[metric], nutrients?.let(metric::valueIn) ?: 0.0, nutrients != null, completed,
    )
}

data class GoalResults(val met: Int, val eligible: Int) {
    val fraction: Double? get() = if (eligible == 0) null else met.toDouble() / eligible
}

data class NutrientStatistics(
    val average: Double?,
    val minimum: Double?,
    val maximum: Double?,
    val previousAverage: Double?,
    val goals: GoalResults,
) {
    val change: Double? get() = if (average != null && previousAverage != null) average - previousAverage else null
}

data class WeightStatistics(
    val average: Double?,
    val first: WeightRecord?,
    val last: WeightRecord?,
    val count: Int,
) {
    val change: Double? get() = if (count > 1 && first != null && last != null) last.kg - first.kg else null
}

data class DiaryStatistics(
    val dates: ClosedRange<LocalDate>,
    val included: ClosedRange<LocalDate>?,
    val previous: ClosedRange<LocalDate>?,
    val points: List<StatisticsPoint>,
    val days: List<StatisticsDay>,
    val today: StatisticsDay?,
    val foodDays: Int,
    val nutrients: Map<NutrientMetric, NutrientStatistics>,
    val weight: WeightStatistics,
)

internal class StatisticsWindow(val period: StatisticsPeriod, date: LocalDate, val today: LocalDate) {
    val dates = period.dates(date)
    val included: ClosedRange<LocalDate>? = if (today < dates.start) null else dates.start..minOf(today, dates.endInclusive)
    val previous: ClosedRange<LocalDate>? = included?.let {
        val prior = period.dates(dates.start.minusDays(1))
        if (today > dates.endInclusive) prior else {
            val offset = ChronoUnit.DAYS.between(dates.start, today)
            prior.start..minOf(prior.start.plusDays(offset), prior.endInclusive)
        }
    }

    fun calculate(
        totals: Map<String, Nutrients>,
        weights: List<WeightRecord>,
        history: List<GoalChange>,
    ): DiaryStatistics {
        val changes = history.sortedBy { it.date }
        var index = 0
        val active = mutableMapOf<NutrientMetric, GoalCondition>()
        val days = generateSequence(dates.start) { it.plusDays(1) }.takeWhile { it in dates }.map { day ->
            val key = DateKeys.format(day)
            while (index < changes.size && changes[index].date <= key) {
                val change = changes[index++]
                active[change.metric] = change.condition
            }
            StatisticsDay(day, totals[key], active.toMap())
        }.toList()
        val measured = weights.sortedBy { it.date }
        val byDate = measured.associateBy { it.date }
        val groups = when (period) {
            StatisticsPeriod.Year -> days.groupBy { it.date.month }.values
            StatisticsPeriod.Week, StatisticsPeriod.Month -> days.map { listOf(it) }
        }
        val points = groups.map { group ->
            val food = group.mapNotNull { it.nutrients }
            val mass = group.mapNotNull { byDate[DateKeys.format(it.date)]?.kg }
            StatisticsPoint(
                group.first().date..group.last().date,
                if (food.isEmpty()) null else Nutrition.scale(Nutrition.sum(food), 1.0 / food.size),
                mass.mean(), food.size, mass.size,
            )
        }
        val foodDays = days.filter { it.nutrients != null }
        val previousFood = previous?.let { range ->
            val keys = DateKeys.format(range.start)..DateKeys.format(range.endInclusive)
            totals.filterKeys { it in keys }.values
        }.orEmpty()
        val completed = foodDays.filter { it.date < today }
        val summaries = NutrientMetric.entries.associateWith { metric ->
            val values = foodDays.map { metric.valueIn(requireNotNull(it.nutrients)) }
            val statuses = completed.map { it.status(metric, completed = true) }
            NutrientStatistics(
                values.mean(), values.minOrNull(), values.maxOrNull(), previousFood.map(metric::valueIn).mean(),
                GoalResults(statuses.count { it == GoalStatus.Met }, statuses.count { it != GoalStatus.Unrated }),
            )
        }
        return DiaryStatistics(
            dates, included, previous, points, days, days.find { it.date == today }, foodDays.size, summaries,
            WeightStatistics(measured.map { it.kg }.mean(), measured.firstOrNull(), measured.lastOrNull(), measured.size),
        )
    }
}

private fun List<Double>.mean() = if (isEmpty()) null else average()
