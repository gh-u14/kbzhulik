package app.kbzhulik.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class PortionCalculationTest {
    @Test
    fun evaluatesDecimalPortionsWithPrecedence() {
        for ((raw, value) in listOf(
            "500 − 185" to 315.0, "35 × 3" to 105.0, "450 ÷ 2" to 225.0,
            "12,5 + 2 × 3" to 18.5, "12.5+2*3" to 18.5, "20-12/2*3" to 2.0,
            "9/3/3" to 1.0, "0,1+0.2" to 0.3, "1/3" to 1.0 / 3,
        )) {
            assertEquals(ValidationResult.Valid(value), Validation.portionGrams(raw), raw)
        }
        assertEquals(Double.MAX_VALUE, Format.inputNumber(Double.MAX_VALUE).toDouble())
        assertIs<ValidationResult.Invalid>(Validation.portionShare("2+3"))
    }

    @Test
    fun rejectsInvalidOrNonPositiveMass() {
        assertEquals(ParseResult.Error(FieldError.DivisionByZero), PortionCalculation.parse("1÷0,0"))
        for (raw in listOf("5+", "3-4", "1−1", "3**2", "1 2", "1,2.3", "2x", "9".repeat(309), "0.1+0.2-0.3")) {
            assertIs<ValidationResult.Invalid>(Validation.portionGrams(raw), raw)
        }
    }
}
