package app.kbzhulik.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Версия 1 — начальная схема. Следующее изменение — `version = 2` и явная `Migration`.
 * Не использовать `fallbackToDestructiveMigration`: обновление не должно стирать дневник.
 */
@Database(
    entities = [
        ProductEntity::class,
        RecipeEntity::class,
        RecipeIngredientEntity::class,
        DiaryEntryEntity::class,
        WeightEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun products(): ProductDao
    abstract fun recipes(): RecipeDao
    abstract fun diary(): DiaryDao
    abstract fun weights(): WeightDao

    companion object {
        const val NAME = "kbzhulik.db"

        fun open(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME).build()
    }
}
