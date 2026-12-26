package app.kbzhulik.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val archived: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val lastUsedAt: Long?,
    /** Масса упаковки, г. `null` — не задана. */
    val packageGrams: Double?,
    /** JSON-массив строк. Пустая строка и `[]` — тэгов нет. */
    @ColumnInfo(defaultValue = "''")
    val tags: String = "",
)

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val cookedWeightGrams: Double,
    val archived: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val lastUsedAt: Long?,
    /** JSON-массив строк. Пустая строка и `[]` — тэгов нет. */
    @ColumnInfo(defaultValue = "''")
    val tags: String = "",
)

/** Ингредиенты блюда. [position] хранит порядок строк. Продукт по [productId] не связан внешним ключом: архивные позиции остаются. */
@Entity(
    tableName = "recipe_ingredients",
    primaryKeys = ["recipeId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("productId")],
)
data class RecipeIngredientEntity(
    val recipeId: String,
    val position: Int,
    val productId: String,
    val grams: Double,
)

/** Запись дневника со снимком КБЖУ на 100 г. */
@Entity(tableName = "diary_entries", indices = [Index("date")])
data class DiaryEntryEntity(
    @PrimaryKey val id: String,
    val date: String,
    val foodKind: String,
    val foodId: String,
    val nameSnapshot: String,
    val portionGrams: Double,
    val kcal100: Double,
    val protein100: Double,
    val fat100: Double,
    val carbs100: Double,
    @ColumnInfo(defaultValue = "0") val labelKcal: Double,
    @ColumnInfo(defaultValue = "0") val labelProtein: Double,
    @ColumnInfo(defaultValue = "0") val labelFat: Double,
    @ColumnInfo(defaultValue = "0") val labelCarbs: Double,
    val createdAt: Long,
    val updatedAt: Long,
    val manualKcal: Double?,
    val manualProtein: Double?,
    val manualFat: Double?,
    val manualCarbs: Double?,
    val customPortion: String? = null,
)

@Entity(tableName = "weights")
data class WeightEntity(
    @PrimaryKey val date: String,
    val kg: Double,
    val updatedAt: Long,
)

@Entity(tableName = "goal_history", primaryKeys = ["metric", "date"])
data class GoalChangeEntity(
    val metric: String,
    val date: String,
    val mode: String,
    val lower: Double?,
    val upper: Double?,
)
