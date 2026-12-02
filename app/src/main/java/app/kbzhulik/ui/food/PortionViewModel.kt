package app.kbzhulik.ui.food

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kbzhulik.R
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.domain.FormKeys
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.domain.Nutrition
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
    val loading: Boolean = true,
    val missing: Boolean = false,
    val food: FoodSummary? = null,
    val grams: String = "",
    @StringRes val gramsError: Int? = null,
    @StringRes val formError: Int? = null,
    val busy: Boolean = false,
    val done: Boolean = false,
) {
    val preview: Nutrients?
        get() {
            val per100 = food?.per100 ?: return null
            val parsed = Validation.portionGrams(grams) as? ValidationResult.Valid ?: return null
            return Nutrition.portion(per100, parsed.value)
        }
}

/** Ввод массы порции для выбранной позиции. Аргументы: `date`, `kind`, `id`. */
class PortionViewModel(
    private val service: DiaryService,
    saved: SavedStateHandle,
) : ViewModel() {
    private val date: String = requireNotNull(saved["date"])
    private val kind: FoodKind = requireNotNull(FoodKind.fromJson(requireNotNull(saved["kind"])))
    private val foodId: String = requireNotNull(saved["id"])

    private val _state = MutableStateFlow(PortionUiState())
    val state: StateFlow<PortionUiState> = _state.asStateFlow()

    private val lock = SubmitLock(viewModelScope) { busy -> _state.update { it.copy(busy = busy) } }

    init {
        viewModelScope.launch {
            attempt { service.getFoodSummary(kind, foodId) }
                .onSuccess { food -> _state.update { it.copy(loading = false, food = food, missing = food == null) } }
                .onFailure { _state.update { it.copy(loading = false, missing = true) } }
        }
    }

    val dateKey: String get() = date

    fun onGrams(value: String) = _state.update { it.copy(grams = value, gramsError = null, formError = null) }

    fun submit() {
        lock.run {
            val food = _state.value.food ?: return@run
            when (val parsed = Validation.portionGrams(_state.value.grams)) {
                is ValidationResult.Invalid -> {
                    val error = parsed.errors[FormKeys.GRAMS]?.messageRes()
                    _state.update { it.copy(gramsError = error) }
                }
                is ValidationResult.Valid -> {
                    if (food.per100 == null) {
                        _state.update { it.copy(formError = R.string.portion_no_nutrients) }
                        return@run
                    }
                    attempt { service.addEntry(date, food.kind, food.id, parsed.value) }
                        .onSuccess { _state.update { it.copy(done = true) } }
                        .onFailure { error -> _state.update { it.copy(formError = error.messageRes(R.string.entry_save_failed)) } }
                }
            }
        }
    }
}
