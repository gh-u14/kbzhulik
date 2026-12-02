package app.kbzhulik.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class FoodSearchTest {
    private fun food(id: String, name: String, kind: FoodKind = FoodKind.Product, archived: Boolean = false, lastUsedAt: Long? = null) =
        FoodSummary(kind, id, name, archived, lastUsedAt, Nutrients(1.0, 0.0, 0.0, 0.0))

    private val foods = listOf(
        food("1", "Овсянка", lastUsedAt = 10),
        food("2", "Овсяное молоко", FoodKind.Recipe, lastUsedAt = 30),
        food("3", "Вода", archived = true, lastUsedAt = 40),
        food("4", "Яблоко", lastUsedAt = 20),
        food("5", "Гречка", lastUsedAt = 15),
        food("6", "Рис", lastUsedAt = 12),
        food("7", "Творог", lastUsedAt = 11),
    )

    @Test
    fun `ищет по части названия без учёта регистра и скрывает архив`() {
        assertEquals(listOf("1", "2"), FoodSearch.filter(foods, "ОВС").map { it.id })
        assertEquals(emptyList(), FoodSearch.filter(foods, "вода"))
        assertEquals(emptyList(), FoodSearch.filter(foods, "  "))
    }

    @Test
    fun `продукты и блюда ищутся вместе`() {
        val kinds = FoodSearch.filter(foods, "овс").map { it.kind }.toSet()
        assertEquals(setOf(FoodKind.Product, FoodKind.Recipe), kinds)
    }

    @Test
    fun `недавние — до пяти, без архива, самые свежие первыми`() {
        val recent = FoodSearch.recent(foods, 5)
        assertEquals(listOf("2", "4", "5", "6", "7"), recent.map { it.id })
        assertEquals(5, recent.map { it.id }.toSet().size)
    }

    @Test
    fun `ни разу не использованные в недавние не попадают`() {
        assertEquals(emptyList(), FoodSearch.recent(listOf(food("1", "Новое")), 5))
    }

    @Test
    fun `словарь фильтруется по типу и сортируется по имени`() {
        assertEquals(listOf("2"), FoodSearch.dictionary(foods, "", DictionaryFilter.Recipes).map { it.id })
        assertEquals(listOf("5", "1", "6", "7", "4"), FoodSearch.dictionary(foods, "", DictionaryFilter.Products).map { it.id })
        assertEquals(6, FoodSearch.dictionary(foods, "", DictionaryFilter.All).size)
        assertEquals(listOf("4"), FoodSearch.dictionary(foods, "ябл", DictionaryFilter.All).map { it.id })
    }

    @Test
    fun `архив показывает только архивные и фильтрует по типу`() {
        assertEquals(listOf("3"), FoodSearch.archived(foods, "", DictionaryFilter.All).map { it.id })
        assertEquals(emptyList(), FoodSearch.archived(foods, "", DictionaryFilter.Recipes))
        assertEquals(emptyList(), FoodSearch.archived(foods, "овсян", DictionaryFilter.All))
        assertEquals(listOf("3"), FoodSearch.archived(foods, "вод", DictionaryFilter.Products).map { it.id })
    }
}
