package app.kbzhulik.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class WeightInputTest {
    @Test
    fun `готовое число можно записывать`() {
        assertEquals(WeightDraft.Ready(70.5), WeightInput.classify("70,5"))
        assertEquals(WeightDraft.Ready(70.5), WeightInput.classify("70.5"))
        assertEquals(WeightDraft.Ready(70.0), WeightInput.classify(" 70 "))
    }

    @Test
    fun `незаконченный ввод не пишется и не ошибка`() {
        assertEquals(WeightDraft.Pending, WeightInput.classify(""))
        assertEquals(WeightDraft.Pending, WeightInput.classify("   "))
        assertEquals(WeightDraft.Pending, WeightInput.classify("70,"))
        assertEquals(WeightDraft.Pending, WeightInput.classify("70."))
        assertEquals(WeightDraft.Pending, WeightInput.classify(" 70, "))
    }

    @Test
    fun `ноль и посторонние символы — ошибка`() {
        assertEquals(WeightDraft.Invalid(FieldError.NotPositive), WeightInput.classify("0"))
        assertEquals(WeightDraft.Invalid(FieldError.NotPositive), WeightInput.classify("-3"))
        assertEquals(WeightDraft.Invalid(FieldError.NotNumber), WeightInput.classify("аб"))
        assertEquals(WeightDraft.Invalid(FieldError.NotNumber), WeightInput.classify("70,5a"))
    }
}
