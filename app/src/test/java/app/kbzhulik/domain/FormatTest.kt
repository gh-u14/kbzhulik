package app.kbzhulik.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class FormatTest {
    @Test
    fun `ккал округляются до целого, половина вверх`() {
        assertEquals("148", Format.kcal(148.0))
        assertEquals("3", Format.kcal(2.5))
        assertEquals("2", Format.kcal(2.4999))
        assertEquals("0", Format.kcal(0.0))
    }

    @Test
    fun `граммы карточки дневника округляются до целого, половина вверх`() {
        assertEquals("125", Format.grams(125.0))
        assertEquals("13", Format.grams(12.5))
        assertEquals("12", Format.grams(12.4))
        assertEquals("1", Format.grams(0.5))
        assertEquals("0", Format.grams(0.4))
        assertEquals("0", Format.grams(0.0))
    }

    @Test
    fun `БЖУ — один знак и запятая`() {
        assertEquals("10,0", Format.macro(10.0))
        assertEquals("0,0", Format.macro(0.0))
        assertEquals("5,2", Format.macro(5.2))
        assertEquals("0,1", Format.macro(0.14))
        assertEquals("1234,6", Format.macro(1234.56))
    }

    @Test
    fun `число для поля ввода без хвостовых нулей`() {
        assertEquals("370", Format.inputNumber(370.0))
        assertEquals("12,5", Format.inputNumber(12.5))
        assertEquals("0,333333", Format.inputNumber(1.0 / 3))
        assertEquals("0", Format.inputNumber(0.0))
    }
}
