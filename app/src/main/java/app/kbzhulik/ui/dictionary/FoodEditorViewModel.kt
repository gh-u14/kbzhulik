package app.kbzhulik.ui.dictionary

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kbzhulik.R
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.DecimalInput
import app.kbzhulik.domain.DomainError
import app.kbzhulik.domain.DomainException
import app.kbzhulik.domain.FieldError
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.domain.FormKeys
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.IngredientInput
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.domain.NumberKind
import app.kbzhulik.domain.ParseResult
import app.kbzhulik.domain.Product
import app.kbzhulik.domain.ProductInput
import app.kbzhulik.domain.Recipe
import app.kbzhulik.domain.RecipeInput
import app.kbzhulik.domain.Validation
import app.kbzhulik.domain.ValidationResult
import app.kbzhulik.ui.common.SubmitLock
import app.kbzhulik.ui.common.attempt
import app.kbzhulik.ui.common.messageRes
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class IngredientRow(
    val key: String,
    val productId: String = "",
    val query: String = "",
    val grams: String = "",
)

private data class Loaded(val products: List<FoodSummary>, val product: Product?, val recipe: Recipe?)

sealed interface FoodEditorResult {
    data class Saved(val kind: FoodKind, val id: String) : FoodEditorResult
    data object Archived : FoodEditorResult
}

data class FoodEditorUiState(
    val kind: FoodKind,
    val existingId: String?,
    val allowKindSwitch: Boolean,
    val ready: Boolean = false,
    val loadFailed: Boolean = false,
    val name: String = "",
    val kcal: String = "",
    val protein: String = "",
    val fat: String = "",
    val carbs: String = "",
    val packageGrams: String = "",
    val tags: String = "",
    val rows: List<IngredientRow> = emptyList(),
    val products: List<FoodSummary> = emptyList(),
    val errors: Map<String, FieldError> = emptyMap(),
    @StringRes val formError: Int? = null,
    val confirmArchive: Boolean = false,
    val busy: Boolean = false,
    val result: FoodEditorResult? = null,
) {
    /** КБЖУ блюда считается, когда все строки заполнены. Масса всего блюда — сумма ингредиентов. */
    val recipePreview: Nutrition.RecipeResult?
        get() {
            if (kind != FoodKind.Recipe || rows.isEmpty()) return null
            val parts = ArrayList<Nutrition.IngredientPart>(rows.size)
            for (row in rows) {
                val per100 = products.firstOrNull { it.id == row.productId }?.per100 ?: return null
                val grams = DecimalInput.parse(row.grams, NumberKind.Positive) as? ParseResult.Ok ?: return null
                parts += Nutrition.IngredientPart(per100, grams.value)
            }
            return Nutrition.recipe(parts, parts.sumOf { it.grams })
        }
}

/**
 * Создание и правка продукта или блюда.
 * Аргументы: `kind`, необязательные `id` (правка), `copyFrom` (источник новой позиции), `name` (подставляется в название), `date` и `forEntry` (определяют, что делать после сохранения).
 */
