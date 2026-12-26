package app.kbzhulik.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Версия 4 — история целей. Версия 3 — колонка `tags` у продуктов и блюд. Версия 2 — `products.packageGrams`. Версия 1 — начальная схема.
 * Не использовать `fallbackToDestructiveMigration`: обновление не должно стирать дневник.
 */
@Database(
    entities = [
        ProductEntity::class,
        RecipeEntity::class,
        RecipeIngredientEntity::class,
        DiaryEntryEntity::class,
        WeightEntity::class,
        GoalChangeEntity::class,
    ],
    version = 7,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun products(): ProductDao
    abstract fun recipes(): RecipeDao
    abstract fun diary(): DiaryDao
    abstract fun weights(): WeightDao
    abstract fun goals(): GoalDao

    companion object {
        const val NAME = "kbzhulik.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `products` ADD COLUMN `packageGrams` REAL")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `products` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `recipes` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `goal_history` (
                        `metric` TEXT NOT NULL, `date` TEXT NOT NULL, `mode` TEXT NOT NULL,
                        `lower` REAL, `upper` REAL, PRIMARY KEY(`metric`, `date`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (column in listOf("labelKcal", "labelProtein", "labelFat", "labelCarbs")) {
                    db.execSQL("ALTER TABLE diary_entries ADD COLUMN $column REAL NOT NULL DEFAULT 0")
                }
                db.execSQL(
                    """
                    UPDATE diary_entries SET labelKcal = kcal100, labelProtein = protein100,
                        labelFat = fat100, labelCarbs = carbs100
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (column in listOf("manualKcal", "manualProtein", "manualFat", "manualCarbs")) {
                    db.execSQL("ALTER TABLE diary_entries ADD COLUMN $column REAL")
                }
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE diary_entries ADD COLUMN customPortion TEXT")
            }
        }

        fun open(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                .build()
    }
}
