package app.kbzhulik.domain

/**
 * Поле «Вес тела»: уже можно писать, ввод ещё не закончен или значение явно неверное.
 * [Pending] вес дня не меняет и ошибку не показывает. Пустая строка вес не стирает.
 */
sealed interface WeightDraft {
    data object Pending : WeightDraft
    data class Ready(val kg: Double) : WeightDraft
    data class Invalid(val error: FieldError) : WeightDraft
}

object WeightInput {
    /** Хвост без цифр: «70,» и «70.». */
    private val unfinished = Regex("^\\d+[.,]$")

    fun classify(raw: String): WeightDraft {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || unfinished.matches(trimmed)) return WeightDraft.Pending
        return when (val parsed = DecimalInput.parse(trimmed, NumberKind.Positive)) {
            is ParseResult.Ok -> WeightDraft.Ready(parsed.value)
            is ParseResult.Error -> WeightDraft.Invalid(parsed.error)
        }
    }
}
