package app.kbzhulik.ui.diary

import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.FoodRef
import app.kbzhulik.domain.NutrientSource
import kotlin.test.assertEquals
import org.junit.Test

class SourceScaleTest {
    @Test
    fun barsUseTotalOrLargestAmountWithoutRounding() {
        val leader = NutrientSource(FoodRef(FoodKind.Product, "1"), "Рис", 200.0, 0.2)
        val other = leader.copy(amount = 50.25, fraction = 0.05025)
        assertEquals(0.2f, SourceScale.Absolute.fill(leader, leader.amount))
        assertEquals(1f, SourceScale.Relative.fill(leader, leader.amount))
        assertEquals(0.05025f, SourceScale.Absolute.fill(other, leader.amount))
        assertEquals(0.25125f, SourceScale.Relative.fill(other, leader.amount))
        assertEquals(0f, SourceScale.Relative.fill(other, 0.0))
    }
}
