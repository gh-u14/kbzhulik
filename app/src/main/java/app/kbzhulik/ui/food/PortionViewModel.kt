package app.kbzhulik.ui.food

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kbzhulik.R
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.FieldError
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodSelection
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.FormKeys
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.domain.PortionCalculation
import app.kbzhulik.domain.PortionField
import app.kbzhulik.domain.PortionIngredient
import app.kbzhulik.domain.Validation
import app.kbzhulik.domain.ValidationResult
import app.kbzhulik.ui.common.SubmitLock
import app.kbzhulik.ui.common.attempt
import app.kbzhulik.ui.common.messageRes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PortionUiState(
    val composition: CompositionDraft = CompositionDraft(),
    val dayBase: Nutrients? = null,
    val loading: Boolean = true,
    val missing: Boolean = false,
    val food: FoodSelection? = null,
    val suggestedGrams: String? = null,
    val grams: String = "",
    val share: String = "",
    val edited: PortionField = PortionField.Grams,
    @StringRes val gramsError: Int? = null,
    @StringRes val shareError: Int? = null,
    @StringRes val formError: Int? = null,
    val busy: Boolean = false,
    val done: Boolean = false,
    val goalReached: Boolean = false,
) {
    internal val mass: Double?
        get() = composition.exactMass ?: food?.shareGrams?.let { portionGrams(edited, grams, share, it) }

    val preview: Nutrients?
        get() = if (composition.errors.isNotEmpty()) null else food?.let {
            Nutrition.portion(composition.custom?.per100 ?: it.per100, mass ?: return null)
        }

    val ingredients: List<PortionIngredient>
        get() = mass?.let { composition.custom?.rows(it) ?: food?.details?.portionIngredients(it) }.orEmpty()
}

/** Ввод массы порции для выбранной позиции. Аргументы: `date`, `kind`, `id`. */
class PortionViewModel(
    private val service: DiaryService,
    saved: SavedStateHandle,
    showDayTotals: Boolean = true,
) : ViewModel() {
    private val date: String = requireNotNull(saved["date"])
    private val kind: FoodKind = requireNotNull(FoodKind.fromJson(requireNotNull(saved["kind"])))
    private val foodId: String = requireNotNull(saved["id"])

    private val _state = MutableStateFlow(PortionUiState())
    val state: StateFlow<PortionUiState> = _state.asStateFlow()

    private val lock = SubmitLock(viewModelScope) { busy -> _state.update { it.copy(busy = busy) } }

    init {
        viewModelScope.launch {
            attempt { service.entryFood(kind, foodId) }
                .onSuccess { food ->
                    val base = if (showDayTotals && food != null) service.portionBase(date) else null
                    val suggestion = food?.let {
                        val last = attempt { service.lastPortionGrams(kind, foodId) }.getOrNull()
                        Format.inputNumber(last ?: 100.0)
                    }
                    _state.update {
                        it.copy(
                            loading = false, food = food, missing = food == null,
                            dayBase = base, suggestedGrams = suggestion,
                        )
                    }
                }
                .onFailure { _state.update { it.copy(loading = false, missing = true) } }
        }
    }

    val dateKey: String get() = date

    fun onIngredient(index: Int, text: String) = updateComposition { draft, food, mass ->
        draft.change(food, mass, index, text)
    }

    fun resetComposition() = updateComposition { draft, _, mass -> draft.reset(mass) }

    private fun updateComposition(change: (CompositionDraft, FoodSelection, Double) -> CompositionDraft) {
        _state.update { current ->
            val food = current.food ?: return@update current
            val mass = current.mass ?: return@update current
            val next = change(current.composition, food, mass)
            val grams = next.exactMass ?: return@update current.copy(composition = next)
            current.copy(
                composition = next, grams = Format.inputNumber(grams), share = next.share(food, grams),
                edited = PortionField.Grams, gramsError = null, shareError = null, formError = null,
            )
        }
    }

    fun onGrams(value: String) = _state.update { current ->
        val unit = current.food?.shareGrams
        val share = if (unit != null) Nutrition.mirrorPortion(value, unit, fromGrams = true) else null
        current.copy(
            composition = current.composition.resized(),
            grams = value,
            share = share ?: if (PortionCalculation.isUnfinishedDecimal(value)) current.share else "",
            edited = PortionField.Grams,
            gramsError = null,
            shareError = null,
            formError = null,
        )
    }

    fun onShare(value: String) = _state.update { current ->
        val unit = current.food?.shareGrams
        val grams = if (unit != null) Nutrition.mirrorPortion(value, unit, fromGrams = false) else null
        current.copy(
            composition = current.composition.resized(),
            share = value,
            grams = grams ?: current.grams,
            edited = PortionField.Share,
            gramsError = null,
            shareError = null,
            formError = null,
        )
    }

    private var feedbackSent = false

    fun consumeAddFeedback(): Boolean {
        if (!_state.value.done || feedbackSent) return false
        feedbackSent = true
        return true
    }

    fun submit() {
        if (_state.value.done || _state.value.composition.errors.isNotEmpty()) return
        lock.run {
            val current = _state.value
            val food = current.food ?: return@run
            if (food.shareGrams == null) {
                _state.update { it.copy(formError = R.string.portion_no_nutrients) }
                return@run
            }
            when (val parsed = resolvePortion(current.edited, current.grams, current.share, food.shareGrams)) {
                is ValidationResult.Invalid -> _state.update {
                    it.copy(
                        gramsError = parsed.errors[FormKeys.GRAMS]?.messageRes(),
                        shareError = parsed.errors[FormKeys.SHARE]?.messageRes(),
                    )
                }
                is ValidationResult.Valid -> {
                    attempt {
                        service.changeEntryAndCheckGoals(date) { service.addEntry(
                            date, food.kind, food.id, current.mass ?: parsed.value, current.composition.custom,
                        ) }
                    }.onSuccess { reached -> _state.update { it.copy(done = true, goalReached = reached) } }
                        .onFailure { error -> _state.update { it.copy(formError = error.messageRes(R.string.entry_save_failed)) } }
                }
            }
        }
    }
}

internal fun resolvePortion(
    edited: PortionField,
    grams: String,
    share: String,
    unitGrams: Double,
): ValidationResult<Double> = when (edited) {
    PortionField.Grams -> Validation.portionGrams(grams)
    PortionField.Share -> when (val parsed = Validation.portionShare(share)) {
        is ValidationResult.Invalid -> parsed
        is ValidationResult.Valid -> {
            val mass = Nutrition.gramsForPercent(parsed.value, unitGrams)
            if (mass.isFinite() && mass > 0) ValidationResult.Valid(mass)
            else ValidationResult.Invalid(mapOf(FormKeys.SHARE to FieldError.NotNumber))
        }
    }
}

private fun portionGrams(edited: PortionField, grams: String, share: String, unitGrams: Double): Double? =
    (resolvePortion(edited, grams, share, unitGrams) as? ValidationResult.Valid)?.value

// Не подменяем ошибку чтения пустым днём. Без базы показываем только порцию.
internal suspend fun DiaryService.portionBase(date: String, excludeId: String? = null): Nutrients? =
    attempt {
        Nutrition.summarize(loadDay(date).entries.filterNot { it.id == excludeId })
    }.getOrNull()
