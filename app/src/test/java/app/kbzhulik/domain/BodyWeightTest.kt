package app.kbzhulik.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class BodyWeightTest {
    @Test
    fun `десятая собирается и читается обратно`() {
        for (tenth in 0..9) {
            val parts = WeightParts(70, tenth)
            assertEquals(parts, BodyWeight.partsOf(parts.kg), "70,$tenth")
        }
        assertEquals(WeightParts(30, 0), BodyWeight.partsOf(WeightParts(30, 0).kg))
        assertEquals(WeightParts(250, 9), BodyWeight.partsOf(WeightParts(250, 9).kg))
    }

    @Test
    fun `половина вверх, края диапазона прижимаются`() {
        assertEquals(WeightParts(70, 5), BodyWeight.partsOf(70.54))
        assertEquals(WeightParts(70, 6), BodyWeight.partsOf(70.55))
        assertEquals(WeightParts(30, 0), BodyWeight.partsOf(29.96))
        assertEquals(WeightParts(250, 9), BodyWeight.partsOf(250.94))
        assertEquals(WeightParts(250, 9), BodyWeight.partsOf(251.0))
    }

    @Test
    fun `нечисло открывается на значении по умолчанию`() {
        assertEquals(BodyWeight.default, BodyWeight.partsOf(Double.NaN))
        assertEquals(BodyWeight.default, BodyWeight.partsOf(Double.POSITIVE_INFINITY))
        assertEquals(WeightParts(70, 0), BodyWeight.default)
    }
}
