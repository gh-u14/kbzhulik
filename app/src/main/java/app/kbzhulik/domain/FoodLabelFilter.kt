package app.kbzhulik.domain

enum class LabelMode { Ignore, Include, Exclude }

/** null обозначает пункт «Без класса». Храним только активные условия. */
class FoodLabelFilter private constructor(private val modes: Map<FoodLabel?, LabelMode>) {
    constructor() : this(emptyMap())

    val active get() = modes.isNotEmpty()

    operator fun get(label: FoodLabel?) = modes[label] ?: LabelMode.Ignore

    fun cycle(label: FoodLabel?): FoodLabelFilter {
        val next = modes.toMutableMap()
        when (get(label)) {
            LabelMode.Ignore -> {
                next.keys.removeAll { other ->
                    modes[other] == LabelMode.Include && (
                        label == null || other == null ||
                            label == FoodLabel.LowCalorie && other == FoodLabel.HighCalorie ||
                            label == FoodLabel.HighCalorie && other == FoodLabel.LowCalorie
                        )
                }
                next[label] = LabelMode.Include
            }
            LabelMode.Include -> next[label] = LabelMode.Exclude
            LabelMode.Exclude -> next.remove(label)
        }
        return FoodLabelFilter(next)
    }

    fun matches(labels: Set<FoodLabel>) = modes.all { (label, mode) ->
        val present = if (label == null) labels.isEmpty() else label in labels
        present == (mode == LabelMode.Include)
    }
}
