package app.kbzhulik.data

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kbzhulik.domain.Backup
import app.kbzhulik.domain.CalendarMark
import app.kbzhulik.domain.BackupReadResult
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.DomainError
import app.kbzhulik.domain.DomainException
import app.kbzhulik.domain.ManualMeal
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.GoalChange
import app.kbzhulik.domain.GoalCondition
import app.kbzhulik.domain.GoalMode
import app.kbzhulik.domain.NutrientMetric
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.domain.ProductInput
import app.kbzhulik.domain.RecipeInput
import app.kbzhulik.domain.RecipeIngredient
import app.kbzhulik.domain.StatisticsPeriod
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Проверка слоя Room на устройстве или эмуляторе: `./gradlew :app:connectedDebugAndroidTest`. */
@RunWith(AndroidJUnit4::class)
class RoomDiaryStoreTest {
    private lateinit var db: AppDatabase
    private lateinit var store: RoomDiaryStore
    private lateinit var service: DiaryService
    private var clock = 1_000L

    @Test
    fun manualFieldsSurviveRoomAndBackup() = runTest {
        val meal = ManualMeal(435.5, fat = 0.0)
        val entry = service.saveManual("2026-12-21", meal, grams = 350.0)
        assertEquals(entry, store.entry(entry.id))
        val copy = assertIs<BackupReadResult.Ok>(Backup.parse(Backup.toJson(service.exportBackup())))
        service.deleteEntry(entry.id)
        service.importBackup(copy.data)
        assertEquals(entry, service.getEntry(entry.id))
    }

    @Test
    fun customPortionSurvivesRoomAndRestore() = runTest {
        val (_, recipe) = porridge()
        val food = requireNotNull(service.entryFood(FoodKind.Recipe, recipe))
        val portion = app.kbzhulik.domain.CustomPortion.from(requireNotNull(food.details), 250.0)
            .edit(300.0, 0, 90.5)
        val entry = service.addEntry("2026-12-26", FoodKind.Recipe, recipe, portion.mass, portion)
        assertEquals(entry, store.entry(entry.id))
        val backup = assertIs<BackupReadResult.Ok>(Backup.parse(Backup.toJson(service.exportBackup())))
        service.deleteEntry(entry.id)
        service.importBackup(backup.data)
        assertEquals(entry, service.getEntry(entry.id))
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        store = RoomDiaryStore(db)
        service = DiaryService(store, now = { clock++ })
    }

    @After
    fun tearDown() = db.close()

    private suspend fun porridge(): Pair<String, String> {
        val oatmeal = service.saveProduct(ProductInput(name = "Овсянка", kcal = 370.0, protein = 13.0, fat = 7.0, carbs = 62.0))
        val water = service.saveProduct(ProductInput(name = "Вода", kcal = 0.0, protein = 0.0, fat = 0.0, carbs = 0.0))
        val recipe = service.saveRecipe(
            RecipeInput(name = "Каша", ingredients = listOf(RecipeIngredient(oatmeal, 80.0), RecipeIngredient(water, 220.0)), cookedWeightGrams = 250.0),
        )
        return oatmeal to recipe
    }

    @Test
    fun statisticsIncludesBothBoundariesAndReloadsAfterRestore() = runTest {
        val (_, recipe) = porridge()
        val first = "2024-02-01"
        val last = "2024-02-29"
        for (day in listOf("2024-01-31", first, last, "2024-03-01")) {
            service.addEntry(day, FoodKind.Recipe, recipe, 100.0)
            service.setWeight(day, 70.0)
        }
        suspend fun load() = service.loadStatistics(first, StatisticsPeriod.Month, "2024-03-01")
        val stats = load()
        assertEquals(2, stats.foodDays)
        assertEquals(2, stats.weight.count)
        assertEquals(first, stats.weight.first?.date)
        assertEquals(last, stats.weight.last?.date)
        assertEquals(Nutrition.summarize(service.loadDay(last).entries), stats.points.last().nutrients)
        val backup = service.exportBackup()
        service.deleteEntry(service.loadDay(first).entries.single().id)
        assertEquals(1, load().foodDays)
        service.importBackup(backup)
        assertEquals(stats, load())
    }

