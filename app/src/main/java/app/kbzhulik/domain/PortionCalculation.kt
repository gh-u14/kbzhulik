package app.kbzhulik.domain

import java.math.BigDecimal
import java.math.MathContext

/** Суммируем слагаемые только после всех умножений и делений внутри каждого. */
object PortionCalculation {
    private val token = Regex("""[0-9]+(?:[.,][0-9]+)?|[+−×÷*/-]""")

    private val unfinishedDecimal = Regex("""[0-9]+[.,]""")

    fun isUnfinishedDecimal(raw: String): Boolean = unfinishedDecimal.matches(raw.trim())

    fun parse(raw: String): ParseResult {
        val invalid = ParseResult.Error(FieldError.InvalidExpression)
        if (raw.length > 512) return invalid
        if (raw.isBlank()) return ParseResult.Error(FieldError.Empty)
        var sum = BigDecimal.ZERO
        var term = BigDecimal.ZERO
        var operation = '+'
        var index = 0
        var needsNumber = true
        while (index < raw.length) {
            if (raw[index].isWhitespace()) {
                index++
                continue
            }
            val part = token.matchAt(raw, index)?.value ?: return invalid
            index += part.length
            if (part.first().isDigit()) {
                if (!needsNumber) return invalid
                val number = BigDecimal(part.replace(',', '.'))
                term = when (operation) {
                    '×', '*' -> term.multiply(number)
                    '÷', '/' -> {
                        if (number.signum() == 0) return ParseResult.Error(FieldError.DivisionByZero)
                        term.divide(number, MathContext.DECIMAL128)
                    }
                    '-', '−' -> number.negate()
                    else -> number
                }
                needsNumber = false
            } else {
                if (needsNumber) return invalid
                operation = part.single()
                if (operation in "+-−") sum += term
                needsNumber = true
            }
        }
        if (needsNumber) return invalid
        val grams = (sum + term).toDouble()
        return when {
            !grams.isFinite() -> invalid
            grams <= 0 -> ParseResult.Error(FieldError.NotPositive)
            else -> ParseResult.Ok(grams)
        }
    }
}
