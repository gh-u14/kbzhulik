package app.kbzhulik.domain

import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Формат v2 добавляет историю целей. При чтении v1 история считается пустой. */
data class BackupFile(
    val formatVersion: Int,
    val exportedAt: String,
    val products: List<Product>,
    val recipes: List<Recipe>,
    val entries: List<DiaryEntry>,
    val weights: List<WeightRecord>,
    val goalHistory: List<GoalChange> = emptyList(),
)

data class BackupSummary(
    val products: Int,
    val recipes: Int,
    val entries: Int,
    val weights: Int,
    val archived: Int,
    val goalChanges: Int = 0,
)

sealed interface BackupReadResult {
    data class Ok(val data: BackupFile) : BackupReadResult

    /** [detail] — причина для показа после фразы «Файл нельзя восстановить». */
    data class Failed(val detail: String) : BackupReadResult
}

object Backup {
    const val FORMAT_VERSION = 2

    fun supportsVersion(version: Int): Boolean = version == 1 || version == FORMAT_VERSION

    const val MAX_FILE_BYTES = 15_000_000
    const val MAX_RECORDS = 200_000

    @OptIn(ExperimentalSerializationApi::class)
    private val prettyJson = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
    }

    private class ReadError(message: String) : Exception(message)

    private fun fail(message: String): Nothing = throw ReadError(message)

    // ---------- запись ----------

    fun create(
        products: List<Product>,
        recipes: List<Recipe>,
        entries: List<DiaryEntry>,
        weights: List<WeightRecord>,
        exportedAt: Instant,
        goalHistory: List<GoalChange> = emptyList(),
    ): BackupFile = BackupFile(
        formatVersion = FORMAT_VERSION,
        exportedAt = exportedAt.toString(),
        products = products.map { it.copy() }.sortedBy { it.id },
        recipes = recipes.map { it.copy(ingredients = it.ingredients.map { ingredient -> ingredient.copy() }) }.sortedBy { it.id },
        entries = entries.map { it.copy(per100 = it.per100.copy()) }.sortedBy { it.id },
        weights = weights.map { it.copy() }.sortedBy { it.date },
        goalHistory = goalHistory.sortedWith(compareBy({ it.metric.key }, { it.date })),
    )

    fun toJson(file: BackupFile): String = prettyJson.encodeToString(JsonElement.serializer(), toElement(file))

    private fun num(value: Double): JsonPrimitive =
        if (value == Math.rint(value) && Math.abs(value) < 1e15) JsonPrimitive(value.toLong()) else JsonPrimitive(value)

    private fun tagArray(tags: List<String>): JsonArray = buildJsonArray {
        for (tag in tags) add(JsonPrimitive(tag))
    }

    private fun nutrients(value: Nutrients): JsonObject = buildJsonObject {
        put("kcal", num(value.kcal))
        put("protein", num(value.protein))
        put("fat", num(value.fat))
        put("carbs", num(value.carbs))
    }

    private fun toElement(file: BackupFile): JsonObject = buildJsonObject {
        put("formatVersion", file.formatVersion)
        put("exportedAt", file.exportedAt)
        put(
            "products",
            buildJsonArray {
                for (p in file.products) {
                    add(
                        buildJsonObject {
                            put("id", p.id)
                            put("name", p.name)
                            put("kcal", num(p.kcal))
                            put("protein", num(p.protein))
                            put("fat", num(p.fat))
                            put("carbs", num(p.carbs))
                            if (p.packageGrams != null) put("packageGrams", num(p.packageGrams))
                            if (p.tags.isNotEmpty()) put("tags", tagArray(p.tags))
                            put("archived", p.archived)
                            put("createdAt", p.createdAt)
                            put("updatedAt", p.updatedAt)
                            if (p.lastUsedAt == null) put("lastUsedAt", JsonNull) else put("lastUsedAt", p.lastUsedAt)
                        },
                    )
                }
            },
        )
        put(
            "recipes",
            buildJsonArray {
                for (r in file.recipes) {
                    add(
                        buildJsonObject {
                            put("id", r.id)
                            put("name", r.name)
                            put(
                                "ingredients",
                                buildJsonArray {
                                    for (i in r.ingredients) {
                                        add(
                                            buildJsonObject {
                                                put("productId", i.productId)
                                                put("grams", num(i.grams))
                                            },
                                        )
                                    }
                                },
                            )
                            put("cookedWeightGrams", num(r.cookedWeightGrams))
                            if (r.tags.isNotEmpty()) put("tags", tagArray(r.tags))
                            put("archived", r.archived)
                            put("createdAt", r.createdAt)
                            put("updatedAt", r.updatedAt)
                            if (r.lastUsedAt == null) put("lastUsedAt", JsonNull) else put("lastUsedAt", r.lastUsedAt)
                        },
                    )
                }
            },
        )
        put(
            "entries",
            buildJsonArray {
                for (e in file.entries) {
                    add(
                        buildJsonObject {
                            put("id", e.id)
                            put("date", e.date)
                            e.custom?.let { put("customPortion", customJson(it)) }
                            put("foodKind", e.foodKind?.json ?: ManualMeal.KIND)
                            val meal = e.manual
                            if (meal == null) put("foodId", e.foodId)
                            else put("manual", buildJsonObject {
                                meal.kcal?.let { put("kcal", num(it)) }
                                meal.protein?.let { put("protein", num(it)) }
                                meal.fat?.let { put("fat", num(it)) }
                                meal.carbs?.let { put("carbs", num(it)) }
                            })
                            put("nameSnapshot", e.nameSnapshot)
                            put("portionGrams", num(e.portionGrams))
                            put("per100", nutrients(e.per100))
                            if (e.labelPer100 != e.per100) put("labelPer100", nutrients(e.labelPer100))
                            put("createdAt", e.createdAt)
                            put("updatedAt", e.updatedAt)
                        },
                    )
                }
            },
        )
        put(
            "weights",
            buildJsonArray {
                for (w in file.weights) {
                    add(
                        buildJsonObject {
                            put("date", w.date)
                            put("kg", num(w.kg))
                            put("updatedAt", w.updatedAt)
                        },
                    )
                }
            },
        )
        if (file.formatVersion == FORMAT_VERSION) {
            put("goalHistory", buildJsonArray {
                for (change in file.goalHistory) {
                    add(buildJsonObject {
                        put("metric", change.metric.key)
                        put("date", change.date)
                        put("mode", change.condition.mode.key)
                        change.condition.lower?.let { put("lower", num(it)) }
                        change.condition.upper?.let { put("upper", num(it)) }
                    })
                }
            })
        }
    }

    // ---------- чтение ----------

    fun summarize(data: BackupFile): BackupSummary = BackupSummary(
        products = data.products.size,
        recipes = data.recipes.size,
        entries = data.entries.size,
        weights = data.weights.size,
        archived = data.products.count { it.archived } + data.recipes.count { it.archived },
        goalChanges = data.goalHistory.size,
    )

    /** Читает файл целиком и проверяет его. Базу не трогает. */
    fun parse(text: String): BackupReadResult {
        val root = try {
            Json.parseToJsonElement(text)
        } catch (_: SerializationException) {
            return BackupReadResult.Failed("это не JSON")
        } catch (_: IllegalArgumentException) {
            return BackupReadResult.Failed("это не JSON")
        }
        return validate(root)
    }

    fun validate(raw: JsonElement): BackupReadResult = try {
        BackupReadResult.Ok(read(raw))
    } catch (error: ReadError) {
        BackupReadResult.Failed(error.message ?: "Файл повреждён")
    } catch (_: RuntimeException) {
        BackupReadResult.Failed("Файл повреждён")
    }

    private fun read(raw: JsonElement): BackupFile {
        val root = raw as? JsonObject ?: fail("Корень файла должен быть объектом")
        val version = when (root["formatVersion"]?.takeIf(::isNumber)?.let { number(it, "formatVersion") }) {
            1.0 -> 1
            FORMAT_VERSION.toDouble() -> FORMAT_VERSION
            else -> fail("Неподдерживаемая версия формата")
        }
        val goalItems = if (version == FORMAT_VERSION) {
            root["goalHistory"] as? JsonArray ?: fail("История целей: ожидается список")
        } else {
            if ("goalHistory" in root) fail("Для истории целей требуется формат версии 2")
            JsonArray(emptyList())
        }
        val exportedAt = root["exportedAt"]
        if (!isString(exportedAt) || !isTimestampText(string(exportedAt, "exportedAt"))) {
            fail("Некорректное время создания файла")
        }
        val productItems = root["products"] as? JsonArray
        val recipeItems = root["recipes"] as? JsonArray
        val entryItems = root["entries"] as? JsonArray
        val weightItems = root["weights"] as? JsonArray
        if (productItems == null || recipeItems == null || entryItems == null || weightItems == null) {
            fail("В файле нет списков продуктов, блюд, дневника или веса")
        }
        if (productItems.size + recipeItems.size + entryItems.size + weightItems.size + goalItems.size > MAX_RECORDS) {
            fail("Файл слишком большой")
        }

        val products = productItems.mapIndexed(::readProduct)
        val recipes = recipeItems.mapIndexed(::readRecipe)
        val entries = entryItems.mapIndexed(::readEntry)
        val weights = weightItems.mapIndexed(::readWeight)
        val goalHistory = goalItems.mapIndexed(::readGoalChange)
        assertUnique(goalHistory.map { "${it.metric.key}/${it.date}" }, "История целей")

        assertUnique(products.map { it.id }, "Продукты")
        assertUnique(recipes.map { it.id }, "Блюда")
        assertUnique(entries.map { it.id }, "Дневник")
        assertUnique(weights.map { it.date }, "Вес")

        val productIds = products.mapTo(HashSet()) { it.id }
        val recipeIds = recipes.mapTo(HashSet()) { it.id }
        if (productIds.any { it in recipeIds }) fail("Идентификатор продукта совпадает с идентификатором блюда")
        for (recipe in recipes) {
            if (recipe.ingredients.any { it.productId !in productIds }) {
                fail("Блюдо «${recipe.name}» ссылается на неизвестный продукт")
            }
        }
        for (entry in entries) {
            if (entry.manual != null) continue
            val known = if (entry.foodKind == FoodKind.Product) entry.foodId in productIds else entry.foodId in recipeIds
            if (!known) fail("Запись «${entry.nameSnapshot}» ссылается на неизвестную позицию")
        }
        return BackupFile(
            formatVersion = version,
            exportedAt = string(exportedAt, "exportedAt"),
            products = products,
            recipes = recipes,
            entries = entries,
            weights = weights,
            goalHistory = goalHistory.mergeGoalPeriods(),
        )
    }

    private fun isTimestampText(value: String): Boolean = try {
        Instant.parse(value)
        true
    } catch (_: DateTimeParseException) {
        try {
            OffsetDateTime.parse(value)
            true
        } catch (_: DateTimeParseException) {
            false
        }
    }

    private fun isString(value: JsonElement?): Boolean = value is JsonPrimitive && value !is JsonNull && value.isString

    private fun isNumber(value: JsonElement?): Boolean {
        if (value !is JsonPrimitive || value is JsonNull || value.isString) return false
        val parsed = value.content.toDoubleOrNull()
        return parsed != null && parsed.isFinite()
    }

    private fun string(value: JsonElement?, label: String): String {
        if (!isString(value)) fail("$label: ожидается строка")
        return (value as JsonPrimitive).content
    }

    private fun number(value: JsonElement?, label: String): Double {
        if (!isNumber(value)) fail("$label: ожидается конечное число")
        return (value as JsonPrimitive).content.toDouble()
    }

    private fun nonNegative(value: JsonElement?, label: String): Double {
        val number = number(value, label)
        if (number < 0) fail("$label: значение не может быть отрицательным")
        return number
    }

    private fun positive(value: JsonElement?, label: String): Double {
        val number = number(value, label)
        if (!(number > 0)) fail("$label: значение должно быть больше нуля")
        return number
    }

    private fun readId(value: JsonElement?, label: String): String {
        if (!isString(value)) fail("$label: некорректный идентификатор")
        val id = (value as JsonPrimitive).content
        if (id.isBlank() || id.length > 200) fail("$label: некорректный идентификатор")
        return id
    }

    private fun readName(value: JsonElement?, label: String): String {
        if (!isString(value) || (value as JsonPrimitive).content.isBlank()) fail("$label: ожидается непустое название")
        return value.content
    }

    private fun readBoolean(value: JsonElement?, label: String): Boolean {
        if (value !is JsonPrimitive || value is JsonNull || value.isString) fail("$label: ожидается логическое значение")
        return when (value.content) {
            "true" -> true
            "false" -> false
            else -> fail("$label: ожидается логическое значение")
        }
    }

    private fun readTimestamp(value: JsonElement?, label: String): Long = number(value, label).toLong()

    private fun readLastUsed(value: JsonElement?, label: String): Long? =
        if (value is JsonNull) null else number(value, label).toLong()

    /** Нет ключа — тэгов нет. Не массив и не строка в элементе — файл не принимается. */
    private fun readTags(value: JsonElement?, label: String): List<String> {
        if (value == null) return emptyList()
        val array = value as? JsonArray ?: fail("$label: ожидается список")
        val raw = array.map { item ->
            if (!isString(item)) fail("$label: ожидается строка")
            (item as JsonPrimitive).content
        }
        return Validation.normalizeTags(raw)
    }

    /** Нет ключа и `null` — масса не задана. Число должно быть конечным и больше нуля. */
    private fun readPackageGrams(value: JsonElement?, label: String): Double? =
        if (value == null || value is JsonNull) null else positive(value, label)

    private fun readDate(value: JsonElement?, label: String): String {
        if (!isString(value) || !DateKeys.isValid((value as JsonPrimitive).content)) fail("$label: ожидается дата YYYY-MM-DD")
        return value.content
    }

    private fun readNutrients(value: JsonElement?, label: String): Nutrients {
        val obj = value as? JsonObject ?: fail("$label: ожидается объект КБЖУ")
        return Nutrients(
            kcal = nonNegative(obj["kcal"], "$label.kcal"),
            protein = nonNegative(obj["protein"], "$label.protein"),
            fat = nonNegative(obj["fat"], "$label.fat"),
            carbs = nonNegative(obj["carbs"], "$label.carbs"),
        )
    }

    private fun readProduct(index: Int, value: JsonElement): Product {
        val label = "Продукт ${index + 1}"
        val obj = value as? JsonObject ?: fail("$label: ожидается объект")
        return Product(
            id = readId(obj["id"], label),
            name = readName(obj["name"], label),
            kcal = nonNegative(obj["kcal"], "$label, ккал"),
            protein = nonNegative(obj["protein"], "$label, белки"),
            fat = nonNegative(obj["fat"], "$label, жиры"),
            carbs = nonNegative(obj["carbs"], "$label, угли"),
            packageGrams = readPackageGrams(obj["packageGrams"], "$label, масса упаковки"),
            tags = readTags(obj["tags"], "$label, тэги"),
            archived = readBoolean(obj["archived"], "$label, архив"),
            createdAt = readTimestamp(obj["createdAt"], "$label, createdAt"),
            updatedAt = readTimestamp(obj["updatedAt"], "$label, updatedAt"),
            lastUsedAt = readLastUsed(obj["lastUsedAt"], "$label, lastUsedAt"),
        )
    }

    private fun readIngredient(value: JsonElement, label: String): RecipeIngredient {
        val obj = value as? JsonObject ?: fail("$label: ожидается объект ингредиента")
        return RecipeIngredient(
            productId = readId(obj["productId"], "$label, продукт"),
            grams = positive(obj["grams"], "$label, масса"),
        )
    }

    private fun readRecipe(index: Int, value: JsonElement): Recipe {
        val label = "Блюдо ${index + 1}"
        val obj = value as? JsonObject ?: fail("$label: ожидается объект")
        val items = obj["ingredients"] as? JsonArray
        if (items == null || items.isEmpty()) fail("$label: нужен хотя бы один ингредиент")
        return Recipe(
            id = readId(obj["id"], label),
            name = readName(obj["name"], label),
            ingredients = items.mapIndexed { i, item -> readIngredient(item, "$label, ингредиент ${i + 1}") },
            cookedWeightGrams = positive(obj["cookedWeightGrams"], "$label, масса готового блюда"),
            tags = readTags(obj["tags"], "$label, тэги"),
            archived = readBoolean(obj["archived"], "$label, архив"),
            createdAt = readTimestamp(obj["createdAt"], "$label, createdAt"),
            updatedAt = readTimestamp(obj["updatedAt"], "$label, updatedAt"),
            lastUsedAt = readLastUsed(obj["lastUsedAt"], "$label, lastUsedAt"),
        )
    }

    internal fun customJson(portion: CustomPortion) = buildJsonObject {
        put("unitGrams", num(portion.unitGrams))
        put("items", buildJsonArray {
            for (part in portion.items) add(buildJsonObject {
                put("productId", part.productId)
                put("name", part.name)
                put("per100", nutrients(part.per100))
                put("original", num(part.original))
                put("grams", num(part.grams))
            })
        })
    }

    internal fun readCustom(value: JsonElement): CustomPortion {
        val label = "Состав порции"
        val obj = value as? JsonObject ?: fail(label)
        val rows = obj["items"] as? JsonArray ?: fail(label)
        val custom = CustomPortion(positive(obj["unitGrams"], label), rows.map {
            val row = it as? JsonObject ?: fail(label)
            CustomIngredient(
                readId(row["productId"], label), readName(row["name"], label),
                readNutrients(row["per100"], label), positive(row["original"], label), positive(row["grams"], label),
            )
        })
        if (!custom.changed || !custom.mass.isFinite() || !custom.originalMass.isFinite()) fail(label)
        return custom
    }

    private fun readEntry(index: Int, value: JsonElement): DiaryEntry {
        val label = "Запись дневника ${index + 1}"
        val obj = value as? JsonObject ?: fail("$label: ожидается объект")
        val kindText = if (isString(obj["foodKind"])) (obj["foodKind"] as JsonPrimitive).content else null
        val mass = positive(obj["portionGrams"], "$label, масса порции")
        val meal = if (kindText == ManualMeal.KIND) {
            val fields = obj["manual"] as? JsonObject ?: fail("$label: нет ручных значений")
            fun field(key: String) = fields[key]?.let { nonNegative(it, "$label, $key") }
            ManualMeal(field("kcal"), field("protein"), field("fat"), field("carbs")).also {
                if (!it.validFor(mass)) fail("$label: неверные КБЖУ")
            }
        } else null
        val kind = if (meal != null) null else kindText?.let(FoodKind::fromJson) ?: fail("$label: неизвестный тип позиции")
        val custom = obj["customPortion"]?.let {
            if (kind != FoodKind.Recipe) fail("$label: состав доступен только для блюда")
            readCustom(it)
        }
        val per100 = readNutrients(obj["per100"], "$label, снимок на 100 г")
        return DiaryEntry(
            id = readId(obj["id"], label),
            date = readDate(obj["date"], label),
            foodKind = kind,
            custom = custom,
            manual = meal,
            foodId = if (meal != null) "" else readId(obj["foodId"], "$label, позиция"),
            nameSnapshot = readName(obj["nameSnapshot"], label),
            portionGrams = mass,
            per100 = custom?.per100 ?: per100,
            labelPer100 = obj["labelPer100"]?.let { readNutrients(it, "$label, состав для меток") } ?: per100,
            createdAt = readTimestamp(obj["createdAt"], "$label, createdAt"),
            updatedAt = readTimestamp(obj["updatedAt"], "$label, updatedAt"),
        )
    }

    private fun readWeight(index: Int, value: JsonElement): WeightRecord {
        val label = "Вес ${index + 1}"
        val obj = value as? JsonObject ?: fail("$label: ожидается объект")
        return WeightRecord(
            date = readDate(obj["date"], label),
            kg = positive(obj["kg"], "$label, кг"),
            updatedAt = readTimestamp(obj["updatedAt"], "$label, updatedAt"),
        )
    }

    private fun readGoalChange(index: Int, value: JsonElement): GoalChange {
        val label = "Изменение цели ${index + 1}"
        val obj = value as? JsonObject ?: fail("$label: ожидается объект")
        val key = string(obj["metric"], "$label, показатель")
        val metric = NutrientMetric.entries.firstOrNull { it.key == key }
            ?: fail("$label: неизвестный показатель")
        val modeKey = string(obj["mode"], "$label, режим")
        val mode = GoalMode.entries.firstOrNull { it.key == modeKey }
            ?: fail("$label: неизвестный режим")
        val date = readDate(obj["date"], label)
        val condition = GoalCondition(
            mode = mode,
            lower = obj["lower"]?.let { positive(it, "$label, нижняя граница") },
            upper = obj["upper"]?.let { positive(it, "$label, верхняя граница") },
        )
        if (!condition.isValid()) fail("$label: границы не соответствуют условию")
        return GoalChange(metric, date, condition)
    }

    private fun assertUnique(ids: List<String>, label: String) {
        val seen = HashSet<String>(ids.size)
        for (id in ids) if (!seen.add(id)) fail("$label: повторяющийся идентификатор")
    }

    /** `kbzhulik-YYYY-MM-DD.json`, дата локальная. */
    fun filename(dateKey: String): String = "kbzhulik-$dateKey.json"
}
