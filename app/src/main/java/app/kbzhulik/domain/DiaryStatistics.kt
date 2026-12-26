package app.kbzhulik.domain

import java.io.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters.previousOrSame

enum class StatisticsPeriod(val rollingDays: Long? = null) {
    Week, Month, Year, Last7(7), Last14(14), Last30(30), Last60(60), Last90(90), Custom;

    val calendar: Boolean get() = this == Week || this == Month || this == Year

    fun dates(date: LocalDate): ClosedRange<LocalDate> = when (this) {
        Week -> date.with(previousOrSame(DayOfWeek.MONDAY)).let { it..it.plusDays(6) }
        Month -> date.withDayOfMonth(1)..date.withDayOfMonth(date.lengthOfMonth())
        Year -> date.withDayOfYear(1)..date.withDayOfYear(date.lengthOfYear())
        else -> date.minusDays(requireNotNull(rollingDays) - 1)..date
    }

    fun shift(date: LocalDate, step: Long): LocalDate = when (this) {
        Week -> date.plusWeeks(step)
        Month -> date.plusMonths(step)
        Year -> date.plusYears(step)
        else -> date.plusDays(requireNotNull(rollingDays) * step)
    }
}

internal const val MaxCustomStatisticsDays = 365L

internal fun ClosedRange<LocalDate>.calendarDays(): Long = ChronoUnit.DAYS.between(start, endInclusive) + 1

internal fun validStatisticsDates(start: LocalDate, end: LocalDate, today: LocalDate): Boolean =
    start.year in 0..9999 && end.year in 0..9999 && end <= today &&
        (start..end).calendarDays() in 1..MaxCustomStatisticsDays

/** Для календарных периодов anchor — опорный день, для остальных — последний день. */
data class StatisticsSelection(
    val period: StatisticsPeriod,
    val anchor: LocalDate,
    val customStart: LocalDate? = null,
) : Serializable {
    init {
        require((period == StatisticsPeriod.Custom) == (customStart != null))
        if (customStart != null) {
            require(validStatisticsDates(customStart, anchor, anchor))
        }
    }

    val dates: ClosedRange<LocalDate>
        get() = customStart?.let { it..anchor } ?: period.dates(anchor)

    fun choose(next: StatisticsPeriod, today: LocalDate): StatisticsSelection {
        require(next != StatisticsPeriod.Custom)
        return StatisticsSelection(next, if (next.calendar) anchor else today)
    }

    fun moved(step: Long, today: LocalDate): StatisticsSelection? {
        val delta = dates.calendarDays() * step
        val nextAnchor = if (period.calendar) period.shift(anchor, step) else anchor.plusDays(delta)
        val nextStart = customStart?.plusDays(delta)
        if (nextAnchor.year !in 0..9999 || (!period.calendar && nextAnchor > today) ||
            (nextStart != null && nextStart.year !in 0..9999)) return null
        val next = StatisticsSelection(period, nextAnchor, nextStart)
        return next.takeIf { it.dates.start.year in 0..9999 && it.dates.endInclusive.year in 0..9999 }
    }
}

enum class StatisticsInterval {
    Day, Week, Month;

