package app.kbzhulik.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Версия 2 — колонка `products.packageGrams`. Версия 1 — начальная схема.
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
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun products(): ProductDao
    abstract fun recipes(): RecipeDao
    abstract fun diary(): DiaryDao
    abstract fun weights(): WeightDao

    companion object {
        const val NAME = "kbzhulik.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `products` ADD COLUMN `packageGrams` REAL")
            }
        }

        fun open(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
