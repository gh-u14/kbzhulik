package app.kbzhulik.ui.food

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kbzhulik.R
import app.kbzhulik.domain.DiaryEntry
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodRef
import app.kbzhulik.domain.FormKeys
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.domain.PortionCalculation
import app.kbzhulik.domain.PortionField
import app.kbzhulik.domain.PortionIngredient
import app.kbzhulik.domain.FoodSelection
import app.kbzhulik.domain.ValidationResult
import app.kbzhulik.ui.common.SubmitLock
import app.kbzhulik.ui.common.attempt
import app.kbzhulik.ui.common.messageRes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EntryEditorUiState(
    val composition: CompositionDraft = CompositionDraft(),
    val dayBase: Nutrients? = null,
    val loading: Boolean = true,
    val missing: Boolean = false,
    val entry: DiaryEntry? = null,
    val grams: String = "",
    val share: String = "",
    val original: FoodSelection? = null,
    val edited: PortionField = PortionField.Grams,
    /** Явно выбранная другая позиция. `null` — остаётся позиция записи, имя и КБЖУ уже из словаря. */
    val selection: FoodSelection? = null,
    @StringRes val gramsError: Int? = null,
    @StringRes val shareError: Int? = null,
    @StringRes val formError: Int? = null,
    val busy: Boolean = false,
    val done: Boolean = false,
    val goalReached: Boolean = false,
) {
    val activeUnit: Double?
        get() = composition.custom?.unitGrams ?: chosen?.shareGrams

    val chosen: FoodSelection?
        get() = selection ?: original

    val foodChanged: Boolean
        get() {
            val current = entry ?: return false
            val picked = selection ?: return false
            return picked.id != current.foodId || picked.kind != current.foodKind
        }

    internal val portionGrams: Double?
        get() {
            composition.exactMass?.let { return it }
            val unit = activeUnit ?: if (edited == PortionField.Grams) 1.0 else return null
            return (resolvePortion(edited, grams, share, unit) as? ValidationResult.Valid)?.value
        }

    val preview: Nutrients?
        get() = if (composition.errors.isNotEmpty()) null else chosen?.let {
            Nutrition.portion(composition.custom?.per100 ?: it.per100, portionGrams ?: return null)
        }

    val ingredients: List<PortionIngredient>
        get() = portionGrams?.let { composition.custom?.rows(it) ?: chosen?.details?.portionIngredients(it) }.orEmpty()
}

/**
 * Правка записи дневника. Аргумент `entryId`. Другая позиция приходит через `picked` в [SavedStateHandle]
 * в виде `kind:id` от экрана выбора.
 */
class EntryEditorViewModel(
    private val service: DiaryService,
    private val saved: SavedStateHandle,
    showDayTotals: Boolean = true,
) : ViewModel() {
    private val entryId: String = requireNotNull(saved["entryId"])

    private val _state = MutableStateFlow(EntryEditorUiState())
    val state: StateFlow<EntryEditorUiState> = _state.asStateFlow()

    private val lock = SubmitLock(viewModelScope) { busy -> _state.update { it.copy(busy = busy) } }

    init {
        viewModelScope.launch {
            attempt {
                service.entryForEdit(entryId)
            }
                .onSuccess { (entry, original) ->
                    val unit = entry?.custom?.unitGrams ?: original?.shareGrams
                    val base = if (showDayTotals && entry != null) service.portionBase(entry.date, entry.id) else null
                    _state.update {
                        if (entry == null) it.copy(loading = false, missing = true)
                        else it.copy(
                            loading = false,
                            entry = entry,
                            composition = CompositionDraft(entry.custom, exactMass = entry.portionGrams),
                            dayBase = base,
                            grams = Format.inputNumber(entry.portionGrams),
                            share = if (unit != null) Format.inputNumber(Nutrition.percentForGrams(entry.portionGrams, unit)) else "",
                            original = original,
                        )
                    }
                }
                .onFailure { _state.update { it.copy(loading = false, missing = true) } }
        }
        viewModelScope.launch {
            saved.getStateFlow<String?>(KEY_PICKED, null).collect { value ->
                if (value != null) {
                    saved[KEY_PICKED] = null
                    applyPicked(value)
                }
            }
        }
    }

    private suspend fun applyPicked(value: String) {
        val kind = FoodKind.fromJson(value.substringBefore(':')) ?: return
        val id = value.substringAfter(':')
        attempt { service.entryFood(kind, id) }
            .onSuccess { food ->
                val unit = food?.shareGrams
                if (food == null || unit == null) {
                    _state.update { it.copy(formError = R.string.portion_no_nutrients) }
                } else {
                    _state.update { current ->
                        val next = current.copy(selection = food, composition = CompositionDraft(), formError = null)
                        when (current.edited) {
                            PortionField.Grams -> next.copy(
                                share = Nutrition.mirrorPortion(current.grams, unit, fromGrams = true).orEmpty(),
                            )
                            PortionField.Share -> next.copy(
                                grams = Nutrition.mirrorPortion(current.share, unit, fromGrams = false) ?: current.grams,
                            )
                        }
                    }
                }
            }
            .onFailure { _state.update { it.copy(formError = R.string.portion_no_nutrients) } }
    }

    fun onIngredient(index: Int, text: String) = updateComposition { draft, food, mass ->
        draft.change(food, mass, index, text)
    }

    fun resetComposition() = updateComposition { draft, _, mass -> draft.reset(mass) }

    private fun updateComposition(change: (CompositionDraft, FoodSelection, Double) -> CompositionDraft) {
        _state.update { current ->
            val food = current.chosen ?: return@update current
            val mass = current.portionGrams ?: return@update current
            val next = change(current.composition, food, mass)
            val grams = next.exactMass ?: return@update current.copy(composition = next)
            current.copy(
                composition = next, grams = Format.inputNumber(grams), share = next.share(food, grams),
                edited = PortionField.Grams, gramsError = null, shareError = null, formError = null,
            )
        }
    }

    fun onGrams(value: String) = _state.update { current ->
        val unit = current.activeUnit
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
        val unit = current.activeUnit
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

    fun consumeGoalFeedback(): Boolean {
        if (!_state.value.goalReached || feedbackSent) return false
        feedbackSent = true
        return true
    }

    fun submit() {
        if (_state.value.done || _state.value.composition.errors.isNotEmpty()) return
        lock.run {
            val current = _state.value
            val entry = current.entry ?: return@run
            val unit = current.activeUnit
            if (current.edited == PortionField.Share && (unit == null || !(unit > 0.0))) {
                _state.update { it.copy(shareError = R.string.portion_share_unknown) }
                return@run
            }
            when (val parsed = resolvePortion(current.edited, current.grams, current.share, unit ?: 1.0)) {
                is ValidationResult.Invalid -> _state.update {
                    it.copy(
                        gramsError = parsed.errors[FormKeys.GRAMS]?.messageRes(),
                        shareError = parsed.errors[FormKeys.SHARE]?.messageRes(),
                    )
                }
                is ValidationResult.Valid -> {
                    val food = if (current.foodChanged) current.selection?.let { FoodRef(it.kind, it.id) } else null
                    attempt {
                        service.changeEntryAndCheckGoals(entry.date) { service.saveEntry(
                            entry.id, current.portionGrams ?: parsed.value, food, current.composition.custom,
                        ) }
                    }.onSuccess { reached -> _state.update { it.copy(done = true, goalReached = reached) } }
                        .onFailure { error -> _state.update { it.copy(formError = error.messageRes(R.string.entry_save_failed)) } }
                }
            }
        }
    }

    companion object {
        const val KEY_PICKED = "picked"
    }
}
