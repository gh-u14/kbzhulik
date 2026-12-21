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
import app.kbzhulik.domain.PortionField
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

data class FoodSelection(
    val kind: FoodKind,
    val id: String,
    val name: String,
    val per100: Nutrients,
    val shareGrams: Double,
)

data class EntryEditorUiState(
    val dayBase: Nutrients? = null,
    val loading: Boolean = true,
    val missing: Boolean = false,
    val entry: DiaryEntry? = null,
    val grams: String = "",
    val share: String = "",
    /** Масса одной доли исходной позиции. `null`, если блюдо уже не найти. */
    val unitGrams: Double? = null,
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
        get() = selection?.shareGrams ?: unitGrams

    val chosen: FoodSelection?
        get() = selection ?: entry?.let {
            FoodSelection(it.foodKind ?: return null, it.foodId, it.nameSnapshot, it.per100, unitGrams ?: Nutrition.PRODUCT_SHARE_GRAMS)
        }

    val foodChanged: Boolean
        get() {
            val current = entry ?: return false
            val picked = selection ?: return false
            return picked.id != current.foodId || picked.kind != current.foodKind
        }

    val preview: Nutrients?
        get() {
            val current = entry ?: return null
            val unit = activeUnit ?: if (edited == PortionField.Grams) 1.0 else return null
            val gramsValue = (resolvePortion(edited, grams, share, unit) as? ValidationResult.Valid)?.value ?: return null
            val per100 = if (foodChanged) selection?.per100 ?: return null else current.per100
            return Nutrition.portion(per100, gramsValue)
        }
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
                val entry = service.getEntry(entryId)
                entry to entry?.let { shareUnit(it) }
            }
                .onSuccess { (entry, unit) ->
                    val base = if (showDayTotals && entry != null) service.portionBase(entry.date, entry.id) else null
                    _state.update {
                        if (entry == null) it.copy(loading = false, missing = true)
                        else it.copy(
                            loading = false,
                            entry = entry,
                            dayBase = base,
                            grams = Format.inputNumber(entry.portionGrams),
                            share = if (unit != null) Format.inputNumber(Nutrition.percentForGrams(entry.portionGrams, unit)) else "",
                            unitGrams = unit,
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
        attempt { service.getFoodSummary(kind, id) }
            .onSuccess { food ->
                val per100 = food?.per100
                if (food == null || per100 == null) {
                    _state.update { it.copy(formError = R.string.portion_no_nutrients) }
                } else {
                    _state.update { current ->
                        val picked = FoodSelection(food.kind, food.id, food.name, per100, food.shareGrams)
                        val next = current.copy(selection = picked, formError = null)
                        when (current.edited) {
                            PortionField.Grams -> next.copy(
                                share = Nutrition.mirrorPortion(current.grams, food.shareGrams, fromGrams = true) ?: current.share,
                            )
                            PortionField.Share -> next.copy(
                                grams = Nutrition.mirrorPortion(current.share, food.shareGrams, fromGrams = false) ?: current.grams,
                            )
                        }
                    }
                }
            }
            .onFailure { _state.update { it.copy(formError = R.string.portion_no_nutrients) } }
    }

    fun onGrams(value: String) = _state.update { current ->
        val unit = current.activeUnit
        val share = if (unit != null) Nutrition.mirrorPortion(value, unit, fromGrams = true) else null
        current.copy(
            grams = value,
            share = share ?: current.share,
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
        if (_state.value.done) return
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
                        service.changeEntryAndCheckGoals(entry.date) { service.updateEntry(entry.id, parsed.value, food) }
                    }.onSuccess { reached -> _state.update { it.copy(done = true, goalReached = reached) } }
                        .onFailure { error -> _state.update { it.copy(formError = error.messageRes(R.string.entry_save_failed)) } }
                }
            }
        }
    }

    private suspend fun shareUnit(entry: DiaryEntry): Double? = when (entry.foodKind) {
        null -> null
        FoodKind.Product -> service.getProduct(entry.foodId)?.let { Nutrition.productShareGrams(it.packageGrams) }
        FoodKind.Recipe -> service.getRecipe(entry.foodId)?.cookedWeightGrams?.takeIf { it > 0.0 }
    }

    companion object {
        const val KEY_PICKED = "picked"
    }
}
