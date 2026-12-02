package app.kbzhulik.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kbzhulik.domain.Backup
import app.kbzhulik.domain.BackupReadResult
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.DomainError
import app.kbzhulik.domain.DomainException
import app.kbzhulik.domain.Format
import app.kbzhulik.domain.FoodKind
import app.kbzhulik.domain.Nutrition
import app.kbzhulik.domain.ProductInput
import app.kbzhulik.domain.RecipeInput
import app.kbzhulik.domain.RecipeIngredient
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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
    fun snapshotSurvivesDictionaryEditAndRestart() = runTest {
        val (oatmeal, recipe) = porridge()
        val entry = service.addEntry("2026-12-02", FoodKind.Recipe, recipe, 125.0)
        service.saveProduct(ProductInput(id = oatmeal, name = "Овсянка", kcal = 400.0, protein = 13.0, fat = 7.0, carbs = 62.0))

        // Новое подключение к тому же хранилищу видит записанную порцию без изменений.
        val stored = assertNotNull(RoomDiaryStore(db).entry(entry.id))
        assertEquals("148", Format.kcal(Nutrition.entry(stored).kcal))
        service.updateEntry(entry.id, 250.0)
        assertEquals("296", Format.kcal(Nutrition.entry(assertNotNull(service.getEntry(entry.id))).kcal))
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
}
