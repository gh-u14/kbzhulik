package app.kbzhulik.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ValidationTest {
    @Test
    fun `продукт принимает запятую и нули`() {
        val result = Validation.product(" Овсянка ", "370", "13,5", "7", "0")
        assertEquals(ValidationResult.Valid(ProductForm("Овсянка", 370.0, 13.5, 7.0, 0.0)), result)
    }

    @Test
    fun `продукт показывает ошибку у каждого поля`() {
        val result = Validation.product("  ", "", "abc", "-1", "")
        val errors = assertIs<ValidationResult.Invalid>(result).errors
        assertEquals(FieldError.NameRequired, errors[FormKeys.NAME])
        assertEquals(FieldError.Empty, errors[FormKeys.KCAL])
        assertEquals(FieldError.NotNumber, errors[FormKeys.PROTEIN])
        assertEquals(FieldError.Negative, errors[FormKeys.FAT])
        assertEquals(FieldError.Empty, errors[FormKeys.CARBS])
    }

    @Test
    fun `блюдо требует ингредиент, продукт из словаря и массы больше нуля`() {
        val known = setOf("p1")
        val empty = assertIs<ValidationResult.Invalid>(Validation.recipe("Каша", emptyList(), known)).errors
        assertEquals(FieldError.NeedIngredient, empty[FormKeys.INGREDIENTS])

        val bad = assertIs<ValidationResult.Invalid>(
            Validation.recipe("", listOf(IngredientInput("", "10"), IngredientInput("p1", "0")), known),
        ).errors
        assertEquals(FieldError.NameRequired, bad[FormKeys.NAME])
        assertEquals(FieldError.PickProduct, bad[FormKeys.ingredientProduct(0)])
        assertEquals(FieldError.NotPositive, bad[FormKeys.ingredientGrams(1)])
    }

    @Test
    fun `корректное блюдо берёт массу всего блюда из ингредиентов`() {
        val result = Validation.recipe(" Каша ", listOf(IngredientInput("p1", "80"), IngredientInput("p2", "220,5")), setOf("p1", "p2"))
        assertEquals(
            ValidationResult.Valid(RecipeForm("Каша", 300.5, listOf(RecipeIngredient("p1", 80.0), RecipeIngredient("p2", 220.5)))),
            result,
        )
    }

    @Test
    fun `масса упаковки необязательна, ноль и минус отклоняются`() {
        val empty = Validation.product("Творог", "100", "1", "1", "1", "  ")
        assertEquals(null, assertIs<ValidationResult.Valid<ProductForm>>(empty).value.packageGrams)

        val comma = Validation.product("Творог", "100", "1", "1", "1", "330,5")
        assertEquals(330.5, assertIs<ValidationResult.Valid<ProductForm>>(comma).value.packageGrams)

        val zero = assertIs<ValidationResult.Invalid>(Validation.product("Творог", "100", "1", "1", "1", "0")).errors
        assertEquals(FieldError.NotPositive, zero[FormKeys.PACKAGE_GRAMS])
        val negative = assertIs<ValidationResult.Invalid>(Validation.product("Творог", "100", "1", "1", "1", "-5")).errors
        assertEquals(FieldError.NotPositive, negative[FormKeys.PACKAGE_GRAMS])
        val text = assertIs<ValidationResult.Invalid>(Validation.product("Творог", "100", "1", "1", "1", "нет")).errors
        assertEquals(FieldError.NotNumber, text[FormKeys.PACKAGE_GRAMS])
    }

    @Test
    fun `тэги режутся по запятой, пустые куски и повтор отбрасываются`() {
        assertEquals(emptyList(), Validation.parseTags("  "))
        assertEquals(emptyList(), Validation.parseTags(" , , "))
        assertEquals(listOf("хлопья", "Каша"), Validation.parseTags(" хлопья, , Каша, хлопья , КАША "))
        val product = assertIs<ValidationResult.Valid<ProductForm>>(
            Validation.product("Овсянка", "1", "0", "0", "0", tags = "хлопья, каша"),
        )
        assertEquals(listOf("хлопья", "каша"), product.value.tags)
        val recipe = assertIs<ValidationResult.Valid<RecipeForm>>(
            Validation.recipe("Каша", listOf(IngredientInput("p1", "10")), setOf("p1"), tags = "утро, Утро"),
        )
        assertEquals(listOf("утро"), recipe.value.tags)
    }

    @Test
    fun `масса порции больше нуля`() {
        assertEquals(ValidationResult.Valid(125.0), Validation.portionGrams("125"))
        assertEquals(FieldError.Empty, assertIs<ValidationResult.Invalid>(Validation.portionGrams("")).errors[FormKeys.GRAMS])
        assertEquals(FieldError.NotPositive, assertIs<ValidationResult.Invalid>(Validation.portionGrams("0")).errors[FormKeys.GRAMS])
        assertEquals(ValidationResult.Valid(0.5), Validation.portionShare("0,5"))
        assertEquals(FieldError.Empty, assertIs<ValidationResult.Invalid>(Validation.portionShare("")).errors[FormKeys.SHARE])
    }
}
