package app.kbzhulik.domain

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class BackupTest {
    /** Файл в том виде, как его пишет `JSON.stringify` в PWA: целые числа без «.0». */
    private val pwaFile = """
        {
          "formatVersion": 1,
          "exportedAt": "2026-12-02T13:30:00.000Z",
          "products": [
            {"id": "p1", "name": "Овсянка", "kcal": 370, "protein": 13, "fat": 7, "carbs": 62, "archived": false,
             "createdAt": 1764682200000, "updatedAt": 1764682200000, "lastUsedAt": null},
            {"id": "p2", "name": "Вода", "kcal": 0, "protein": 0, "fat": 0, "carbs": 0, "archived": true,
             "createdAt": 1, "updatedAt": 2, "lastUsedAt": 3}
          ],
          "recipes": [
            {"id": "r1", "name": "Каша", "ingredients": [{"productId": "p1", "grams": 80}, {"productId": "p2", "grams": 220}],
             "cookedWeightGrams": 250, "archived": false, "createdAt": 1, "updatedAt": 1, "lastUsedAt": null}
          ],
          "entries": [
            {"id": "e1", "date": "2026-12-01", "foodKind": "recipe", "foodId": "r1", "nameSnapshot": "Каша", "portionGrams": 125,
             "per100": {"kcal": 118.4, "protein": 4.16, "fat": 2.24, "carbs": 19.84}, "createdAt": 5, "updatedAt": 5}
          ],
          "weights": [{"date": "2026-12-01", "kg": 70.5, "updatedAt": 6}]
        }
    """.trimIndent()

    private fun parseOk(text: String): BackupFile = assertIs<BackupReadResult.Ok>(Backup.parse(text)).data

    private fun failure(text: String): String = assertIs<BackupReadResult.Failed>(Backup.parse(text)).detail

    @Test
    fun `сводка учитывает архив внутри словаря и совпадает с файлом после замены`() = runTest {
        val service = DiaryService(InMemoryDiaryStore(), now = { 1_000L })
        val empty = service.exportBackup()
        assertEquals(BackupSummary(0, 0, 0, 0, 0, 0), Backup.summarize(parseOk(Backup.toJson(empty))))

        val legacy = parseOk(pwaFile)
        service.importBackup(legacy)
        service.archiveFood(FoodKind.Recipe, legacy.recipes.single().id)
        service.setGoal(NutrientMetric.Protein, GoalCondition(GoalMode.Minimum, lower = 10.0), "2026-12-01")
        val current = service.exportBackup()
        val file = parseOk(Backup.toJson(current))
        assertEquals(BackupSummary(2, 1, 1, 1, 2, 1), Backup.summarize(file))
        assertEquals(Backup.summarize(current), Backup.summarize(file))

        failure("{")
        assertEquals(current, service.exportBackup())
        service.importBackup(legacy)
        assertEquals(Backup.summarize(legacy), Backup.summarize(service.exportBackup()))
        service.importBackup(file)
        assertEquals(Backup.summarize(file), Backup.summarize(service.exportBackup()))
    }

    @Test
    fun `читает файл PWA`() {
        val data = parseOk(pwaFile)
        assertEquals(2, data.products.size)
        assertEquals(1, data.recipes.size)
        assertEquals(listOf(RecipeIngredient("p1", 80.0), RecipeIngredient("p2", 220.0)), data.recipes[0].ingredients)
        assertEquals(Nutrients(118.4, 4.16, 2.24, 19.84), data.entries[0].per100)
        assertEquals(FoodKind.Recipe, data.entries[0].foodKind)
        assertEquals(70.5, data.weights[0].kg)
        assertEquals(null, data.products[0].lastUsedAt)
        assertEquals(3L, data.products[1].lastUsedAt)
        assertEquals(BackupSummary(products = 2, recipes = 1, entries = 1, weights = 1, archived = 1), Backup.summarize(data))
    }

    @Test
    fun `экспорт читается обратно без потерь`() {
        val original = parseOk(pwaFile)
        val json = Backup.toJson(Backup.create(original.products, original.recipes, original.entries, original.weights, Instant.parse("2026-12-02T13:30:00Z")))
        val again = parseOk(json)
        assertEquals(original.products.sortedBy { it.id }, again.products)
        assertEquals(original.recipes, again.recipes)
        assertEquals(original.entries, again.entries)
        assertEquals(original.weights, again.weights)
        assertEquals(2, again.formatVersion)
    }

    @Test
    fun `экспорт пишет целые без дробной части и сортирует списки`() {
        val data = parseOk(pwaFile)
        val json = Backup.toJson(Backup.create(data.products.reversed(), data.recipes, data.entries, data.weights, Instant.EPOCH))
        assertTrue("\"kcal\": 370," in json, json)
        assertTrue("\"lastUsedAt\": null" in json)
        assertTrue(json.indexOf("\"id\": \"p1\"") < json.indexOf("\"id\": \"p2\""))
        assertTrue("\"formatVersion\": 2" in json)
        assertTrue("\"exportedAt\": \"1970-01-01T00:00:00Z\"" in json)
    }

    @Test
    fun `не JSON`() {
        assertEquals("это не JSON", failure("{не json"))
        assertEquals("это не JSON", failure(""))
    }

    @Test
    fun `корень не объект и чужая версия`() {
        assertEquals("Корень файла должен быть объектом", failure("[]"))
        assertEquals("Неподдерживаемая версия формата", failure(pwaFile.replace("\"formatVersion\": 1", "\"formatVersion\": 3")))
        assertEquals("Неподдерживаемая версия формата", failure(pwaFile.replace("\"formatVersion\": 1", "\"formatVersion\": \"1\"")))
    }

    @Test
    fun `нет списков и плохое время`() {
        assertEquals(
            "В файле нет списков продуктов, блюд, дневника или веса",
            failure("""{"formatVersion":1,"exportedAt":"2026-12-02T13:30:00Z","products":[],"recipes":[],"entries":[]}"""),
        )
        assertEquals("Некорректное время создания файла", failure(pwaFile.replace("2026-12-02T13:30:00.000Z", "вчера")))
    }

    @Test
    fun `типы и диапазоны проверяются`() {
        assertTrue("Продукт 1" in failure(pwaFile.replace("\"kcal\": 370", "\"kcal\": \"370\"")))
        assertTrue("Продукт 1" in failure(pwaFile.replace("\"kcal\": 370", "\"kcal\": -1")))
        assertTrue("Продукт 1" in failure(pwaFile.replace("\"archived\": false", "\"archived\": \"no\"")))
        assertTrue("Блюдо 1" in failure(pwaFile.replace("\"cookedWeightGrams\": 250", "\"cookedWeightGrams\": 0")))
        assertTrue("Запись дневника 1" in failure(pwaFile.replace("\"portionGrams\": 125", "\"portionGrams\": 0")))
        assertTrue("Запись дневника 1" in failure(pwaFile.replace("\"date\": \"2026-12-01\", \"foodKind\"", "\"date\": \"2026-02-30\", \"foodKind\"")))
        assertTrue("Вес 1" in failure(pwaFile.replace("\"kg\": 70.5", "\"kg\": 0")))
        assertTrue("lastUsedAt" in failure(pwaFile.replace(", \"lastUsedAt\": null}", "}")))
    }

    @Test
    fun `повтор идентификатора отклоняется`() {
        assertEquals("Продукты: повторяющийся идентификатор", failure(pwaFile.replace("\"id\": \"p2\"", "\"id\": \"p1\"")))
    }

    @Test
    fun `идентификатор продукта не может совпадать с блюдом`() {
        assertEquals(
            "Идентификатор продукта совпадает с идентификатором блюда",
            failure(pwaFile.replace("\"id\": \"r1\", \"name\"", "\"id\": \"p1\", \"name\"").replace("\"foodId\": \"r1\"", "\"foodId\": \"p1\"")),
        )
    }

    @Test
    fun `битые ссылки отклоняются`() {
        assertEquals("Блюдо «Каша» ссылается на неизвестный продукт", failure(pwaFile.replace("\"productId\": \"p2\"", "\"productId\": \"nope\"")))
        assertEquals("Запись «Каша» ссылается на неизвестную позицию", failure(pwaFile.replace("\"foodId\": \"r1\"", "\"foodId\": \"nope\"")))
        assertEquals(
            "Запись «Каша» ссылается на неизвестную позицию",
            failure(pwaFile.replace("\"foodKind\": \"recipe\"", "\"foodKind\": \"product\"")),
        )
    }

    @Test
    fun `имя файла содержит дату`() {
        assertEquals("kbzhulik-2026-12-02.json", Backup.filename("2026-12-02"))
    }

    @Test
    fun `экспорт после правки словаря пишет новые КБЖУ записи`() = runTest {
        val store = InMemoryDiaryStore()
        var counter = 0
        val service = DiaryService(store, now = { 1_000L }, newId = { "id-${++counter}" })
        val oatmeal = service.saveProduct(ProductInput(name = "Овсянка", kcal = 370.0, protein = 13.0, fat = 7.0, carbs = 62.0))
        val water = service.saveProduct(ProductInput(name = "Вода", kcal = 0.0, protein = 0.0, fat = 0.0, carbs = 0.0))
        val porridge = service.saveRecipe(
            RecipeInput(
                name = "Каша",
                ingredients = listOf(RecipeIngredient(oatmeal, 80.0), RecipeIngredient(water, 220.0)),
                cookedWeightGrams = 250.0,
            ),
        )
        service.addEntry("2026-12-02", FoodKind.Recipe, porridge, 125.0)
        service.saveProduct(ProductInput(id = oatmeal, name = "Овсянка", kcal = 400.0, protein = 13.0, fat = 7.0, carbs = 62.0))

        val exported = service.exportBackup(Instant.parse("2026-12-02T00:00:00Z"))
        val again = parseOk(Backup.toJson(exported))
        assertEquals(2, again.formatVersion)
        assertEquals(128.0, again.entries.single().per100.kcal, 1e-9)
        assertEquals("Каша", again.entries.single().nameSnapshot)
        assertEquals(125.0, again.entries.single().portionGrams)
    }

    @Test
    fun `старый файл без массы упаковки читается, поле пишется только когда задано`() {
        val original = parseOk(pwaFile)
        assertEquals(null, original.products[0].packageGrams)
        val plain = Backup.toJson(Backup.create(original.products, original.recipes, original.entries, original.weights, Instant.EPOCH))
        assertTrue("packageGrams" !in plain)
        assertEquals(2, parseOk(plain).formatVersion)

        val withNull = pwaFile.replace("\"carbs\": 62", "\"carbs\": 62, \"packageGrams\": null")
        assertEquals(null, parseOk(withNull).products[0].packageGrams)

        val tagged = original.products.map { if (it.id == "p1") it.copy(packageGrams = 330.0) else it }
        val exported = Backup.toJson(Backup.create(tagged, original.recipes, original.entries, original.weights, Instant.EPOCH))
        assertTrue("\"packageGrams\": 330" in exported)
        assertEquals(2, parseOk(exported).formatVersion)
        val again = parseOk(exported)
        assertEquals(330.0, again.products.first { it.id == "p1" }.packageGrams)
        assertEquals(null, again.products.first { it.id == "p2" }.packageGrams)

        assertTrue("масса упаковки" in failure(pwaFile.replace("\"carbs\": 62", "\"carbs\": 62, \"packageGrams\": 0")))
        assertTrue("масса упаковки" in failure(pwaFile.replace("\"carbs\": 62", "\"carbs\": 62, \"packageGrams\": -5")))
        assertTrue("масса упаковки" in failure(pwaFile.replace("\"carbs\": 62", "\"carbs\": 62, \"packageGrams\": \"нет\"")))
    }

    @Test
    fun `старый файл без тэгов читается, тэги пишутся только когда есть`() {
        val original = parseOk(pwaFile)
        assertEquals(emptyList(), original.products[0].tags)
        assertEquals(emptyList(), original.recipes[0].tags)
        val plain = Backup.toJson(Backup.create(original.products, original.recipes, original.entries, original.weights, Instant.EPOCH))
        assertTrue("\"tags\"" !in plain)
        assertEquals(2, parseOk(plain).formatVersion)

        val withTags = original.copy(
            products = original.products.map { if (it.id == "p1") it.copy(tags = listOf("хлопья", "каша")) else it },
            recipes = original.recipes.map { it.copy(tags = listOf("завтрак")) },
        )
        val exported = Backup.toJson(Backup.create(withTags.products, withTags.recipes, withTags.entries, withTags.weights, Instant.EPOCH))
        assertTrue("\"tags\"" in exported)
        assertEquals(2, parseOk(exported).formatVersion)
        val again = parseOk(exported)
        assertEquals(listOf("хлопья", "каша"), again.products.first { it.id == "p1" }.tags)
        assertEquals(emptyList(), again.products.first { it.id == "p2" }.tags)
        assertEquals(listOf("завтрак"), again.recipes.single().tags)

        assertTrue("тэги" in failure(pwaFile.replace("\"name\": \"Овсянка\"", "\"name\": \"Овсянка\", \"tags\": \"хлопья\"")))
        assertTrue("тэги" in failure(pwaFile.replace("\"name\": \"Овсянка\"", "\"name\": \"Овсянка\", \"tags\": 1")))
        assertTrue("тэги" in failure(pwaFile.replace("\"name\": \"Овсянка\"", "\"name\": \"Овсянка\", \"tags\": [1]")))
        assertTrue("тэги" in failure(pwaFile.replace("\"name\": \"Каша\"", "\"name\": \"Каша\", \"tags\": {}")))
        assertEquals(
            emptyList(),
            parseOk(pwaFile.replace("\"name\": \"Овсянка\"", "\"name\": \"Овсянка\", \"tags\": []")).products[0].tags,
        )
    }
}
