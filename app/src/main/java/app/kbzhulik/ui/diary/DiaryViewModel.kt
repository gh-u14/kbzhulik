package app.kbzhulik.ui.diary

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kbzhulik.R
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.DiaryEntry
import app.kbzhulik.domain.DiaryService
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

    /** Запись выбранного веса идёт своей очередью и не включает [DiaryUiState.busy]. */
    private var pendingWrite: WeightWrite? = null
    private var inFlightWrite: WeightWrite? = null
    private var writer: Job? = null
    private val weightEpochs = mutableMapOf<String, Int>()

    init {
        load()
    }

    fun setDate(date: String) {
        if (!DateKeys.isValid(date) || date == _state.value.date) return
        saved[KEY_DATE] = date
        _state.update { it.copy(date = date, loading = true, loadFailed = false) }
        load()
    }

    fun shiftDate(days: Int) = setDate(DateKeys.shift(_state.value.date, days))

    fun goToday() = setDate(todayProvider())

    /** Повторно читает день. Открытый выбор веса живёт на экране и этим чтением не сбрасывается. */
    fun refresh() = load()

    fun retry() {
        _state.update { it.copy(loading = true, loadFailed = false) }
        load()
    }

    private fun load() {
        loadJob?.cancel()
        val date = _state.value.date
        val epoch = weightEpoch(date)
        loadJob = viewModelScope.launch {
            attempt { service.loadDay(date) }
                .onSuccess { day ->
                    _state.update { current ->
                        if (current.date != date) return@update current
                        val weightFresh = weightEpoch(date) == epoch
                        val sameDay = current.loadedDate == date
                        current.copy(
                            today = todayProvider(),
                            loading = false,
                            loadFailed = false,
                            loadedDate = date,
                            entries = day.entries,
                            storedWeightKg = if (weightFresh) day.weight?.kg else current.storedWeightKg,
                            weightError = if (weightFresh && !sameDay) null else current.weightError,
                        )
                    }
                }
                .onFailure {
                    _state.update { current -> if (current.date == date) current.copy(loading = false, loadFailed = true) else current }
                }
        }
    }

    /** Пишет вес в день, который был открыт в момент «Готово». */
    fun pickWeight(kg: Double) = scheduleWeight(_state.value.date, kg)

    /**
     * Более поздний выбор вытесняет предыдущий: ответ старого сохранения
     * не записывает вес в уже другой день и не затирает новую команду.
     */
    private fun scheduleWeight(date: String, kg: Double) {
        val latest = pendingWrite ?: inFlightWrite
        if (latest?.date == date && latest.kg == kg) return
        if (latest == null && _state.value.date == date && _state.value.storedWeightKg == kg) return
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
                    else current.copy(storedWeightKg = cmd.kg, weightError = null)
                }
            }.onFailure { error ->
                _state.update { current ->
                    if (current.date != cmd.date) current
                    else current.copy(weightError = error.messageRes(R.string.weight_save_failed))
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
                    load()
                }
                .onFailure { _state.update { it.copy(pendingDelete = null, deleteError = R.string.delete_entry_failed) } }
        }
    }

    private data class WeightWrite(val date: String, val kg: Double)

    private companion object {
        const val KEY_DATE = "date"
    }
}
