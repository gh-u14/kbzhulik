package app.kbzhulik.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface ProductDao {
    @Query("SELECT * FROM products")
    suspend fun all(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id IN (:ids)")
    suspend fun byIds(ids: List<String>): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun get(id: String): ProductEntity?

    @Upsert
    suspend fun upsert(product: ProductEntity)

    @Upsert
    suspend fun upsertAll(products: List<ProductEntity>)

    @Query("UPDATE products SET lastUsedAt = :at WHERE id = :id")
    suspend fun setLastUsed(id: String, at: Long)

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM products")
    suspend fun clear()
}

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipes")
    suspend fun all(): List<RecipeEntity>

    @Query("SELECT * FROM recipes WHERE id IN (:ids)")
    suspend fun byIds(ids: List<String>): List<RecipeEntity>

    @Query("SELECT * FROM recipe_ingredients WHERE recipeId IN (:ids) ORDER BY recipeId, position")
    suspend fun ingredientsByIds(ids: List<String>): List<RecipeIngredientEntity>

    @Query("SELECT * FROM recipes WHERE id = :id")
    suspend fun get(id: String): RecipeEntity?

    @Query("SELECT * FROM recipe_ingredients ORDER BY recipeId, position")
    suspend fun allIngredients(): List<RecipeIngredientEntity>

    @Query("SELECT * FROM recipe_ingredients WHERE recipeId = :recipeId ORDER BY position")
    suspend fun ingredients(recipeId: String): List<RecipeIngredientEntity>

    @Upsert
    suspend fun upsert(recipe: RecipeEntity)

    @Upsert
    suspend fun upsertAll(recipes: List<RecipeEntity>)

    @Query("DELETE FROM recipe_ingredients WHERE recipeId = :recipeId")
    suspend fun deleteIngredients(recipeId: String)

    @Upsert
    suspend fun upsertIngredients(items: List<RecipeIngredientEntity>)

    @Query("UPDATE recipes SET lastUsedAt = :at WHERE id = :id")
    suspend fun setLastUsed(id: String, at: Long)

    @Query("DELETE FROM recipes WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM recipe_ingredients")
    suspend fun clearIngredients()

    @Query("DELETE FROM recipes")
    suspend fun clear()
}

@Dao
interface DiaryDao {
    @Query("SELECT * FROM diary_entries WHERE date = :date ORDER BY createdAt, id")
    suspend fun on(date: String): List<DiaryEntryEntity>

    @Query("SELECT * FROM diary_entries WHERE id = :id")
    suspend fun get(id: String): DiaryEntryEntity?

    @Query("SELECT * FROM diary_entries WHERE date BETWEEN :first AND :last ORDER BY date, createdAt, id")
    suspend fun between(first: String, last: String): List<DiaryEntryEntity>

    @Query("SELECT * FROM diary_entries")
    suspend fun all(): List<DiaryEntryEntity>

    @Query("SELECT portionGrams FROM diary_entries WHERE foodKind = :foodKind AND foodId = :foodId ORDER BY createdAt DESC, id DESC LIMIT 1")
    suspend fun lastPortionGrams(foodKind: String, foodId: String): Double?

    @Query("SELECT * FROM diary_entries WHERE foodKind = :foodKind AND foodId = :foodId ORDER BY createdAt, id")
    suspend fun ofFood(foodKind: String, foodId: String): List<DiaryEntryEntity>

    @Upsert
    suspend fun upsert(entry: DiaryEntryEntity)

    @Upsert
    suspend fun upsertAll(entries: List<DiaryEntryEntity>)

    @Query("DELETE FROM diary_entries WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM diary_entries")
    suspend fun clear()
}

@Dao
interface WeightDao {
    @Query("SELECT * FROM weights WHERE date = :date")
    suspend fun get(date: String): WeightEntity?

    @Query("SELECT * FROM weights WHERE date BETWEEN :first AND :last ORDER BY date")
    suspend fun between(first: String, last: String): List<WeightEntity>

    @Query("SELECT * FROM weights")
    suspend fun all(): List<WeightEntity>

    @Upsert
    suspend fun upsert(weight: WeightEntity)

    @Upsert
    suspend fun upsertAll(weights: List<WeightEntity>)

    @Query("DELETE FROM weights WHERE date = :date")
    suspend fun delete(date: String)

    @Query("DELETE FROM weights")
    suspend fun clear()
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goal_history ORDER BY metric, date")
    suspend fun all(): List<GoalChangeEntity>

    @Query("""
        SELECT history.* FROM goal_history AS history
        JOIN (
            SELECT metric, MAX(date) AS date FROM goal_history WHERE date <= :date GROUP BY metric
        ) AS latest ON history.metric = latest.metric AND history.date = latest.date
    """)
    suspend fun on(date: String): List<GoalChangeEntity>

    @Upsert
    suspend fun upsert(change: GoalChangeEntity)

    @Upsert
    suspend fun upsertAll(changes: List<GoalChangeEntity>)

    @Query("DELETE FROM goal_history WHERE metric = :metric AND date = :date")
    suspend fun delete(metric: String, date: String)

    @Query("DELETE FROM goal_history")
    suspend fun clear()
}
