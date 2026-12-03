package app.kbzhulik.ui.diary

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kbzhulik.R
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.DiaryEntry
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.WeightDraft
import app.kbzhulik.domain.WeightInput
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

    /** Запись веса идёт своей очередью и не включает [DiaryUiState.busy]. */
    private var pendingWrite: WeightWrite? = null
    private var inFlightWrite: WeightWrite? = null
    private var writer: Job? = null
    private val weightEpochs = mutableMapOf<String, Int>()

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
        val epoch = weightEpoch(date)
        loadJob = viewModelScope.launch {
            attempt { service.loadDay(date) }
                .onSuccess { day ->
                    _state.update { current ->
                        if (current.date != date) return@update current
                        val reset = resetWeightInput || current.loadedDate != date
                        val weightFresh = weightEpoch(date) == epoch
                        val stored = if (weightFresh) day.weight?.kg else current.storedWeightKg
                        current.copy(
                            today = todayProvider(),
                            loading = false,
                            loadFailed = false,
                            loadedDate = date,
                            entries = day.entries,
                            storedWeightKg = stored,
                            weightInput = if (reset && weightFresh) stored?.let(Format::inputNumber).orEmpty() else current.weightInput,
                            weightError = if (reset && weightFresh) null else current.weightError,
                        )
                    }
                }
                .onFailure {
                    _state.update { current -> if (current.date == date) current.copy(loading = false, loadFailed = true) else current }
                }
        }
    }

    fun onWeightInput(value: String) {
        val draft = WeightInput.classify(value)
        val date = _state.value.date
        _state.update { current ->
            if (current.date != date) current
            else current.copy(
                weightInput = value,
                weightError = (draft as? WeightDraft.Invalid)?.error?.messageRes(),
            )
        }
        if (draft is WeightDraft.Ready) scheduleWeight(date, draft.kg)
    }

    fun clearWeight() {
        val date = _state.value.date
        _state.update { current ->
            if (current.date != date) current else current.copy(weightInput = "", weightError = null)
        }
        scheduleWeight(date, null)
    }

    /**
     * Пишет вес в день, чей ввод редактировали. Более поздняя команда вытесняет предыдущую:
     * ответ старого сохранения не затирает ни поле, ни уже поставленную в очередь запись.
     */
    private fun scheduleWeight(date: String, kg: Double?) {
        val latest = pendingWrite ?: inFlightWrite
        if (latest?.date == date && latest.kg == kg) return
        if (kg != null && latest == null && _state.value.date == date && _state.value.storedWeightKg == kg) return
        pendingWrite = WeightWrite(date, kg)
        bumpWeightEpoch(date)
        if (writer?.isActive == true) return
        writer = viewModelScope.launch { drainWeightWrites() }
    }

    private suspend fun drainWeightWrites() {
        while (true) {
            val cmd = pendingWrite ?: break
            pendingWrite = null
            inFlightWrite = cmd
            val result = attempt { service.setWeight(cmd.date, cmd.kg) }
            inFlightWrite = null
            if (pendingWrite != null) continue
            result.onSuccess {
                bumpWeightEpoch(cmd.date)
                _state.update { current ->
                    if (current.date != cmd.date) current
                    else current.copy(
                        storedWeightKg = cmd.kg,
                        weightError = (WeightInput.classify(current.weightInput) as? WeightDraft.Invalid)?.error?.messageRes(),
                    )
                }
            }.onFailure { error ->
                _state.update { current ->
                    if (current.date != cmd.date) current
                    else current.copy(
                        weightError = error.messageRes(
                            if (cmd.kg == null) R.string.weight_clear_failed else R.string.weight_save_failed,
                        ),
                    )
                }
            }
        }
    }

    private fun weightEpoch(date: String) = weightEpochs[date] ?: 0

    private fun bumpWeightEpoch(date: String) {
        weightEpochs[date] = weightEpoch(date) + 1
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

    private data class WeightWrite(val date: String, val kg: Double?)

    private companion object {
        const val KEY_DATE = "date"
    }
}
