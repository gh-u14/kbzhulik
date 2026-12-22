package app.kbzhulik.domain

enum class FieldError {
    /** Обязательное поле пустое. */
    Empty,

    /** Не число. */
    NotNumber,
    InvalidExpression,
    DivisionByZero,

    /** Нужно значение больше нуля. */
    NotPositive,

    /** Значение не может быть отрицательным. */
    Negative,

    /** Пустое название. */
    NameRequired,

    /** Такое название уже есть у другой позиции того же вида. */
    NameTaken,

    /** У блюда нет ингредиентов. */
    NeedIngredient,

    /** Ингредиент не выбран из словаря. */
    PickProduct,
}

sealed interface ParseResult {
    data class Ok(val value: Double) : ParseResult
    data class Error(val error: FieldError) : ParseResult
}

enum class NumberKind { Positive, NonNegative }

object DecimalInput {
    private val number = Regex("^-?\\d+(\\.\\d+)?$")

    /** Принимает десятичную запятую и точку. Пустая строка не превращается в ноль. */
    fun parse(raw: String, kind: NumberKind): ParseResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ParseResult.Error(FieldError.Empty)
        val normalized = trimmed.replaceFirst(',', '.')
        if (!number.matches(normalized)) return ParseResult.Error(FieldError.NotNumber)
        val value = normalized.toDoubleOrNull()
        if (value == null || !value.isFinite()) return ParseResult.Error(FieldError.NotNumber)
        if (kind == NumberKind.Positive && !(value > 0)) return ParseResult.Error(FieldError.NotPositive)
        if (kind == NumberKind.NonNegative && value < 0) return ParseResult.Error(FieldError.Negative)
        return ParseResult.Ok(value)
    }
}
