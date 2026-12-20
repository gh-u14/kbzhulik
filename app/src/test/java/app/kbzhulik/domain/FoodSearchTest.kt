package app.kbzhulik.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class FoodSearchTest {
    private fun food(
        id: String,
        name: String,
        kind: FoodKind = FoodKind.Product,
        archived: Boolean = false,
        lastUsedAt: Long? = null,
        tags: List<String> = emptyList(),
    ) = FoodSummary(kind, id, name, archived, lastUsedAt, Nutrients(1.0, 0.0, 0.0, 0.0), tags = tags)

    @Test
    fun `добавление показывает до 50 разных позиций по времени использования`() {
        val all = (1..55).map { food("$it", "Еда $it", lastUsedAt = it.toLong()) }
        for (size in listOf(0, 1, 50, 55)) {
            assertEquals(all.take(size).reversed().take(50), FoodSearch.recent(all.take(size)))
        }
        val again = all.first().copy(lastUsedAt = 60)
        assertEquals(listOf(again), FoodSearch.recent(listOf(all.first(), again)))
        val recipe = again.copy(kind = FoodKind.Recipe, lastUsedAt = 59)
        assertEquals(listOf(again, recipe) + all.takeLast(48).reversed(), FoodSearch.recent(all + again + recipe))
    }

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
        assertEquals(listOf("2"), FoodSearch.dictionary(foods, "")[DictionaryFilter.Recipes].map { it.id })
        assertEquals(listOf("5", "1", "6", "7", "4"), FoodSearch.dictionary(foods, "")[DictionaryFilter.Products].map { it.id })
        assertEquals(6, FoodSearch.dictionary(foods, "")[DictionaryFilter.All].size)
        assertEquals(listOf("4"), FoodSearch.dictionary(foods, "ябл")[DictionaryFilter.All].map { it.id })
    }

    @Test
    fun `счётчики учитывают каждое совпадение один раз и обновляются после архивации`() {
        val items = listOf(
            food("1", "Яблоко", tags = listOf("Яблоко", "Яблочный")),
            food("2", "Груша"),
            food("3", "Пирог", FoodKind.Recipe, tags = listOf("Фрукты")),
            food("4", "Яблочный сок", archived = true),
        )
        fun counts(query: String, source: List<FoodSummary> = items): List<Int> {
            val results = FoodSearch.dictionary(source, query)
            return DictionaryFilter.entries.map { results[it].size }
        }
        assertEquals(listOf(3, 2, 1), counts(""))
        assertEquals(listOf(1, 1, 0), counts(" ЯБЛ "))
        assertEquals(listOf(1, 0, 1), counts("фрукт"))
        assertEquals(listOf(0, 0, 0), counts("рис"))
        assertEquals(listOf(3, 2, 1), counts("  "))
        assertEquals(listOf(2, 1, 1), counts("", items.map { it.copy(archived = it.archived || it.id == "1") }))
    }

    @Test
    fun `четырёхзначные счётчики совпадают с размерами списков`() {
        val items = List(1000) { food(it.toString(), "Рис") } + food("б", "Плов", FoodKind.Recipe)
        val results = FoodSearch.dictionary(items, "")
        assertEquals(1000, results[DictionaryFilter.Products].size)
        assertEquals(1, results[DictionaryFilter.Recipes].size)
        assertEquals(1001, results[DictionaryFilter.All].size)
    }

    @Test
    fun `архив показывает только архивные и фильтрует по типу`() {
        assertEquals(listOf("3"), FoodSearch.archived(foods, "", DictionaryFilter.All).map { it.id })
        assertEquals(emptyList(), FoodSearch.archived(foods, "", DictionaryFilter.Recipes))
        assertEquals(emptyList(), FoodSearch.archived(foods, "овсян", DictionaryFilter.All))
        assertEquals(listOf("3"), FoodSearch.archived(foods, "вод", DictionaryFilter.Products).map { it.id })
    }

    @Test
    fun `ищет по тэгу и по названию, архив в фильтре скрыт`() {
        val tagged = listOf(
            food("1", "Овсянка", tags = listOf("Хлопья")),
            food("2", "Рис"),
            food("3", "Вода", archived = true, tags = listOf("Хлопья"), lastUsedAt = 40),
            food("4", "Гречка", lastUsedAt = 50, tags = listOf("крупа")),
        )
        assertEquals(listOf("1"), FoodSearch.filter(tagged, "хлоп").map { it.id })
        assertEquals(listOf("2"), FoodSearch.filter(tagged, "рис").map { it.id })
        assertEquals(listOf("1"), FoodSearch.filter(tagged, "ХЛОПЬЯ").map { it.id })
        assertEquals(emptyList(), FoodSearch.filter(tagged, "вода"))
        assertEquals(listOf("1"), FoodSearch.dictionary(tagged, "хлопья")[DictionaryFilter.All].map { it.id })
        assertEquals(listOf("3"), FoodSearch.archived(tagged, "хлопья", DictionaryFilter.All).map { it.id })
        assertEquals("4", FoodSearch.recent(tagged, 5).first().id)
    }
}
