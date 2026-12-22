package app.kbzhulik.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlinx.coroutines.test.runTest
import org.junit.Test

class NutrientGoalsTest {
    private val minimum = GoalCondition(GoalMode.Minimum, lower = 100.0)
    private val maximum = GoalCondition(GoalMode.Maximum, upper = 100.0)
    private val range = GoalCondition(GoalMode.Range, lower = 80.0, upper = 100.0)
    private val noGoal = GoalCondition(GoalMode.None)

    @Test
    fun onlyNewlyMetGoalsAfterTodaysChangeTriggerFeedback() = runTest {
        val today = "2026-12-12"
        val yesterday = "2026-12-11"
        val noon = LocalDate.parse(today).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant()
        val service = DiaryService(InMemoryDiaryStore(), now = { noon.toEpochMilli() })
        val id = service.saveProduct(ProductInput(name = "Тест", kcal = 100.0, protein = 10.0, fat = 0.0, carbs = 0.0))
        service.setGoal(NutrientMetric.Calories, maximum, yesterday)
        service.setGoal(NutrientMetric.Protein, GoalCondition(GoalMode.Minimum, lower = 10.0), yesterday)
        suspend fun add(date: String, grams: Double) = service.changeEntryAndCheckGoals(date) {
            service.addEntry(date, FoodKind.Product, id, grams)
        }
        assertEquals(false, add(yesterday, 100.0))
        assertEquals(true, add(today, 100.0))
        val entry = service.loadDay(today).entries.single()
        suspend fun edit(grams: Double) = service.changeEntryAndCheckGoals(today) {
            service.updateEntry(entry.id, grams)
        }
        assertEquals(false, edit(100.0))
        assertEquals(false, edit(95.0))
        service.setGoal(NutrientMetric.Protein, noGoal)
        assertEquals(false, edit(125.0))
        assertEquals(true, edit(100.0))
        assertEquals(false, add(today, 25.0))
        val extra = service.loadDay(today).entries.single { it.id != entry.id }
        assertEquals(true, service.changeEntryAndCheckGoals(today) { service.deleteEntry(extra.id) })
        assertEquals(false, service.changeEntryAndCheckGoals(today) { service.deleteEntry(entry.id) })
    }

    @Test
    fun changesAreIndependentAndOnlyApplyFromTheirLocalDate() = runTest {
        val store = InMemoryDiaryStore()
        val zone = ZoneId.systemDefault()
        var day = LocalDate.parse("2026-12-01")
        val service = DiaryService(store, now = { day.atStartOfDay(zone).toInstant().toEpochMilli() })

        assertEquals(emptyMap(), service.goalsOn(day.toString()))
        service.setGoal(NutrientMetric.Protein, minimum)
        day = day.plusDays(1)
        service.setGoal(NutrientMetric.Fat, maximum)
        service.setGoal(NutrientMetric.Fat, range)
        day = day.plusDays(1)
        service.setGoal(NutrientMetric.Protein, noGoal)

        assertEquals(emptyMap(), service.goalsOn("2026-11-30"))
        assertEquals(mapOf(NutrientMetric.Protein to minimum), service.goalsOn("2026-12-01"))
        assertEquals(mapOf(NutrientMetric.Protein to minimum, NutrientMetric.Fat to range), service.goalsOn("2026-12-02"))
        assertEquals(mapOf(NutrientMetric.Protein to noGoal, NutrientMetric.Fat to range), service.goalsOn("2026-12-04"))
        assertEquals(3, store.goalHistory().size)

        for (invalid in listOf(
            GoalCondition(GoalMode.None, lower = 1.0),
            GoalCondition(GoalMode.Minimum),
            GoalCondition(GoalMode.Maximum, upper = Double.POSITIVE_INFINITY),
            GoalCondition(GoalMode.Maximum, upper = 0.0),
            GoalCondition(GoalMode.Range, lower = 2.0, upper = 1.0),
        )) {
            assertEquals(
                DomainError.InvalidGoal,
                assertFailsWith<DomainException> { service.setGoal(NutrientMetric.Protein, invalid) }.error,
            )
        }
        assertEquals(3, store.goalHistory().size)
    }