    @Test
    fun calendarObservesEntriesWeightAndRestore() = runTest {
        val day = "2024-02-29"
        val (product, _) = porridge()
        val dates = service.calendarMarks(java.time.YearMonth.of(2024, 2)).produceIn(backgroundScope)
        try {
            assertEquals(emptySet(), dates.receive().keys)
            val entry = service.addEntry(day, FoodKind.Product, product, 10.0)
            assertEquals(setOf(day), dates.receive().keys)
            service.setGoal(NutrientMetric.Calories, GoalCondition(GoalMode.Minimum, lower = 1000.0), day)
            assertEquals(CalendarMark.Major, dates.receive()[day])
            service.setWeight(day, 75.0)
            service.deleteEntry(entry.id)
            assertEquals(CalendarMark.Unrated, dates.receive()[day])
            val backup = service.exportBackup()
            service.setWeight("2024-02-01", 74.0)
            assertEquals(setOf(day, "2024-02-01"), dates.receive().keys)
            service.setWeight(day, null)
            assertEquals(setOf("2024-02-01"), dates.receive().keys)
            service.importBackup(backup)
            assertEquals(setOf(day), dates.receive().keys)
        } finally {
            dates.cancel()
        }
    }

    @Test
    fun dictionaryEditUpdatesPortionAndSurvivesRestart() = runTest {
        val (oatmeal, recipe) = porridge()
        val entry = service.addEntry("2026-12-02", FoodKind.Recipe, recipe, 125.0)
        service.saveProduct(ProductInput(id = oatmeal, name = "Овсянка", kcal = 400.0, protein = 13.0, fat = 7.0, carbs = 62.0))

        val stored = assertNotNull(RoomDiaryStore(db).entry(entry.id))
        assertEquals(125.0, stored.portionGrams)
        assertEquals("160", Format.kcal(Nutrition.entry(stored).kcal))
        service.updateEntry(entry.id, 250.0)
        assertEquals("320", Format.kcal(Nutrition.entry(assertNotNull(service.getEntry(entry.id))).kcal))
    }

    @Test
    fun recipeIngredientsKeepOrderAndAreReplacedOnEdit() = runTest {
        val (oatmeal, recipe) = porridge()
        val before = assertNotNull(service.getRecipe(recipe))
        assertEquals(listOf(80.0, 220.0), before.ingredients.map { it.grams })

        service.saveRecipe(RecipeInput(id = recipe, name = "Каша", ingredients = listOf(RecipeIngredient(oatmeal, 50.0)), cookedWeightGrams = 100.0))
        assertEquals(listOf(50.0), assertNotNull(service.getRecipe(recipe)).ingredients.map { it.grams })
    }

    @Test
    fun entriesOfOneDayAreSortedAndIsolatedFromOtherDays() = runTest {
        val (oatmeal, _) = porridge()
        val first = service.addEntry("2026-12-01", FoodKind.Product, oatmeal, 10.0)
        val second = service.addEntry("2026-12-01", FoodKind.Product, oatmeal, 20.0)
        service.addEntry("2026-12-02", FoodKind.Product, oatmeal, 30.0)
        assertEquals(listOf(first.id, second.id), service.loadDay("2026-12-01").entries.map { it.id })
        assertEquals(1, service.loadDay("2026-12-02").entries.size)
    }

    @Test
    fun weightIsStoredPerDayAndClearable() = runTest {
        service.setWeight("2026-12-01", 70.5)
        service.setWeight("2026-12-01", 70.0)
        assertEquals(70.0, service.loadDay("2026-12-01").weight?.kg)
        service.setWeight("2026-12-01", null)
        assertNull(service.loadDay("2026-12-01").weight)
    }

    @Test
    fun backupRoundTripKeepsEverything() = runTest {
        val (_, recipe) = porridge()
        service.addEntry("2026-12-01", FoodKind.Recipe, recipe, 125.0)
        service.setWeight("2026-12-01", 70.5)
        val json = Backup.toJson(service.exportBackup())

        val parsed = assertIs<BackupReadResult.Ok>(Backup.parse(json))
        service.importBackup(parsed.data)
        val again = service.exportBackup()
        assertEquals(parsed.data.products, again.products)
        assertEquals(parsed.data.recipes, again.recipes)
        assertEquals(parsed.data.entries, again.entries)
        assertEquals(parsed.data.weights, again.weights)
    }