    fun start(date: LocalDate): LocalDate = when (this) {
        Day -> date
        Week -> date.with(previousOrSame(DayOfWeek.MONDAY))
        Month -> date.withDayOfMonth(1)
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
    val weightKg: Double?,
    val rollingWeightKg: Double? = null,
) {
    fun status(metric: NutrientMetric, completed: Boolean) = GoalAssessment.status(
        goals[metric], nutrients?.let(metric::valueIn) ?: 0.0, nutrients != null, completed,
    )
}

data class GoalResults(val met: Int, val eligible: Int) {
    val fraction: Double? get() = if (eligible == 0) null else met.toDouble() / eligible
}

data class NutrientSource(val food: FoodRef?, val name: String, val amount: Double, val fraction: Double)

data class FoodFrequency(val food: FoodRef?, val name: String, val days: Int, val calendarDays: Int) {
    val fraction: Double get() = days.toDouble() / calendarDays
}

private data class FoodTotal(val frequency: FoodFrequency, val nutrients: Nutrients)

private fun List<FoodTotal>.sources(metric: NutrientMetric): List<NutrientSource> {
    val total = sumOf { metric.valueIn(it.nutrients) }
    if (total == 0.0) return emptyList()
    return mapNotNull {
        val amount = metric.valueIn(it.nutrients)
        if (amount > 0) NutrientSource(it.frequency.food, it.frequency.name, amount, amount / total) else null
    }.sortedWith(compareByDescending<NutrientSource> { it.amount }.thenBy { it.name })
}

data class NutrientStatistics(
    val average: Double?,
    val minimum: Double?,
    val maximum: Double?,
    val previousAverage: Double?,
    val goals: GoalResults,
    val sources: List<NutrientSource> = emptyList(),
) {
    val change: Double? get() = if (average != null && previousAverage != null) average - previousAverage else null
}

data class WeightStatistics(
    val average: Double?,
    val first: WeightRecord?,
    val last: WeightRecord?,
    val count: Int,
    val previousAverage: Double? = null,
) {
    val averageChange: Double? get() = if (average != null && previousAverage != null) average - previousAverage else null
    val change: Double? get() = if (count > 1 && first != null && last != null) last.kg - first.kg else null
}

data class CalorieSplit(val dictionary: Double, val manual: Double) {
    val total = dictionary + manual
    val manualFraction = manual / total
    val dictionaryFraction = dictionary / total
}

data class MacroShares(val protein: Double, val fat: Double, val carbs: Double)

private fun Nutrients.energyShares(): MacroShares? {
    val proteinEnergy = protein * 4
    val fatEnergy = fat * 9
    val carbEnergy = carbs * 4
    val total = proteinEnergy + fatEnergy + carbEnergy
    if (total == 0.0) return null
    return MacroShares(proteinEnergy / total, fatEnergy / total, carbEnergy / total)
}

data class DiaryStatistics(
    val dates: ClosedRange<LocalDate>,
    val included: ClosedRange<LocalDate>?,
    val previous: ClosedRange<LocalDate>?,
    val interval: StatisticsInterval,
    val days: List<StatisticsDay>,
    val today: StatisticsDay?,
    val foodDays: Int,
    val nutrients: Map<NutrientMetric, NutrientStatistics>,
    val weight: WeightStatistics,
    val frequentFoods: List<FoodFrequency> = emptyList(),
    val calorieGoalFraction: Float? = null,
    val frequentProducts: List<FoodFrequency> = emptyList(),
) {
    val calorieSplit = nutrients.getValue(NutrientMetric.Calories).sources.takeIf { it.isNotEmpty() }?.let { sources ->
        // Sources contain only positive amounts. Manual entries have no dictionary reference.
        CalorieSplit(
            dictionary = sources.sumOf { if (it.food != null) it.amount else 0.0 },
            manual = sources.sumOf { if (it.food == null) it.amount else 0.0 },
        )
    }
    val macroShares = Nutrition.sum(days.mapNotNull { it.nutrients }).energyShares()

    val points: List<StatisticsPoint> = days.groupBy { interval.start(it.date) }.values.map { group ->
        val food = group.mapNotNull { it.nutrients }
        val mass = group.mapNotNull { it.weightKg }
        StatisticsPoint(
            group.first().date..group.last().date,
            if (food.isEmpty()) null else Nutrition.scale(Nutrition.sum(food), 1.0 / food.size),
            mass.mean(), food.size, mass.size,
        )
    }
}

internal class StatisticsWindow(selection: StatisticsSelection, val today: LocalDate) {
    constructor(period: StatisticsPeriod, date: LocalDate, today: LocalDate) : this(StatisticsSelection(period, date), today)

    private val period = selection.period
    val dates = selection.dates
    val included: ClosedRange<LocalDate>? = if (today < dates.start) null else dates.start..minOf(today, dates.endInclusive)
    val previous: ClosedRange<LocalDate>? = included?.let {
        if (!period.calendar) {
            dates.start.minusDays(dates.calendarDays())..dates.start.minusDays(1)
        } else {
            val prior = period.dates(dates.start.minusDays(1))
            if (today > dates.endInclusive) prior else {
                val offset = ChronoUnit.DAYS.between(dates.start, today)
                prior.start..minOf(prior.start.plusDays(offset), prior.endInclusive)
            }
        }
    }

    val weightStart = minOf(
        dates.start.minusDays(6),
        if (period.calendar) dates.start else previous?.start ?: dates.start,
    )

