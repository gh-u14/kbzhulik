package app.kbzhulik.ui.food

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kbzhulik.R
import app.kbzhulik.domain.DiaryEntry
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.Nutrients
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.domain.PortionField
import app.kbzhulik.domain.ValidationResult
import app.kbzhulik.ui.common.SubmitLock
import app.kbzhulik.ui.common.attempt
import app.kbzhulik.ui.common.messageRes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class RepeatPortion(
    val source: DiaryEntry,
    val unitGrams: Double?,
    val grams: Double? = source.portionGrams,
    val text: String = Format.inputNumber(source.portionGrams),
) {
    val nutrients get() = grams?.let { Nutrition.entry(source.copy(portionGrams = it)) }

    // Переключение меняет только представление. Округлённый текст не участвует в расчёте.
    fun display(percent: Boolean): RepeatPortion {
        if (unitGrams == null) return this
        val value = grams?.let { if (percent) Nutrition.percentForGrams(it, unitGrams) else it }
        return copy(text = value?.takeIf { (it * 1e6).isFinite() }?.let(Format::inputNumber).orEmpty())
    }

    fun edit(input: String, percent: Boolean): RepeatPortion {
        val field = if (percent && unitGrams != null) PortionField.Share else PortionField.Grams
        val parsed = resolvePortion(field, input, input, unitGrams ?: 100.0)
        val mass = (parsed as? ValidationResult.Valid)?.value?.takeIf {
            it.isFinite() && it > 0 && source.manual?.validFor(it) != false
        }
        return copy(grams = mass, text = input)
    }
}

internal data class RepeatState(
    val loading: Boolean = true,
    val rows: List<RepeatPortion> = emptyList(),
    val dayBase: Nutrients? = null,
    val percent: Boolean = false,
    val busy: Boolean = false,
    val error: Int? = null,
    val done: Boolean = false,
    val goalReached: Boolean = false,
) {
    val total = if (rows.isEmpty()) null else Nutrition.sum(rows.mapNotNull { it.nutrients })
    val canSubmit = rows.isNotEmpty() && rows.all { it.grams != null } && !busy && !done
}

internal class RepeatViewModel(
    private val service: DiaryService,
    ids: List<String>,
    showDayTotals: Boolean = true,
) : ViewModel() {
    private val current = MutableStateFlow(RepeatState())
    val state = current.asStateFlow()
    private val lock = SubmitLock(viewModelScope) { busy -> current.update { it.copy(busy = busy) } }

    init {
        viewModelScope.launch {
            attempt {
                service.entriesForRepeat(ids).map { (entry, unit) -> RepeatPortion(entry, unit) }
            }.onSuccess { rows ->
                val base = if (showDayTotals) service.portionBase(service.localToday()) else null
                current.value = RepeatState(loading = false, rows = rows, dayBase = base)
            }.onFailure { error ->
                current.value = RepeatState(loading = false, error = error.messageRes(R.string.diary_read_error))
            }
        }
    }

    private fun change(transform: (RepeatState) -> RepeatState) = current.update {
        if (it.busy || it.done) it else transform(it)
    }

    fun toggle() = change { state ->
        state.copy(percent = !state.percent, rows = state.rows.map { it.display(!state.percent) })
    }

    fun edit(id: String, text: String) = change { state ->
        val rows = state.rows.map { if (it.source.id == id) it.edit(text, state.percent) else it }
        state.copy(rows = rows, error = null)
    }

    fun remove(id: String) = change { state ->
        if (state.rows.size <= 1) state
        else state.copy(rows = state.rows.filterNot { it.source.id == id }, error = null)
    }

    fun submit() {
        val snapshot = current.value
        if (!snapshot.canSubmit) return
        lock.run {
            val amounts = snapshot.rows.associate { it.source.id to requireNotNull(it.grams) }
            attempt { service.repeatToday(snapshot.rows.first().source.date, amounts) }
                .onSuccess { reached -> current.update { it.copy(done = true, goalReached = reached) } }
                .onFailure { error -> current.update { it.copy(error = error.messageRes(R.string.entry_save_failed)) } }
        }
    }
}
