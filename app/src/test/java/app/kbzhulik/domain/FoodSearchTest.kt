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

    @Test
    fun `каждый пункт проходит три состояния`() {
        for (label in FoodLabel.entries + null) {
            val include = FoodLabelFilter().cycle(label)
            val exclude = include.cycle(label)
            assertEquals(LabelMode.Include, include[label])
            assertEquals(LabelMode.Exclude, exclude[label])
            assertEquals(false, exclude.cycle(label).active)
        }
    }

    @Test
    fun `без класса заменяет обязательные классы и сохраняет исключения`() {
        val filter = FoodLabelFilter().cycle(FoodLabel.Protein).cycle(FoodLabel.Fat)
            .cycle(FoodLabel.Carbs).cycle(FoodLabel.Carbs).cycle(null)
        assertEquals(true, filter.matches(emptySet()))
        assertEquals(false, filter.matches(setOf(FoodLabel.Protein)))
        val required = filter.cycle(FoodLabel.Fat)
        assertEquals(LabelMode.Ignore, required[null])
        assertEquals(true, required.matches(setOf(FoodLabel.Fat)))
        assertEquals(false, required.matches(setOf(FoodLabel.Fat, FoodLabel.Carbs)))
        val anyClass = filter.cycle(null)
        assertEquals(false, anyClass.matches(emptySet()))
        assertEquals(true, anyClass.matches(setOf(FoodLabel.Protein)))
    }

    @Test
    fun `из двух обязательных калорийностей остаётся последняя`() {
        val low = FoodLabel.LowCalorie
        val high = FoodLabel.HighCalorie
        val filter = FoodLabelFilter().cycle(low).cycle(high)
        assertEquals(LabelMode.Ignore, filter[low])
        assertEquals(LabelMode.Ignore, filter.cycle(low)[high])
        assertEquals(LabelMode.Exclude, filter.cycle(high).cycle(low)[high])
    }

    @Test
    fun `счётчики учитывают запрос все требования и каждое исключение до выбора типа`() {
        val product = food("1", "Сыр").copy(per100 = Nutrients(300.0, 20.0, 15.0, 0.0))
        val recipe = food("2", "Омлет", FoodKind.Recipe, tags = listOf("сыр")).copy(per100 = product.per100)
        val items = listOf(product, recipe, product.copy(name = "Молоко"),
            product.copy(archived = true), product.copy(per100 = Nutrients(450.0, 20.0, 15.0, 0.0)),
            product.copy(per100 = Nutrients(350.0, 20.0, 15.0, 30.0)),
            product.copy(per100 = Nutrients(150.0, 20.0, 0.0, 0.0)), recipe.copy(per100 = null))
        val filter = FoodLabelFilter().cycle(FoodLabel.Protein).cycle(FoodLabel.Fat)
            .cycle(FoodLabel.HighCalorie).cycle(FoodLabel.HighCalorie)
            .cycle(FoodLabel.Carbs).cycle(FoodLabel.Carbs)
        val results = FoodSearch.dictionary(items, " СЫР ", filter)
        assertEquals(listOf(recipe, product), results[DictionaryFilter.All])
        assertEquals(listOf(product), results[DictionaryFilter.Products])
        assertEquals(listOf(recipe), results[DictionaryFilter.Recipes])
        assertEquals(emptyList(), FoodSearch.dictionary(items, "сыр", filter.cycle(FoodLabel.LowCalorie))[DictionaryFilter.All])
        assertEquals(listOf(recipe.copy(per100 = null)), FoodSearch.dictionary(items, "сыр", filter.cycle(null))[DictionaryFilter.Recipes])
        assertEquals(2, FoodSearch.dictionary(items, "сыр", FoodLabelFilter())[DictionaryFilter.Recipes].size)
    }
}
