package app.kbzhulik.ui.diary

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kbzhulik.R
import app.kbzhulik.domain.DateKeys
import app.kbzhulik.domain.DiaryEntry
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.GoalCondition
import app.kbzhulik.domain.NutrientMetric
import app.kbzhulik.ui.common.SubmitLock
import app.kbzhulik.ui.common.attempt
import app.kbzhulik.ui.common.messageRes
import java.time.YearMonth
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DayPage(
    val entries: List<DiaryEntry> = emptyList(),
    val storedWeightKg: Double? = null,
    val goals: Map<NutrientMetric, GoalCondition> = emptyMap(),
    val animateTotals: Boolean = false,
    val loadFailed: Boolean = false,
    @StringRes val weightError: Int? = null,
    @StringRes val deleteError: Int? = null,
)

data class DiaryUiState(
    val date: String,
    val today: String,
    val pages: Map<String, DayPage> = emptyMap(),
    val pendingDelete: DiaryEntry? = null,
    val busy: Boolean = false,
)

internal fun dayWindow(date: String): List<String> =
    listOf(date, DateKeys.shift(date, -1), DateKeys.shift(date, 1)).filter(DateKeys::isValid)

class DiaryViewModel(
    private val service: DiaryService,
    private val saved: SavedStateHandle,
    private val readContext: CoroutineContext = EmptyCoroutineContext,
    startImmediately: Boolean = true,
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
    private val pendingWrites = linkedMapOf<String, WeightWrite>()
    private var inFlightWrite: WeightWrite? = null
    private var writer: Job? = null
    private val weightEpochs = mutableMapOf<String, Int>()

    private var generation = 0L
    // При возврате из редактора старые страницы видны до обновления, но ещё не считаются свежими.
    private val freshDates = mutableSetOf<String>()

    private var initialLoadStarted = startImmediately

    init {
        if (startImmediately) refresh()
    }

    fun onStart(entryChanged: Boolean) {
        val alreadyLoading = initialLoadStarted
        initialLoadStarted = false
        if (!alreadyLoading || entryChanged || todayProvider() != state.value.today) refresh(entryChanged)
    }

    fun calendarMarks(month: YearMonth, today: String) = service.calendarMarks(month, today)

    fun updateToday() {
        _state.update { it.copy(today = todayProvider()) }
    }

    fun setDate(date: String): Boolean {
        if (!DateKeys.isValid(date) || date == _state.value.date) return false
        saved[KEY_DATE] = date
        val window = dayWindow(date)
        _state.update { it.copy(date = date, today = todayProvider(), pages = it.pages.filterKeys(window::contains)) }
        freshDates.retainAll(window.toSet())
        load(window.filterNot(freshDates::contains))
        return true
    }

    /** Календарь может открыть дату далеко за пределами трёх подготовленных дней. */
    suspend fun prepare(date: String) {
        if (DateKeys.isValid(date) && date !in freshDates) readPage(date, generation)
    }

    fun refresh(entryChanged: Boolean = false) {
        freshDates.clear()
        updateToday()
        load(dayWindow(_state.value.date), entryChanged)
    }

    fun retry() = refresh()

    private fun load(dates: List<String>, entryChanged: Boolean = false) {
        loadJob?.cancel()
        val request = ++generation
        loadJob = viewModelScope.launch {
            // Сначала открытый день, затем соседи. При сдвиге обычно нужен только один новый день.
            for (date in dates) readPage(date, request, entryChanged && date == _state.value.date)
        }
    }

    private suspend fun readPage(date: String, request: Long, entryChanged: Boolean = false) {
        val epoch = weightEpoch(date)
        val result = attempt {
            withContext(readContext) { service.loadDay(date) to service.goalsOn(date) }
        }
        if (request != generation) return
        if (result.isSuccess) freshDates.add(date)
        _state.update { current ->
            val old = current.pages[date]
            val page = result.fold(
                onSuccess = { (day, goals) ->
                    val kg = if (weightEpoch(date) == epoch) day.weight?.kg else old?.storedWeightKg
                    DayPage(
                        day.entries, kg, goals,
                        animateTotals = entryChanged && old != null && !old.loadFailed,
                        weightError = old?.weightError,
                    )
                },
                onFailure = { DayPage(loadFailed = true) },
            )
            current.copy(pages = current.pages + (date to page))
        }
    }

    private fun updatePage(date: String, change: (DayPage) -> DayPage) {
        _state.update { state ->
            val page = state.pages[date] ?: return@update state
            state.copy(pages = state.pages + (date to change(page)))
        }
    }

    /** Пишет вес в день, который был открыт в момент «Готово». */
    fun pickWeight(kg: Double) = scheduleWeight(_state.value.date, kg)

    /**
     * Последний выбор заменяет предыдущий только в пределах той же даты.
     * Сохранения за разные дни выполняются по очереди.
     */
    private fun scheduleWeight(date: String, kg: Double) {
        val latest = pendingWrites[date] ?: inFlightWrite?.takeIf { it.date == date }
        if (latest?.kg == kg || (latest == null && _state.value.pages[date]?.storedWeightKg == kg)) return
        pendingWrites[date] = WeightWrite(date, kg)
        bumpWeightEpoch(date)
        if (writer?.isActive == true) return
        writer = viewModelScope.launch { drainWeightWrites() }
    }

    private suspend fun drainWeightWrites() {
        while (true) {
            val cmd = pendingWrites.values.firstOrNull() ?: break
            pendingWrites.remove(cmd.date)
            inFlightWrite = cmd
            val result = attempt { service.setWeight(cmd.date, cmd.kg) }
            inFlightWrite = null
            if (cmd.date in pendingWrites) continue
            result.onSuccess {
                bumpWeightEpoch(cmd.date)
                updatePage(cmd.date) { it.copy(storedWeightKg = cmd.kg, weightError = null) }
            }.onFailure { error ->
                updatePage(cmd.date) { it.copy(weightError = error.messageRes(R.string.weight_save_failed)) }
            }
        }
    }

    private fun weightEpoch(date: String) = weightEpochs[date] ?: 0

    private fun bumpWeightEpoch(date: String) {
        weightEpochs[date] = weightEpoch(date) + 1
    }

    fun requestDelete(entry: DiaryEntry) {
        updatePage(entry.date) { it.copy(deleteError = null) }
        _state.update { it.copy(pendingDelete = entry) }
    }

    fun cancelDelete() = _state.update { it.copy(pendingDelete = null) }

    fun confirmDelete(onGoalReached: () -> Unit = {}) {
        val entry = _state.value.pendingDelete ?: return
        lock.run {
            attempt { service.changeEntryAndCheckGoals(entry.date) { service.deleteEntry(entry.id) } }
                .onSuccess { reached ->
                    _state.update { it.copy(pendingDelete = null) }
                    refresh(entryChanged = entry.date == _state.value.date)
                    if (reached) onGoalReached()
                }
                .onFailure {
                    _state.update { it.copy(pendingDelete = null) }
                    updatePage(entry.date) { it.copy(deleteError = R.string.delete_entry_failed) }
                }
        }
    }

    private data class WeightWrite(val date: String, val kg: Double)

    private companion object {
        const val KEY_DATE = "date"
    }
}
