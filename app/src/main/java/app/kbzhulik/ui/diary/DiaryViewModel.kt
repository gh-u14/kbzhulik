package app.kbzhulik.ui.diary

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kbzhulik.R
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.DiaryEntry
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.DecimalInput
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.NumberKind
import app.kbzhulik.domain.ParseResult
import app.kbzhulik.ui.common.SubmitLock
import app.kbzhulik.ui.common.attempt
import app.kbzhulik.ui.common.messageRes
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DiaryUiState(
    val date: String,
    val today: String,
    val loadedDate: String? = null,
    val loading: Boolean = true,
    val loadFailed: Boolean = false,
    val entries: List<DiaryEntry> = emptyList(),
    val storedWeightKg: Double? = null,
    val weightInput: String = "",
    @StringRes val weightError: Int? = null,
    @StringRes val weightStatus: Int? = null,
    val pendingDelete: DiaryEntry? = null,
    @StringRes val deleteError: Int? = null,
    val busy: Boolean = false,
) {
    /** Данные на экране относятся к выбранной дате. */
    val dayReady: Boolean get() = !loading && !loadFailed && loadedDate == date
}

class DiaryViewModel(
    private val service: DiaryService,
    private val saved: SavedStateHandle,
    private val todayProvider: () -> String = { DateKeys.today() },
) : ViewModel() {
    private val _state = MutableStateFlow(
        DiaryUiState(
            date = saved.get<String>(KEY_DATE)?.takeIf(DateKeys::isValid) ?: todayProvider(),
            today = todayProvider(),
        ),
    )
    val state: StateFlow<DiaryUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private val lock = SubmitLock(viewModelScope) { busy -> _state.update { it.copy(busy = busy) } }

    init {
        load(resetWeightInput = true)
    }

    fun setDate(date: String) {
        if (!DateKeys.isValid(date) || date == _state.value.date) return
        saved[KEY_DATE] = date
        _state.update { it.copy(date = date, loading = true, loadFailed = false) }
        load(resetWeightInput = true)
    }

    fun shiftDate(days: Int) = setDate(DateKeys.shift(_state.value.date, days))

    fun goToday() = setDate(todayProvider())

    /** Тихое обновление после возврата на экран: введённый вес не затирается. */
    fun refresh() = load(resetWeightInput = false)

    fun retry() {
        _state.update { it.copy(loading = true, loadFailed = false) }
        load(resetWeightInput = true)
    }

    private fun load(resetWeightInput: Boolean) {
        loadJob?.cancel()
        val date = _state.value.date
        loadJob = viewModelScope.launch {
            attempt { service.loadDay(date) }
                .onSuccess { day ->
                    _state.update { current ->
                        if (current.date != date) return@update current
                        val reset = resetWeightInput || current.loadedDate != date
                        current.copy(
                            today = todayProvider(),
                            loading = false,
                            loadFailed = false,
                            loadedDate = date,
                            entries = day.entries,
                            storedWeightKg = day.weight?.kg,
                            weightInput = if (reset) day.weight?.let { Format.inputNumber(it.kg) }.orEmpty() else current.weightInput,
                            weightError = if (reset) null else current.weightError,
                            weightStatus = if (reset) null else current.weightStatus,
                        )
                    }
                }
                .onFailure {
                    _state.update { current -> if (current.date == date) current.copy(loading = false, loadFailed = true) else current }
                }
        }
    }

    fun onWeightInput(value: String) {
        _state.update { it.copy(weightInput = value, weightError = null, weightStatus = null) }
    }

    fun saveWeight() {
        val current = _state.value
        val trimmed = current.weightInput.trim()
        if (trimmed.isEmpty()) {
            _state.update { it.copy(weightError = R.string.weight_enter_or_clear, weightStatus = null) }
            return
        }
        val parsed = DecimalInput.parse(trimmed, NumberKind.Positive)
        if (parsed !is ParseResult.Ok) {
            val error = (parsed as ParseResult.Error).error
            _state.update { it.copy(weightError = error.messageRes(), weightStatus = null) }
            return
        }
        if (current.storedWeightKg == parsed.value) {
            _state.update { it.copy(weightError = null, weightStatus = R.string.weight_saved) }
            return
        }
        val date = current.date
        viewModelScope.launch {
            attempt { service.setWeight(date, parsed.value) }
                .onSuccess {
                    _state.update { s ->
                        if (s.date != date) s else s.copy(storedWeightKg = parsed.value, weightError = null, weightStatus = R.string.weight_saved)
                    }
                }
                .onFailure { error ->
                    _state.update { s -> if (s.date != date) s else s.copy(weightError = error.messageRes(R.string.weight_save_failed), weightStatus = null) }
                }
        }
    }

    fun clearWeight() {
        val date = _state.value.date
        viewModelScope.launch {
            attempt { service.setWeight(date, null) }
                .onSuccess {
                    _state.update { s ->
                        if (s.date != date) s else s.copy(storedWeightKg = null, weightInput = "", weightError = null, weightStatus = R.string.weight_cleared)
                    }
                }
                .onFailure { error ->
                    _state.update { s -> if (s.date != date) s else s.copy(weightError = error.messageRes(R.string.weight_clear_failed), weightStatus = null) }
                }
        }
    }

    fun requestDelete(entry: DiaryEntry) = _state.update { it.copy(pendingDelete = entry, deleteError = null) }

    fun cancelDelete() = _state.update { it.copy(pendingDelete = null) }

    fun confirmDelete() {
        val entry = _state.value.pendingDelete ?: return
        lock.run {
            attempt { service.deleteEntry(entry.id) }
                .onSuccess {
                    _state.update { it.copy(pendingDelete = null) }
                    load(resetWeightInput = false)
                }
                .onFailure { _state.update { it.copy(pendingDelete = null, deleteError = R.string.delete_entry_failed) } }
        }
    }

    private companion object {
        const val KEY_DATE = "date"
    }
}