    @Test
    fun failedReplaceRollsBackWholeTransaction() = runTest {
        val (oatmeal, _) = porridge()
        service.addEntry("2026-12-02", FoodKind.Product, oatmeal, 100.0)
        service.setWeight("2026-12-02", 71.0)
        val before = service.exportBackup()
        val incoming = before.copy(products = emptyList(), recipes = emptyList(), entries = emptyList(), weights = emptyList())

        assertFailsWith<IllegalStateException> {
            store.transaction {
                store.replaceAll(incoming)
                error("сбой после очистки")
            }
        }

        val after = service.exportBackup()
        assertEquals(before.products, after.products)
        assertEquals(before.recipes, after.recipes)
        assertEquals(before.entries, after.entries)
        assertEquals(before.weights, after.weights)
    }

    @Test
    fun archivedProductIsRejectedForNewEntries() = runTest {
        val (oatmeal, _) = porridge()
        service.archiveFood(FoodKind.Product, oatmeal)
        val error = assertFailsWith<DomainException> { service.addEntry("2026-12-02", FoodKind.Product, oatmeal, 10.0) }
        assertEquals(DomainError.ProductUnavailable, error.error)
    }

    @Test
    fun restoreAndDeleteRemoveArchivedRows() = runTest {
        val (oatmeal, porridge) = porridge()
        val entry = service.addEntry("2026-12-02", FoodKind.Recipe, porridge, 125.0)
        service.archiveFood(FoodKind.Product, oatmeal)
        assertEquals(
            DomainError.ProductInUse,
            assertFailsWith<DomainException> { service.deleteFood(FoodKind.Product, oatmeal) }.error,
        )
        service.restoreFood(FoodKind.Product, oatmeal)
        assertEquals(false, assertNotNull(service.getProduct(oatmeal)).archived)

        service.archiveFood(FoodKind.Recipe, porridge)
        service.deleteFood(FoodKind.Recipe, porridge)
        assertNull(service.getRecipe(porridge))
        assertEquals(0, store.recipes().size)
        assertEquals(125.0, assertNotNull(service.getEntry(entry.id)).portionGrams)
    }