class FoodEditorViewModel(
    private val service: DiaryService,
    saved: SavedStateHandle,
) : ViewModel() {
    private val initialKind: FoodKind = FoodKind.fromJson(saved["kind"] ?: "product") ?: FoodKind.Product
    private val copyFrom: String? = saved["copyFrom"]
    private val id: String? = if (copyFrom == null) saved["id"] else null

    // При копировании сохраняем точность исходных значений даже после шестого знака.
    private fun inputNumber(value: Double): String =
        if (copyFrom == null) Format.inputNumber(value)
        else value.toBigDecimal().stripTrailingZeros().toPlainString().replace('.', ',')

    private val _state = MutableStateFlow(
        FoodEditorUiState(
            kind = initialKind,
            existingId = id,
            allowKindSwitch = copyFrom == null && id == null && (saved.get<String>("date") != null || saved.get<Boolean>("forEntry") == true),
            name = saved.get<String>("name").orEmpty(),
        ),
    )
    val state: StateFlow<FoodEditorUiState> = _state.asStateFlow()

    private val lock = SubmitLock(viewModelScope) { busy -> _state.update { it.copy(busy = busy) } }

    init {
        load()
    }

    private fun newRow() = IngredientRow(key = UUID.randomUUID().toString())

    private fun load() {
        viewModelScope.launch {
            attempt {
                val products = service.listFoodSummaries().filter { it.kind == FoodKind.Product }
                val sourceId = copyFrom ?: id
                when {
                    sourceId == null -> Loaded(products, null, null)
                    initialKind == FoodKind.Product -> Loaded(products, requireNotNull(service.getProduct(sourceId)), null)
                    else -> Loaded(products, null, requireNotNull(service.getRecipe(sourceId)))
                }
            }
                .onSuccess { (products, product, recipe) ->
                    _state.update { current ->
                        when {
                            product != null -> current.copy(
                                ready = true,
                                products = products,
                                name = product.name,
                                kcal = inputNumber(product.kcal),
                                protein = inputNumber(product.protein),
                                fat = inputNumber(product.fat),
                                carbs = inputNumber(product.carbs),
                                packageGrams = product.packageGrams?.let(::inputNumber).orEmpty(),
                                tags = product.tags.joinToString(", "),
                            )
                            recipe != null -> current.copy(
                                ready = true,
                                products = products,
                                name = recipe.name,
                                tags = recipe.tags.joinToString(", "),
                                rows = recipe.ingredients.map { ingredient ->
                                    IngredientRow(
                                        key = UUID.randomUUID().toString(),
                                        productId = ingredient.productId,
                                        query = products.firstOrNull { it.id == ingredient.productId }?.name.orEmpty(),
                                        grams = inputNumber(ingredient.grams),
                                    )
                                },
                            )
                            else -> current.copy(
                                ready = true,
                                products = products,
                                rows = if (current.kind == FoodKind.Recipe) listOf(newRow()) else current.rows,
                            )
                        }
                    }
                }
                .onFailure { _state.update { it.copy(loadFailed = true) } }
        }
    }

    private fun clearError(vararg keys: String) =
        _state.update { current -> current.copy(errors = current.errors - keys.toSet(), formError = null) }

    fun switchKind(kind: FoodKind) = _state.update { current ->
        if (!current.allowKindSwitch || current.kind == kind) current
        else current.copy(
            kind = kind,
            errors = emptyMap(),
            formError = null,
            rows = if (kind == FoodKind.Recipe && current.rows.isEmpty()) listOf(newRow()) else current.rows,
        )
    }

    fun onName(value: String) {
        _state.update { it.copy(name = value) }
        clearError(FormKeys.NAME)
    }

    fun onKcal(value: String) {
        _state.update { it.copy(kcal = value) }
        clearError(FormKeys.KCAL)
    }

    fun onProtein(value: String) {
        _state.update { it.copy(protein = value) }
        clearError(FormKeys.PROTEIN)
    }

    fun onFat(value: String) {
        _state.update { it.copy(fat = value) }
        clearError(FormKeys.FAT)
    }

    fun onCarbs(value: String) {
        _state.update { it.copy(carbs = value) }
        clearError(FormKeys.CARBS)
    }

    fun onPackageGrams(value: String) {
        _state.update { it.copy(packageGrams = value) }
        clearError(FormKeys.PACKAGE_GRAMS)
    }

    fun onTags(value: String) {
        _state.update { it.copy(tags = value) }
    }

    fun addRow() = _state.update { it.copy(rows = it.rows + newRow(), errors = it.errors - FormKeys.INGREDIENTS) }

    fun removeRow(key: String) = _state.update { current ->
        val index = current.rows.indexOfFirst { it.key == key }
        if (index < 0) return@update current
        // Validation адресует поля индексами. Сдвигаем ошибки вместе со строками.
        val errors = current.errors.toMutableMap()
        for (i in index..current.rows.lastIndex) {
            errors.remove(FormKeys.ingredientProduct(i))
            errors.remove(FormKeys.ingredientGrams(i))
            current.errors[FormKeys.ingredientProduct(i + 1)]?.let { errors[FormKeys.ingredientProduct(i)] = it }
            current.errors[FormKeys.ingredientGrams(i + 1)]?.let { errors[FormKeys.ingredientGrams(i)] = it }
        }
        current.copy(rows = current.rows.filterNot { it.key == key }, errors = errors, formError = null)
    }

    private fun updateRow(index: Int, field: String, transform: (IngredientRow) -> IngredientRow) {
        _state.update { current ->
            current.copy(
                rows = current.rows.mapIndexed { i, row -> if (i == index) transform(row) else row },
                errors = current.errors - field,
                formError = null,
            )
        }
    }

    fun onIngredientQuery(index: Int, value: String) =
        updateRow(index, FormKeys.ingredientProduct(index)) { it.copy(query = value, productId = "") }

    fun onIngredientPick(index: Int, product: FoodSummary) =
        updateRow(index, FormKeys.ingredientProduct(index)) { it.copy(productId = product.id, query = product.name) }

    fun onIngredientGrams(index: Int, value: String) =
        updateRow(index, FormKeys.ingredientGrams(index)) { it.copy(grams = value) }

    fun requestArchive() = _state.update { it.copy(confirmArchive = true) }

    fun cancelArchive() = _state.update { it.copy(confirmArchive = false) }

    fun submit() {
        if (_state.value.result != null) return
        lock.run {
            _state.update { it.copy(formError = null) }
            val current = _state.value
            if (current.kind == FoodKind.Product) {
                when (
                    val parsed = Validation.product(
                        current.name,
                        current.kcal,
                        current.protein,
                        current.fat,
                        current.carbs,
                        current.packageGrams,
                        current.tags,
                    )
                ) {
                    is ValidationResult.Invalid -> _state.update { it.copy(errors = parsed.errors) }
                    is ValidationResult.Valid -> {
                        _state.update { it.copy(errors = emptyMap()) }
                        val form = parsed.value
                        attempt {
                            service.saveProduct(
                                ProductInput(
                                    id,
                                    form.name,
                                    form.kcal,
                                    form.protein,
                                    form.fat,
                                    form.carbs,
                                    form.packageGrams,
                                    form.tags,
                                ),
                            )
                        }
                            .onSuccess { savedId -> _state.update { it.copy(result = FoodEditorResult.Saved(FoodKind.Product, savedId)) } }
                            .onFailure(::onSaveFailure)
                    }
                }
                return@run
            }
            val knownIds = current.products.mapTo(HashSet()) { it.id }
            val inputs = current.rows.map { IngredientInput(it.productId, it.grams) }
            when (val parsed = Validation.recipe(current.name, inputs, knownIds, current.tags)) {
                is ValidationResult.Invalid -> _state.update { it.copy(errors = parsed.errors) }
                is ValidationResult.Valid -> {
                    _state.update { it.copy(errors = emptyMap()) }
                    val form = parsed.value
                    attempt {
                        service.saveRecipe(RecipeInput(id, form.name, form.ingredients, form.cookedWeightGrams, form.tags))
                    }
                        .onSuccess { savedId -> _state.update { it.copy(result = FoodEditorResult.Saved(FoodKind.Recipe, savedId)) } }
                        .onFailure(::onSaveFailure)
                }
            }
        }
    }

    /** Занятое название остаётся ошибкой поля. Остальные сбои — строка под кнопкой. */
    private fun onSaveFailure(error: Throwable) {
        if (error is DomainException && error.error == DomainError.NameTaken) {
            _state.update { it.copy(formError = null, errors = mapOf(FormKeys.NAME to FieldError.NameTaken)) }
        } else {
            _state.update { it.copy(formError = error.messageRes(R.string.save_failed)) }
        }
    }

    fun archive() {
        if (_state.value.result != null) return
        val existing = id ?: return
        val kind = _state.value.kind
        lock.run {
            attempt { service.archiveFood(kind, existing) }
                .onSuccess { _state.update { it.copy(confirmArchive = false, result = FoodEditorResult.Archived) } }
                .onFailure { error ->
                    _state.update { it.copy(confirmArchive = false, formError = error.messageRes(R.string.archive_failed)) }
                }
        }
    }
}
