package app.kbzhulik.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class DecimalInputTest {
    private fun ok(value: Double) = ParseResult.Ok(value)
    private fun err(error: FieldError) = ParseResult.Error(error)

    @Test
    fun `принимает запятую и точку`() {
        assertEquals(ok(12.5), DecimalInput.parse("12,5", NumberKind.Positive))
        assertEquals(ok(12.5), DecimalInput.parse("12.5", NumberKind.Positive))
        assertEquals(ok(125.0), DecimalInput.parse("  125  ", NumberKind.Positive))
    }

    @Test
    fun `пустое поле не становится нулём`() {
        assertEquals(err(FieldError.Empty), DecimalInput.parse("", NumberKind.NonNegative))
        assertEquals(err(FieldError.Empty), DecimalInput.parse("   ", NumberKind.Positive))
    }

    @Test
    fun `ноль допустим только для неотрицательных`() {
        assertEquals(ok(0.0), DecimalInput.parse("0", NumberKind.NonNegative))
        assertEquals(err(FieldError.NotPositive), DecimalInput.parse("0", NumberKind.Positive))
        assertEquals(err(FieldError.Negative), DecimalInput.parse("-1", NumberKind.NonNegative))
        assertEquals(err(FieldError.NotPositive), DecimalInput.parse("-1", NumberKind.Positive))
    }

    @Test
    fun `мусор отклоняется`() {
        for (text in listOf("abc", "1,2,3", "1e3", "1.", ".5", "1 2", "NaN", "Infinity")) {
            assertEquals(err(FieldError.NotNumber), DecimalInput.parse(text, NumberKind.Positive), text)
        }
    }

    @Test
    fun `слишком длинное число не бесконечность`() {
        val huge = "9".repeat(400)
        assertEquals(err(FieldError.NotNumber), DecimalInput.parse(huge, NumberKind.Positive))
    }
}