    @Test
    fun backdatedGoalEndsAtNextChangeOfSameMetric() = runTest {
        val service = DiaryService(InMemoryDiaryStore())
        val protein = NutrientMetric.Protein
        service.setGoal(protein, maximum, "2026-12-11")
        service.setGoal(NutrientMetric.Fat, range, "2026-12-05")
        service.setGoal(protein, minimum, "2026-12-01")
        assertEquals(emptyMap(), service.goalsOn("2026-11-30"))
        for (day in 1..10) {
            val goals = service.goalsOn(DateKeys.shift("2026-12-01", day - 1))
            assertEquals(minimum, goals[protein])
            assertEquals(if (day < 5) null else range, goals[NutrientMetric.Fat])
        }
        assertEquals(maximum, service.goalsOn("2026-12-11")[protein])
        assertEquals(maximum, service.goalsOn("2027-01-01")[protein])
        val invalid = assertFailsWith<DomainException> { service.setGoal(protein, range, "2026-02-29") }
        assertEquals(DomainError.InvalidDate, invalid.error)
    }

    @Test
    fun matchingConditionsMergeInBothDirectionsAndDoNotSplitLaterEdits() = runTest {
        val store = InMemoryDiaryStore()
        val service = DiaryService(store)
        val metric = NutrientMetric.Calories
        service.setGoal(metric, range, "2026-12-11")
        service.setGoal(metric, range.copy(), "2026-12-01")
        service.setGoal(metric, range, "2026-12-05")
        assertEquals(listOf(GoalChange(metric, "2026-12-01", range)), store.goalHistory())
        service.setGoal(metric, maximum, "2026-12-03")
        assertEquals(maximum, service.goalsOn("2026-12-11")[metric])
        service.setGoal(metric, range, "2026-12-12")
        service.setGoal(metric, range, "2026-12-03")
        assertEquals(listOf(GoalChange(metric, "2026-12-01", range)), store.goalHistory())
    }

    @Test
    fun disablingAndFutureChangesSurviveBackup() = runTest {
        val service = DiaryService(InMemoryDiaryStore())
        val metric = NutrientMetric.Carbs
        service.setGoal(metric, minimum, "2099-01-01")
        service.setGoal(metric, noGoal, "2026-12-10")
        service.setGoal(metric, minimum, "2026-12-01")
        val restored = DiaryService(InMemoryDiaryStore())
        restored.importBackup(assertIs<BackupReadResult.Ok>(Backup.parse(Backup.toJson(service.exportBackup()))).data)
        assertEquals(minimum, restored.goalsOn("2026-12-09")[metric])
        assertEquals(noGoal, restored.goalsOn("2026-12-10")[metric])
        assertEquals(minimum, restored.goalsOn("2099-01-01")[metric])
    }

    @Test
    fun legacyDuplicatesDoNotStopAnEdit() = runTest {
        val store = InMemoryDiaryStore()
        val service = DiaryService(store)
        val metric = NutrientMetric.Protein
        store.putGoal(GoalChange(metric, "2026-12-01", minimum))
        store.putGoal(GoalChange(metric, "2026-12-11", minimum))
        assertEquals(1, service.exportBackup().goalHistory.size)
        service.setGoal(metric, minimum.copy(lower = 100.1), "2026-12-05")
        assertEquals(100.1, service.goalsOn("2026-12-11")[metric]?.lower)
        assertEquals(2, store.goalHistory().size)
    }

    @Test
    fun shortfallOnlyAppliesToCompletedDaysWithFoodAndALowerBound() {
        for (condition in listOf(minimum, range)) {
            val lower = requireNotNull(condition.lower)
            val below = Math.nextDown(lower)
            assertEquals(GoalStatus.Unrated, GoalAssessment.status(condition, below, true, false))
            assertEquals(GoalStatus.Unrated, GoalAssessment.status(condition, 0.0, false, true))
            assertEquals(GoalStatus.FarBelow, GoalAssessment.status(condition, 0.0, true, true))
            assertEquals(GoalStatus.Below, GoalAssessment.status(condition, below, true, true))
            assertEquals(GoalStatus.Met, GoalAssessment.status(condition, lower, true, true))
        }
        assertEquals(GoalStatus.Unrated, GoalAssessment.status(noGoal, 0.0, true, true))
        assertEquals(GoalStatus.Met, GoalAssessment.status(maximum, 0.0, true, true))
    }

