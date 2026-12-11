package app.kbzhulik.domain

enum class DomainError {
    InvalidDate,
    InvalidPortion,
    NameRequired,
    NameTaken,
    InvalidNutrient,
    InvalidPackageGrams,
    NeedIngredient,
    InvalidCookedWeight,
    InvalidIngredientWeight,
    UnknownIngredientProduct,
    InvalidWeight,
    ProductUnavailable,
    RecipeUnavailable,
    RecipeNotCalculable,
    ProductNotFound,
    RecipeNotFound,
    EntryNotFound,
    FoodNotFound,
    ProductInUse,
    InvalidGoal,
    BackupInvalid,
}

/** Ожидаемая ошибка предметного слоя. Текст по [error] подбирает UI через строковые ресурсы. */
class DomainException(val error: DomainError, message: String? = null) : Exception(message ?: error.name)
