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

data class FoodSelection(val kind: FoodKind, val id: String, val name: String, val per100: Nutrients)

data class EntryEditorUiState(
    val loading: Boolean = true,
    val missing: Boolean = false,
    val entry: DiaryEntry? = null,
    val grams: String = "",
    /** Явно выбранная другая позиция. `null` — остаётся позиция записи со своим снимком. */
    val selection: FoodSelection? = null,
    @StringRes val gramsError: Int? = null,
    @StringRes val formError: Int? = null,
    val busy: Boolean = false,
    val done: Boolean = false,
) {
    val chosen: FoodSelection?
        get() = selection ?: entry?.let { FoodSelection(it.foodKind, it.foodId, it.nameSnapshot, it.per100) }

    val foodChanged: Boolean
        get() {
            val current = entry ?: return false
            val picked = selection ?: return false
            return picked.id != current.foodId || picked.kind != current.foodKind
        }

    val preview: Nutrients?
        get() {
            val current = entry ?: return null
            val parsed = Validation.portionGrams(grams) as? ValidationResult.Valid ?: return null
            val per100 = if (foodChanged) selection?.per100 ?: return null else current.per100
            return Nutrition.portion(per100, parsed.value)
        }
}

/**
 * Правка записи дневника. Аргумент `entryId`. Другая позиция приходит через `picked` в [SavedStateHandle]
 * в виде `kind:id` от экрана выбора.
 */
class EntryEditorViewModel(
    private val service: DiaryService,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val entryId: String = requireNotNull(saved["entryId"])

    private val _state = MutableStateFlow(EntryEditorUiState())
    val state: StateFlow<EntryEditorUiState> = _state.asStateFlow()

    private val lock = SubmitLock(viewModelScope) { busy -> _state.update { it.copy(busy = busy) } }

    init {
        viewModelScope.launch {
            attempt { service.getEntry(entryId) }
                .onSuccess { entry ->
                    _state.update {
                        if (entry == null) it.copy(loading = false, missing = true)
                        else it.copy(loading = false, entry = entry, grams = Format.inputNumber(entry.portionGrams))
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
                    _state.update { it.copy(selection = FoodSelection(food.kind, food.id, food.name, per100), formError = null) }
                }
            }
            .onFailure { _state.update { it.copy(formError = R.string.portion_no_nutrients) } }
    }

    fun onGrams(value: String) = _state.update { it.copy(grams = value, gramsError = null, formError = null) }

    fun submit() {
        lock.run {
            val current = _state.value
            val entry = current.entry ?: return@run
            when (val parsed = Validation.portionGrams(current.grams)) {
                is ValidationResult.Invalid -> {
                    _state.update { it.copy(gramsError = parsed.errors[FormKeys.GRAMS]?.messageRes()) }
                }
                is ValidationResult.Valid -> {
                    val food = if (current.foodChanged) current.selection?.let { FoodRef(it.kind, it.id) } else null
                    attempt { service.updateEntry(entry.id, parsed.value, food) }
                        .onSuccess { _state.update { it.copy(done = true) } }
                        .onFailure { error -> _state.update { it.copy(formError = error.messageRes(R.string.entry_save_failed)) } }
                }
            }
        }
    }

    companion object {
        const val KEY_PICKED = "picked"
    }
}
