package app.kbzhulik.domain

import java.text.Collator
import java.util.Locale

enum class DictionaryFilter { All, Products, Recipes }

object FoodSearch {
    private val ru: Locale = Locale.forLanguageTag("ru")

    private val byName = Comparator<FoodSummary> { a, b ->
        val collator = Collator.getInstance(ru)
        val byText = collator.compare(a.name, b.name)
        if (byText != 0) byText else a.id.compareTo(b.id)
    }

    private fun matches(food: FoodSummary, needle: String): Boolean =
        food.name.lowercase(ru).contains(needle) || food.tags.any { it.lowercase(ru).contains(needle) }

    private fun normalize(query: String): String = query.trim().lowercase(ru)

    /** Поиск при добавлении: часть названия или тэга без учёта регистра, архив скрыт, пустой запрос — пустой список. */
    fun filter(foods: List<FoodSummary>, query: String): List<FoodSummary> {
        val needle = normalize(query)
        if (needle.isEmpty()) return emptyList()
        return foods.filter { !it.archived && matches(it, needle) }.sortedWith(byName)
    }

    /** До [limit] недавно использованных неархивных позиций, самые свежие первыми. */
    fun recent(foods: List<FoodSummary>, limit: Int = 5): List<FoodSummary> =
        foods
            .filter { !it.archived && it.lastUsedAt != null }
            .sortedWith(compareByDescending<FoodSummary> { it.lastUsedAt ?: 0L }.then(byName))
            .take(limit)

    fun dictionary(foods: List<FoodSummary>, query: String, filter: DictionaryFilter): List<FoodSummary> =
        select(foods, query, filter, archived = false)

    /** Архив словаря: только архивные позиции, тот же фильтр и порядок, что у [dictionary]. */
    fun archived(foods: List<FoodSummary>, query: String, filter: DictionaryFilter): List<FoodSummary> =
        select(foods, query, filter, archived = true)

    private fun select(
        foods: List<FoodSummary>,
        query: String,
        filter: DictionaryFilter,
        archived: Boolean,
    ): List<FoodSummary> {
        val needle = normalize(query)
        return foods
            .filter { it.archived == archived }
            .filter {
                when (filter) {
                    DictionaryFilter.All -> true
                    DictionaryFilter.Products -> it.kind == FoodKind.Product
                    DictionaryFilter.Recipes -> it.kind == FoodKind.Recipe
                }
            }
            .filter { needle.isEmpty() || matches(it, needle) }
            .sortedWith(byName)
    }
}
