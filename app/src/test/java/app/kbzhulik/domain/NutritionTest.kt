package app.kbzhulik.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class NutritionTest {
    private val oatmeal = Nutrients(370.0, 13.0, 7.0, 62.0)
    private val water = Nutrients.Zero

    private fun porridge(): Nutrition.RecipeResult = requireNotNull(
        Nutrition.recipe(
            listOf(Nutrition.IngredientPart(oatmeal, 80.0), Nutrition.IngredientPart(water, 220.0)),
            cookedWeightGrams = 250.0,
        ),
    )

    @Test
    fun `порция 125 г каши даёт 148 ккал, Б 5,2, Ж 2,8, У 24,8`() {
        val portion = Nutrition.portion(porridge().per100, 125.0)
        assertEquals("148", Format.kcal(portion.kcal))
        assertEquals("5,2", Format.macro(portion.protein))
        assertEquals("2,8", Format.macro(portion.fat))
        assertEquals("24,8", Format.macro(portion.carbs))
        assertNotEquals("145", Format.kcal(portion.kcal))
    }

    @Test
    fun `порция 250 г той же каши даёт 296 ккал`() {
        val portion = Nutrition.portion(porridge().per100, 250.0)
        assertEquals("296", Format.kcal(portion.kcal))
        assertEquals("10,4", Format.macro(portion.protein))
        assertEquals("5,6", Format.macro(portion.fat))
        assertEquals("49,6", Format.macro(portion.carbs))
    }

    @Test
    fun `КБЖУ всего блюда — сумма вкладов, на 100 г — по массе готового блюда`() {
        val result = porridge()
        assertEquals(296.0, result.total.kcal, 1e-9)
        assertEquals(118.4, result.per100.kcal, 1e-9)
    }

    @Test
    fun `итог дня суммирует точные порции и округляет в конце`() {
        fun entry(grams: Double) = DiaryEntry(
            id = "e", date = "2026-12-02", foodKind = FoodKind.Product, foodId = "p", nameSnapshot = "x",
            portionGrams = grams, per100 = Nutrients(0.0, 0.14, 0.0, 0.0), createdAt = 0, updatedAt = 0,
        )
        val total = Nutrition.summarize(listOf(entry(100.0), entry(100.0)))
        assertEquals("0,1", Format.macro(0.14))
        assertEquals("0,3", Format.macro(total.protein))
    }

    @Test
    fun `доля на экране в процентах — 100 это 100 г продукта или всё блюдо`() {
        assertEquals(150.0, Nutrition.gramsForShare(1.5, Nutrition.PRODUCT_SHARE_GRAMS), 1e-9)
        assertEquals(0.5, Nutrition.shareForGrams(50.0, Nutrition.PRODUCT_SHARE_GRAMS), 1e-9)
        assertEquals(50.0, Nutrition.gramsForPercent(50.0, Nutrition.PRODUCT_SHARE_GRAMS), 1e-9)
        assertEquals(100.0, Nutrition.productShareGrams(null), 1e-9)
        assertEquals(330.0, Nutrition.productShareGrams(330.0), 1e-9)
        assertEquals(165.0, Nutrition.gramsForPercent(50.0, Nutrition.productShareGrams(330.0)), 1e-9)
        val scaled = Nutrition.portion(Nutrients(100.0, 18.0, 5.0, 3.0), 165.0)
        assertEquals(165.0, scaled.kcal, 1e-9)
        assertEquals(18.0 * 1.65, scaled.protein, 1e-9)
        assertEquals(50.0, Nutrition.percentForGrams(125.0, 250.0), 1e-9)
        val half = Nutrition.portion(porridge().per100, Nutrition.gramsForPercent(50.0, 250.0))
        assertEquals("148", Format.kcal(half.kcal))
        assertEquals("50", Nutrition.mirrorPortion("50", 100.0, fromGrams = true))
        assertEquals("50", Nutrition.mirrorPortion("50", 100.0, fromGrams = false))
        assertEquals("125", Nutrition.mirrorPortion("50", 250.0, fromGrams = false))
        assertEquals("", Nutrition.mirrorPortion("  ", 100.0, fromGrams = true))
        assertEquals(null, Nutrition.mirrorPortion("1,", 100.0, fromGrams = true))
    }

    @Test
    fun `калории не вычисляются из БЖУ`() {
        val product = Product("p", "Тест", kcal = 10.0, protein = 10.0, fat = 10.0, carbs = 10.0, archived = false, createdAt = 0, updatedAt = 0, lastUsedAt = null)
        assertEquals(10.0, product.per100.kcal)
    }

    @Test
    fun `блюдо без массы готового блюда или ингредиентов не считается`() {
        assertNull(Nutrition.recipe(listOf(Nutrition.IngredientPart(oatmeal, 80.0)), 0.0))
        assertNull(Nutrition.recipe(emptyList(), 100.0))
    }

    @Test
    fun `блюдо с неизвестным продуктом не считается`() {
        val recipe = Recipe("r", "Каша", listOf(RecipeIngredient("missing", 50.0)), 100.0, false, 0, 0, null)
        assertNull(Nutrition.recipePer100(recipe, emptyMap()))
    }

    @Test
    fun `порция записи считается по источнику, снимок остаётся если источника нет`() {
        val entry = DiaryEntry(
            id = "e",
            date = "2026-12-02",
            foodKind = FoodKind.Recipe,
            foodId = "r",
            nameSnapshot = "Каша",
            portionGrams = 125.0,
            per100 = Nutrients(118.4, 4.16, 2.24, 19.84),
            createdAt = 0,
            updatedAt = 0,
        )
        val live = Nutrition.applySource(entry, "Каша", Nutrients(128.0, 4.16, 2.24, 19.84))
        assertEquals(125.0, live.portionGrams)
        assertEquals("160", Format.kcal(Nutrition.entry(live).kcal))
        val gone = Nutrition.applySource(entry, null, null)
        assertEquals("148", Format.kcal(Nutrition.entry(gone).kcal))
        val broken = Nutrition.applySource(entry, "Каша новая", null)
        assertEquals("Каша новая", broken.nameSnapshot)
        assertEquals("148", Format.kcal(Nutrition.entry(broken).kcal))
    }

    @Test
    fun `блюдо считается по текущим значениям продуктов, архивный продукт не мешает`() {
        val product = Product("p", "Овсянка", 370.0, 13.0, 7.0, 62.0, archived = true, createdAt = 0, updatedAt = 0, lastUsedAt = null)
        val recipe = Recipe("r", "Каша", listOf(RecipeIngredient("p", 80.0)), 250.0, false, 0, 0, null)
        val per100 = requireNotNull(Nutrition.recipePer100(recipe, mapOf("p" to product)))
        assertEquals(370.0 * 0.8 * 100 / 250, per100.kcal, 1e-9)
    }
}
