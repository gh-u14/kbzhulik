package app.kbzhulik.domain

enum class FoodLabel { Protein, Fat, Carbs, LowCalorie, HighCalorie }

val FoodSummary.labels: Set<FoodLabel>
    get() = per100?.let(::foodLabels).orEmpty()

val DiaryEntry.labels: Set<FoodLabel>
    get() = foodLabels(labelPer100)

/** Расчётная энергия нужна только для долей БЖУ. Калорийность берём из состава. */
fun foodLabels(per100: Nutrients): Set<FoodLabel> = buildSet {
    val (kcal, protein, fat, carbs) = per100
    val energy = 4 * protein + 9 * fat + 4 * carbs
    if (protein >= 15 || (protein >= 8 && energy > 0 && 4 * protein / energy >= 0.30)) add(FoodLabel.Protein)
    if (fat >= 10 || (fat >= 5 && energy > 0 && 9 * fat / energy >= 0.40)) add(FoodLabel.Fat)
    if (carbs >= 30 || (carbs >= 15 && energy > 0 && 4 * carbs / energy >= 0.50)) add(FoodLabel.Carbs)
    when {
        kcal < 80 -> add(FoodLabel.LowCalorie)
        kcal >= 300 -> add(FoodLabel.HighCalorie)
    }
}
