package app.kbzhulik.ui.food

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kbzhulik.R
import app.kbzhulik.domain.DiaryEntry
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.Format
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
    val portion: RepeatPortion? = null,
    val percent: Boolean = false,
    val busy: Boolean = false,
    val error: Int? = null,
    val done: Boolean = false,
    val goalReached: Boolean = false,
)

internal class RepeatViewModel(private val service: DiaryService, private val id: String) : ViewModel() {
    private val current = MutableStateFlow(RepeatState())
    val state = current.asStateFlow()
    private val lock = SubmitLock(viewModelScope) { busy -> current.update { it.copy(busy = busy) } }

    init {
        viewModelScope.launch {
            attempt { service.entryForEdit(id) }
                .onSuccess { (entry, food) ->
                    current.value = RepeatState(loading = false, portion = entry?.let { RepeatPortion(it, food?.shareGrams) })
                }
                .onFailure { current.value = RepeatState(loading = false, error = R.string.diary_read_error) }
        }
    }

    fun toggle() = current.update {
        it.copy(percent = !it.percent, portion = it.portion?.display(!it.percent))
    }

    fun edit(text: String) = current.update {
        it.copy(portion = it.portion?.edit(text, it.percent), error = null)
    }

    fun submit() {
        val grams = current.value.portion?.grams ?: return
        if (current.value.done) return
        lock.run {
            attempt { service.repeatToday(id, grams) }
                .onSuccess { reached -> current.update { it.copy(done = true, goalReached = reached) } }
                .onFailure { error -> current.update { it.copy(error = error.messageRes(R.string.entry_save_failed)) } }
        }
    }
}
