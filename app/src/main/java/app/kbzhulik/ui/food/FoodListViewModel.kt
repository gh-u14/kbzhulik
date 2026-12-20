package app.kbzhulik.ui.food

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.DictionaryFilter
import app.kbzhulik.domain.FoodLabelFilter
import app.kbzhulik.domain.FoodSummary
import app.kbzhulik.ui.common.attempt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FoodListState(
    val foods: List<FoodSummary>? = null,
    val failed: Boolean = false,
    val type: DictionaryFilter = DictionaryFilter.All,
    val classes: FoodLabelFilter = FoodLabelFilter(),
)

/** Список позиций словаря для поиска при добавлении еды и для словаря. */
class FoodListViewModel(private val service: DiaryService) : ViewModel() {
    private val _state = MutableStateFlow(FoodListState())
    val state: StateFlow<FoodListState> = _state.asStateFlow()

    init {
        reload()
    }

    fun selectType(type: DictionaryFilter) = _state.update { it.copy(type = type) }

    fun selectClasses(classes: FoodLabelFilter) = _state.update { it.copy(classes = classes) }

    fun reload() {
        viewModelScope.launch {
            attempt { service.listFoodSummaries() }
                .onSuccess { foods -> _state.update { it.copy(foods = foods, failed = false) } }
                .onFailure { _state.update { it.copy(failed = true) } }
        }
    }
}
