package app.kbzhulik.ui.settings

import app.kbzhulik.domain.FoodLabel
import app.kbzhulik.domain.foodLabels
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FoodIconExampleTest {
    @Test
    fun eachExampleMatchesSelectedClassForProductAndRecipe() {
        for (label in FoodLabel.entries) {
            val example = label.example()
            assertTrue(label in foodLabels(example.productPer100), "Product: $label")
            assertTrue(label in foodLabels(example.recipePer100), "Recipe: $label")
        }
    }

    @Test
    fun walnutsShowAllMatchingClasses() {
        assertEquals(
            setOf(FoodLabel.Protein, FoodLabel.Fat, FoodLabel.HighCalorie),
            foodLabels(FoodLabel.HighCalorie.example().productPer100),
        )
    }
}
