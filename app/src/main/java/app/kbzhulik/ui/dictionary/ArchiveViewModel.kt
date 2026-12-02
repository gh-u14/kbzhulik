package app.kbzhulik.ui.dictionary

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kbzhulik.R
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.ui.common.SubmitLock
import app.kbzhulik.ui.common.attempt
import app.kbzhulik.ui.common.messageRes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ArchiveUiState(
    val foods: List<FoodSummary>? = null,
    val failed: Boolean = false,
    val pendingDelete: FoodSummary? = null,
    @StringRes val actionError: Int? = null,
    val busy: Boolean = false,
)

/** Архив словаря: восстановить позицию или удалить её навсегда. */
class ArchiveViewModel(private val service: DiaryService) : ViewModel() {
    private val _state = MutableStateFlow(ArchiveUiState())
    val state: StateFlow<ArchiveUiState> = _state.asStateFlow()

    private val lock = SubmitLock(viewModelScope) { busy -> _state.update { it.copy(busy = busy) } }

    init {
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            attempt { service.listFoodSummaries() }
                .onSuccess { foods -> _state.update { it.copy(foods = foods, failed = false) } }
                .onFailure { _state.update { it.copy(failed = true) } }
        }
    }

    fun restore(food: FoodSummary) {
        lock.run {
            attempt { service.restoreFood(food.kind, food.id) }
                .onSuccess {
                    _state.update { current ->
                        current.copy(
                            foods = current.foods?.filterNot { it.kind == food.kind && it.id == food.id },
                            actionError = null,
                        )
                    }
                    reload()
                }
                .onFailure { error ->
                    _state.update { it.copy(actionError = error.messageRes(R.string.archive_restore_failed)) }
                }
        }
    }

    fun requestDelete(food: FoodSummary) = _state.update { it.copy(pendingDelete = food, actionError = null) }

    fun cancelDelete() = _state.update { it.copy(pendingDelete = null) }

    fun confirmDelete() {
        lock.run {
            val food = _state.value.pendingDelete ?: return@run
            attempt { service.deleteFood(food.kind, food.id) }
                .onSuccess {
                    _state.update { current ->
                        current.copy(
                            foods = current.foods?.filterNot { it.kind == food.kind && it.id == food.id },
                            pendingDelete = null,
                            actionError = null,
                        )
                    }
                    reload()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            pendingDelete = null,
                            actionError = error.messageRes(R.string.archive_delete_failed),
                        )
                    }
                }
        }
    }
}
