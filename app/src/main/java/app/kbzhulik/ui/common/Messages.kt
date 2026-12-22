package app.kbzhulik.ui.common

import androidx.annotation.StringRes
import app.kbzhulik.R
import app.kbzhulik.domain.DomainError
import app.kbzhulik.domain.FieldError

@StringRes
fun FieldError.messageRes(): Int = when (this) {
    FieldError.Empty -> R.string.field_empty
    FieldError.NotNumber -> R.string.field_not_number
    FieldError.InvalidExpression -> R.string.portion_invalid_expression
    FieldError.DivisionByZero -> R.string.portion_zero_divisor
    FieldError.NotPositive -> R.string.field_not_positive
    FieldError.Negative -> R.string.field_negative
    FieldError.NameRequired -> R.string.field_name_required
    FieldError.NameTaken -> R.string.field_name_taken
    FieldError.NeedIngredient -> R.string.field_need_ingredient
    FieldError.PickProduct -> R.string.field_pick_product
}

@StringRes
fun DomainError.messageRes(): Int = when (this) {
    DomainError.InvalidDate -> R.string.err_invalid_date
    DomainError.InvalidPortion -> R.string.err_invalid_portion
    DomainError.NameRequired -> R.string.field_name_required
    DomainError.NameTaken -> R.string.field_name_taken
    DomainError.InvalidNutrient -> R.string.err_invalid_nutrient
    DomainError.InvalidPackageGrams -> R.string.err_invalid_package
    DomainError.NeedIngredient -> R.string.field_need_ingredient
    DomainError.InvalidCookedWeight -> R.string.err_invalid_cooked
    DomainError.InvalidIngredientWeight -> R.string.err_invalid_ingredient_weight
    DomainError.UnknownIngredientProduct -> R.string.err_unknown_ingredient
    DomainError.InvalidWeight -> R.string.err_invalid_weight
    DomainError.InvalidGoal -> R.string.err_invalid_goal
    DomainError.ProductUnavailable -> R.string.err_product_unavailable
    DomainError.RecipeUnavailable -> R.string.err_recipe_unavailable
    DomainError.RecipeNotCalculable -> R.string.err_recipe_not_calculable
    DomainError.ProductNotFound -> R.string.err_product_not_found
    DomainError.RecipeNotFound -> R.string.err_recipe_not_found
    DomainError.EntryNotFound -> R.string.err_entry_not_found
    DomainError.FoodNotFound -> R.string.err_food_not_found
    DomainError.ProductInUse -> R.string.err_product_in_use
    DomainError.BackupInvalid -> R.string.err_backup_invalid
}

/** Текст ошибки операции: ожидаемая ошибка предметного слоя или запасной ресурс. */
@StringRes
fun Throwable.messageRes(@StringRes fallback: Int = R.string.err_generic): Int =
    (this as? app.kbzhulik.domain.DomainException)?.error?.messageRes() ?: fallback
