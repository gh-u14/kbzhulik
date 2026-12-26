package app.kbzhulik.ui.food

import app.kbzhulik.domain.CustomPortion
import app.kbzhulik.domain.FoodSelection
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.domain.Validation
import app.kbzhulik.domain.ValidationResult

/** Сохраняем незавершённый ввод отдельно от последнего корректного состава. */
data class CompositionDraft(
    val custom: CustomPortion? = null,
    val inputs: Map<Int, String> = emptyMap(),
    val errors: Set<Int> = emptySet(),
    val exactMass: Double? = null,
) {
    fun resized() = CompositionDraft(custom)

    fun change(food: FoodSelection, mass: Double, index: Int, text: String): CompositionDraft {
        val source = custom ?: CustomPortion.from(food.details ?: return this, mass)
        if (index !in source.items.indices) return this
        val draft = copy(inputs = inputs + (index to text))
        val value = (Validation.portionGrams(text) as? ValidationResult.Valid)?.value
            ?: return draft.copy(errors = errors + index)
        // У старых импортированных рецептов выход может отличаться от суммы строк.
        val next = source.edit(if (custom == null) source.mass else mass, index, value)
        if (!next.mass.isFinite()) return draft.copy(errors = errors + index)
        return draft.copy(custom = next.takeIf { it.changed }, errors = errors - index, exactMass = next.mass)
    }

    fun reset(mass: Double): CompositionDraft {
        val original = custom?.let { it.originalMass * (mass / it.mass) } ?: mass
        return CompositionDraft(exactMass = original)
    }

    fun share(food: FoodSelection, grams: Double): String =
        (custom?.unitGrams ?: food.shareGrams)?.let { Format.inputNumber(Nutrition.percentForGrams(grams, it)) }.orEmpty()
}