    @Test
    fun migrationFromVersion1KeepsProductsDiaryAndWeight() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "kbzhulik-migration-v1.db"
        context.deleteDatabase(name)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `products` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `kcal` REAL NOT NULL, `protein` REAL NOT NULL, `fat` REAL NOT NULL, `carbs` REAL NOT NULL, `archived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `lastUsedAt` INTEGER, PRIMARY KEY(`id`))",
                        )
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `recipes` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `cookedWeightGrams` REAL NOT NULL, `archived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `lastUsedAt` INTEGER, PRIMARY KEY(`id`))",
                        )
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `recipe_ingredients` (`recipeId` TEXT NOT NULL, `position` INTEGER NOT NULL, `productId` TEXT NOT NULL, `grams` REAL NOT NULL, PRIMARY KEY(`recipeId`, `position`), FOREIGN KEY(`recipeId`) REFERENCES `recipes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipe_ingredients_productId` ON `recipe_ingredients` (`productId`)")
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `diary_entries` (`id` TEXT NOT NULL, `date` TEXT NOT NULL, `foodKind` TEXT NOT NULL, `foodId` TEXT NOT NULL, `nameSnapshot` TEXT NOT NULL, `portionGrams` REAL NOT NULL, `kcal100` REAL NOT NULL, `protein100` REAL NOT NULL, `fat100` REAL NOT NULL, `carbs100` REAL NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_diary_entries_date` ON `diary_entries` (`date`)")
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `weights` (`date` TEXT NOT NULL, `kg` REAL NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`date`))",
                        )
                        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
                        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '39cb5c1ef87dfe24f3920d4d0bf92c68')")
                        db.execSQL(
                            "INSERT INTO products (id, name, kcal, protein, fat, carbs, archived, createdAt, updatedAt, lastUsedAt) VALUES ('p1', 'Творог', 100, 18, 5, 3, 0, 1, 1, NULL)",
                        )
                        db.execSQL(
                            "INSERT INTO recipes (id, name, cookedWeightGrams, archived, createdAt, updatedAt, lastUsedAt) VALUES ('r1', 'Смесь', 100, 0, 1, 1, NULL)",
                        )
                        db.execSQL("INSERT INTO recipe_ingredients (recipeId, position, productId, grams) VALUES ('r1', 0, 'p1', 80)")
                        db.execSQL(
                            "INSERT INTO diary_entries (id, date, foodKind, foodId, nameSnapshot, portionGrams, kcal100, protein100, fat100, carbs100, createdAt, updatedAt) VALUES ('e1', '2026-12-01', 'product', 'p1', 'Творог', 165, 100, 18, 5, 3, 1, 1)",
                        )
                        db.execSQL("INSERT INTO weights (date, kg, updatedAt) VALUES ('2026-12-01', 70.5, 1)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        helper.writableDatabase.close()
        helper.close()

        val migrated = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6, AppDatabase.MIGRATION_6_7)
            .build()
        try {
            val migratedStore = RoomDiaryStore(migrated)
            val product = assertNotNull(migratedStore.product("p1"))
            assertEquals("Творог", product.name)
            assertNull(product.packageGrams)
            assertEquals(emptyList(), product.tags)
            assertEquals(100.0, product.kcal, 1e-9)
            val recipe = assertNotNull(migratedStore.recipe("r1"))
            assertEquals(80.0, recipe.ingredients.single().grams, 1e-9)
            assertEquals(emptyList(), recipe.tags)
            assertEquals(165.0, assertNotNull(migratedStore.entry("e1")).portionGrams, 1e-9)
            assertEquals(70.5, assertNotNull(migratedStore.weight("2026-12-01")).kg, 1e-9)
        } finally {
            migrated.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun migrationFromVersion2KeepsRowsAndLeavesTagsEmpty() = checkMigration(2)

    @Test
    fun migrationFromVersion3KeepsRowsAndStartsWithNoGoals() = checkMigration(3)

    @Test
    fun migrationFromVersion4KeepsLabelComposition() = checkMigration(4)

    @Test
    fun migrationFromLastV4ReleaseKeepsDictionaryEntries() = checkMigration(5)

    @Test
    fun migrationFromVersion6KeepsEntries() = checkMigration(6)

    private fun checkMigration(fromVersion: Int) = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "kbzhulik-migration-v$fromVersion.db"
        context.deleteDatabase(name)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(fromVersion) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `products` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `kcal` REAL NOT NULL, `protein` REAL NOT NULL, `fat` REAL NOT NULL, `carbs` REAL NOT NULL, `archived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `lastUsedAt` INTEGER, `packageGrams` REAL, PRIMARY KEY(`id`))",
                        )
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `recipes` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `cookedWeightGrams` REAL NOT NULL, `archived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `lastUsedAt` INTEGER, PRIMARY KEY(`id`))",
                        )
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `recipe_ingredients` (`recipeId` TEXT NOT NULL, `position` INTEGER NOT NULL, `productId` TEXT NOT NULL, `grams` REAL NOT NULL, PRIMARY KEY(`recipeId`, `position`), FOREIGN KEY(`recipeId`) REFERENCES `recipes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipe_ingredients_productId` ON `recipe_ingredients` (`productId`)")
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `diary_entries` (`id` TEXT NOT NULL, `date` TEXT NOT NULL, `foodKind` TEXT NOT NULL, `foodId` TEXT NOT NULL, `nameSnapshot` TEXT NOT NULL, `portionGrams` REAL NOT NULL, `kcal100` REAL NOT NULL, `protein100` REAL NOT NULL, `fat100` REAL NOT NULL, `carbs100` REAL NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_diary_entries_date` ON `diary_entries` (`date`)")
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `weights` (`date` TEXT NOT NULL, `kg` REAL NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`date`))",
                        )
                        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
                        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'c8f25d5b3dd519dcdfcbafc74b13c1d6')")
                        db.execSQL(
                            "INSERT INTO products (id, name, kcal, protein, fat, carbs, archived, createdAt, updatedAt, lastUsedAt, packageGrams) VALUES ('p1', 'Творог', 100, 18, 5, 3, 0, 1, 1, NULL, 330)",
                        )
                        db.execSQL(
                            "INSERT INTO recipes (id, name, cookedWeightGrams, archived, createdAt, updatedAt, lastUsedAt) VALUES ('r1', 'Смесь', 100, 0, 1, 1, NULL)",
                        )
                        db.execSQL("INSERT INTO recipe_ingredients (recipeId, position, productId, grams) VALUES ('r1', 0, 'p1', 80)")
                        db.execSQL(
                            "INSERT INTO diary_entries (id, date, foodKind, foodId, nameSnapshot, portionGrams, kcal100, protein100, fat100, carbs100, createdAt, updatedAt) VALUES ('e1', '2026-12-01', 'product', 'p1', 'Творог', 165, 100, 18, 5, 3, 1, 1)",
                        )
                        db.execSQL("INSERT INTO weights (date, kg, updatedAt) VALUES ('2026-12-01', 70.5, 1)")
                        if (fromVersion >= 6) AppDatabase.MIGRATION_5_6.migrate(db)
                        if (fromVersion >= 5) AppDatabase.MIGRATION_4_5.migrate(db)
                        if (fromVersion >= 4) AppDatabase.MIGRATION_3_4.migrate(db)
                        if (fromVersion >= 3) {
                            AppDatabase.MIGRATION_2_3.migrate(db)
                            db.execSQL("UPDATE products SET tags = '[\"завтрак\"]' WHERE id = 'p1'")
                        }
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        helper.writableDatabase.close()
        helper.close()

        val migrated = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6, AppDatabase.MIGRATION_6_7)
            .build()
        try {
            val migratedStore = RoomDiaryStore(migrated)
            val product = assertNotNull(migratedStore.product("p1"))
            assertEquals("Творог", product.name)
            assertEquals(330.0, product.packageGrams)
            assertEquals(if (fromVersion >= 3) listOf("завтрак") else emptyList(), product.tags)
            assertEquals(100.0, product.kcal, 1e-9)
            val recipe = assertNotNull(migratedStore.recipe("r1"))
            assertEquals(80.0, recipe.ingredients.single().grams, 1e-9)
            assertEquals(emptyList(), recipe.tags)
            val entry = assertNotNull(migratedStore.entry("e1"))
            assertNull(entry.manual)
            assertEquals(entry.per100, entry.labelPer100)
            assertEquals("Творог", entry.nameSnapshot)
            assertEquals(165.0, entry.portionGrams, 1e-9)
            assertEquals(70.5, assertNotNull(migratedStore.weight("2026-12-01")).kg, 1e-9)
            assertEquals(emptyList(), migratedStore.goalHistory())
            val day = "2026-12-01"
            val nextDay = "2026-12-02"
            val minimum = GoalCondition(GoalMode.Minimum, lower = 80.0)
            val maximum = GoalCondition(GoalMode.Maximum, upper = 110.0)
            val off = GoalCondition(GoalMode.None)
            migratedStore.putGoal(GoalChange(NutrientMetric.Protein, day, minimum))
            migratedStore.putGoal(GoalChange(NutrientMetric.Protein, day, maximum))
            migratedStore.putGoal(GoalChange(NutrientMetric.Protein, nextDay, off))
            migratedStore.putGoal(GoalChange(NutrientMetric.Fat, nextDay, maximum))
            assertEquals(emptyList(), migratedStore.goalsOn("2026-11-30"))
            assertEquals(listOf(maximum), migratedStore.goalsOn(day).map { it.condition })
            assertEquals(mapOf(NutrientMetric.Fat to maximum, NutrientMetric.Protein to off),
                migratedStore.goalsOn(nextDay).associate { it.metric to it.condition })

            val migratedService = DiaryService(migratedStore)
            migratedService.setGoal(NutrientMetric.Protein, maximum, "2026-11-30")
            assertEquals(listOf("2026-11-30", nextDay), migratedStore.goalHistory()
                .filter { it.metric == NutrientMetric.Protein }.map { it.date })
            assertEquals(maximum, migratedService.goalsOn(day)[NutrientMetric.Protein])
            assertEquals(off, migratedService.goalsOn(nextDay)[NutrientMetric.Protein])
            assertEquals(maximum, migratedService.goalsOn(nextDay)[NutrientMetric.Fat])
            val original = migratedService.exportBackup(java.time.Instant.EPOCH)
            val parsed = assertIs<BackupReadResult.Ok>(Backup.parse(Backup.toJson(original))).data
            val sql = migrated.openHelper.writableDatabase
            sql.execSQL("""
                CREATE TRIGGER reject_goals BEFORE INSERT ON goal_history
                BEGIN SELECT RAISE(ABORT, 'test import failure'); END
            """.trimIndent())
            assertFailsWith<android.database.sqlite.SQLiteException> { migratedService.importBackup(parsed) }
            assertEquals(original, migratedService.exportBackup(java.time.Instant.EPOCH))
            sql.execSQL("DROP TRIGGER reject_goals")
            migratedService.importBackup(parsed)
            assertEquals(original, migratedService.exportBackup(java.time.Instant.EPOCH))
        } finally {
            migrated.close()
            context.deleteDatabase(name)
        }
    }
}
