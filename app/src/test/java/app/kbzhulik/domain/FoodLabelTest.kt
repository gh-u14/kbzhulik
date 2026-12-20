package app.kbzhulik.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class FoodLabelTest {
    private fun checkBoundary(label: FoodLabel, threshold: Double, sample: (Double) -> Nutrients) {
        for (delta in listOf(-0.001, 0.0, 0.001)) {
            val value = sample(threshold + delta)
            assertEquals(delta >= 0, label in foodLabels(value), "$label: $value")
        }
    }

    @Test
    fun absoluteThresholdsWithSmallEnergyShares() {
        checkBoundary(FoodLabel.Protein, 15.0) { Nutrients(400.0, it, 20.0, 40.0) }
        checkBoundary(FoodLabel.Fat, 10.0) { Nutrients(400.0, 20.0, it, 40.0) }
        checkBoundary(FoodLabel.Carbs, 30.0) { Nutrients(400.0, 20.0, 20.0, it) }
    }

    @Test
    fun minimumAmountsWithFullEnergyShare() {
        checkBoundary(FoodLabel.Protein, 8.0) { Nutrients(100.0, it, 0.0, 0.0) }
        checkBoundary(FoodLabel.Fat, 5.0) { Nutrients(100.0, 0.0, it, 0.0) }
        checkBoundary(FoodLabel.Carbs, 15.0) { Nutrients(100.0, 0.0, 0.0, it) }
    }

    @Test
    fun energySharesIgnoreRecordedCalories() {
        checkBoundary(FoodLabel.Protein, 12.0) { Nutrients(500.0, it, 0.0, 28.0) }
        checkBoundary(FoodLabel.Fat, 8.0) { Nutrients(500.0, 0.0, it, 27.0) }
        checkBoundary(FoodLabel.Carbs, 16.0) { Nutrients(500.0, 16.0, 0.0, it) }
    }

    @Test
    fun caloriesAndZeroEnergy() {
        for (kcal in listOf(0.0, 79.999, 80.0, 80.001, 300.0, 399.999, 400.0, 400.001)) {
            val expected = when (kcal) {
                0.0, 79.999 -> setOf(FoodLabel.LowCalorie)
                400.001 -> setOf(FoodLabel.HighCalorie)
                else -> emptySet()
            }
            assertEquals(expected, foodLabels(Nutrients.Zero.copy(kcal = kcal)))
        }
    }

    @Test
    fun fourLabelsTogether() {
        assertEquals(
            setOf(FoodLabel.Protein, FoodLabel.Fat, FoodLabel.Carbs, FoodLabel.HighCalorie),
            foodLabels(Nutrients(401.0, 15.0, 10.0, 30.0)),
        )
    }
}