    @Test
    fun statusesUseInclusiveBoundsAndUnroundedValues() {
        fun status(condition: GoalCondition?, value: Double, completed: Boolean = false, food: Boolean = true) =
            GoalAssessment.status(condition, value, food, completed)

        assertEquals(GoalStatus.Unrated, status(maximum, 95.0))
        assertEquals(GoalStatus.Met, status(maximum, 95.0, completed = true))
        assertEquals(GoalStatus.Above, status(maximum, 105.0))
        assertEquals(GoalStatus.Above, status(maximum, 119.9))
        assertEquals(GoalStatus.Met, status(minimum, 150.0))
        assertEquals(GoalStatus.Unrated, status(null, 100.0))
        assertEquals(GoalStatus.Unrated, status(noGoal, 100.0))
        assertEquals(GoalStatus.Unrated, status(maximum, 0.0, completed = true, food = false))
        assertEquals(GoalStatus.Unrated, status(minimum, Math.nextDown(100.0)))
        assertEquals(GoalStatus.Met, status(minimum, 100.0))
        assertEquals(GoalStatus.Met, status(minimum, 140.0))
        assertEquals(GoalStatus.Unrated, status(maximum, 99.0))
        assertEquals(GoalStatus.Met, status(maximum, 99.0, completed = true))
        assertEquals(GoalStatus.Met, status(maximum, 100.0))
        assertEquals(GoalStatus.Unrated, status(range, Math.nextDown(80.0)))
        assertEquals(GoalStatus.Met, status(range, 80.0))
        assertEquals(GoalStatus.Met, status(range, 100.0))
        for (condition in listOf(maximum, range)) {
            assertEquals(GoalStatus.Above, status(condition, Math.nextUp(100.0)))
            assertEquals(GoalStatus.Above, status(condition, Math.nextDown(120.0)))
            assertEquals(GoalStatus.FarAbove, status(condition, 120.0))
        }

        val decimalLimit = GoalCondition(GoalMode.Maximum, upper = 0.35)
        assertEquals(GoalStatus.Above, status(decimalLimit, Math.nextDown(0.42)))
        assertEquals(GoalStatus.FarAbove, status(decimalLimit, 0.42))
    }

    @Test
    fun backupRestoresHistoryAndRollsBackOnFailure() = runTest {
        val original = InMemoryDiaryStore()
        val destination = InMemoryDiaryStore()
        val originalService = DiaryService(original)
        val service = DiaryService(destination)
        val day = "2026-12-01"
        original.putGoal(GoalChange(NutrientMetric.Protein, day, minimum))
        original.putGoal(GoalChange(NutrientMetric.Protein, "2026-12-02", noGoal))
        original.putGoal(GoalChange(NutrientMetric.Fat, day, range))
        destination.putGoal(GoalChange(NutrientMetric.Carbs, day, maximum))
        service.setWeight(day, 70.0)

        val before = service.exportBackup(Instant.EPOCH)
        val exported = originalService.exportBackup(Instant.EPOCH)
        val json = Backup.toJson(exported)
        val parsed = assertIs<BackupReadResult.Ok>(Backup.parse(json)).data
        assertEquals(exported, parsed)
        assertEquals(3, Backup.summarize(parsed).goalChanges)
        assertEquals(before, service.exportBackup(Instant.EPOCH)) // Предпросмотр без подтверждения.

        destination.failReplaceAfterClear = IllegalStateException("Ошибка записи")
        assertFailsWith<IllegalStateException> { service.importBackup(parsed) }
        assertEquals(before, service.exportBackup(Instant.EPOCH))
        destination.failReplaceAfterClear = null
        service.importBackup(parsed)
        assertEquals(exported, service.exportBackup(Instant.EPOCH))

        val legacy = """{"formatVersion":1,"exportedAt":"1970-01-01T00:00:00Z","products":[],"recipes":[],"entries":[],"weights":[]}"""
        service.importBackup(assertIs<BackupReadResult.Ok>(Backup.parse(legacy)).data)
        assertEquals(emptyList(), destination.goalHistory())
    }

    @Test
    fun backupRejectsMalformedGoals() {
        val change = """{"metric":"kcal","date":"2024-02-29","mode":"range","lower":100,"upper":200}"""
        fun backup(history: String) =
            """{"formatVersion":2,"exportedAt":"1970-01-01T00:00:00Z","products":[],"recipes":[],"entries":[],"weights":[],"goalHistory":$history}"""

        assertIs<BackupReadResult.Ok>(Backup.parse(backup("[$change]")))
        for (invalid in listOf(
            change.replace("2024-02-29", "2025-02-29"),
            change.replace("kcal", "weight"),
            change.replace("range", "unknown"),
            change.replace("range", "none"),
            change.replace("100", "300"),
            change.replace("100", "0"),
            change.replace("200", "null"),
            change.replace("200", "1e999"),
            change.replace(""","upper":200""", ""),
            "$change,$change",
        )) {
            assertIs<BackupReadResult.Failed>(Backup.parse(backup("[$invalid]")))
        }
        assertIs<BackupReadResult.Failed>(Backup.parse(backup("null")))
    }
}