    fun calculate(
        totals: Map<String, Nutrients>,
        weights: List<WeightRecord>,
        history: List<GoalChange>,
        entries: Map<String, List<DiaryEntry>> = emptyMap(),
        recipeProducts: (String) -> List<Product> = { emptyList() },
    ): DiaryStatistics {
        val changes = history.sortedBy { it.date }
        var index = 0
        val active = mutableMapOf<NutrientMetric, GoalCondition>()
        val byDate = weights.associateBy { it.date }
        val days = generateSequence(dates.start) { it.plusDays(1) }.takeWhile { it in dates }.map { day ->
            val key = DateKeys.format(day)
            while (index < changes.size && changes[index].date <= key) {
                val change = changes[index++]
                active[change.metric] = change.condition
            }
            val kg = byDate[key]?.kg?.takeIf { day <= today }
            val rolling = kg?.let {
                (0L..6L).mapNotNull { offset -> byDate[DateKeys.format(day.minusDays(offset))]?.kg }
                    .takeIf { it.size >= 3 }?.average()
            }
            StatisticsDay(
                day, totals[key].takeIf { day <= today }, active.toMap(),
                kg, rolling,
            )
        }.toList()
        val measured = weights.filter { included?.contains(LocalDate.parse(it.date)) == true }.sortedBy { it.date }
        val previousWeight = if (!period.calendar) weights.filter {
            previous?.contains(LocalDate.parse(it.date)) == true
        }.map { it.kg }.mean() else null
        val interval = if (period == StatisticsPeriod.Year) StatisticsInterval.Month else StatisticsInterval.Day
        val foodDays = days.filter { it.nutrients != null }
        val previousFood = previous?.let { range ->
            val keys = DateKeys.format(range.start)..DateKeys.format(range.endInclusive)
            totals.filterKeys { it in keys }.values
        }.orEmpty()
        val calendarDays = included?.calendarDays()?.toInt() ?: 0
        val productDays = mutableMapOf<String, MutableSet<String>>()
        val productNames = mutableMapOf<String, String>()
        fun recordProduct(id: String, name: String, dates: Set<String>) {
            productNames[id] = name
            productDays.getOrPut(id) { mutableSetOf() }.addAll(dates)
        }
        val frequencyOrder = compareByDescending<FoodFrequency> { it.days }.thenBy { it.name }
        val foods = foodDays.flatMap { entries[DateKeys.format(it.date)].orEmpty() }
            .groupBy { entry -> entry.foodKind?.let { FoodRef(it, entry.foodId) } }
            .map { (food, portions) ->
                val datesEaten = portions.mapTo(mutableSetOf()) { it.date }
                val name = if (food == null) "Непредвиденные трапезы" else portions.last().nameSnapshot
                when (food?.kind) {
                    FoodKind.Product -> recordProduct(food.id, name, datesEaten)
                    FoodKind.Recipe -> {
                        val regular = portions.filter { it.custom == null }.mapTo(mutableSetOf()) { it.date }
                        if (regular.isNotEmpty()) recipeProducts(food.id).forEach { recordProduct(it.id, it.name, regular) }
                        for (entry in portions) entry.custom?.items?.forEach {
                            recordProduct(it.productId, it.name, setOf(entry.date))
                        }
                    }
                    null -> Unit
                }
                val frequency = FoodFrequency(food, name, datesEaten.size, calendarDays)
                FoodTotal(frequency, Nutrition.summarize(portions))
            }
        val completed = foodDays.filter { it.date < today }
        val summaries = NutrientMetric.entries.associateWith { metric ->
            val values = foodDays.map { metric.valueIn(requireNotNull(it.nutrients)) }
            val statuses = completed.map { it.status(metric, completed = true) }
            NutrientStatistics(
                values.mean(), values.minOrNull(), values.maxOrNull(), previousFood.map(metric::valueIn).mean(),
                GoalResults(statuses.count { it == GoalStatus.Met }, statuses.count { it != GoalStatus.Unrated }),
                foods.sources(metric),
            )
        }
        // Даже для прошлых периодов сравниваем среднее с сегодняшней целью.
        val todayKey = DateKeys.format(today)
        val calorieGoal = changes.lastOrNull { it.metric == NutrientMetric.Calories && it.date <= todayKey }?.condition
        return DiaryStatistics(
            dates, included, previous, interval, days, days.find { it.date == today }, foodDays.size, summaries,
            WeightStatistics(measured.map { it.kg }.mean(), measured.firstOrNull(), measured.lastOrNull(), measured.size, previousWeight),
            foods.map { it.frequency }.filter { it.food != null }.sortedWith(frequencyOrder),
            frequentProducts = productDays.map { (id, datesEaten) ->
                FoodFrequency(FoodRef(FoodKind.Product, id), productNames.getValue(id), datesEaten.size, calendarDays)
            }.sortedWith(frequencyOrder),
            calorieGoalFraction = calorieGoal?.fraction(summaries.getValue(NutrientMetric.Calories).average),
        )
    }
}

private fun List<Double>.mean() = if (isEmpty()) null else average()
