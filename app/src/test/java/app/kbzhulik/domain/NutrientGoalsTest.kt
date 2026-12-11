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
    fun editorOpenedYesterdayCannotSaveAfterMidnight() = runTest {
        val store = InMemoryDiaryStore()
        val day = LocalDate.parse("2026-12-11")
        val service = DiaryService(store, now = { day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() })
        service.setGoal(NutrientMetric.Protein, minimum, day.toString())
        val result = assertFailsWith<DomainException> {
            service.setGoal(NutrientMetric.Protein, maximum, day.minusDays(1).toString())
        }
        assertEquals(DomainError.InvalidDate, result.error)
        assertEquals(minimum, service.goalsOn(day.toString())[NutrientMetric.Protein])
    }

    @Test
    fun statusesUseInclusiveBoundsAndUnroundedValues() {
        fun status(condition: GoalCondition?, value: Double, completed: Boolean = false, food: Boolean = true) =
            GoalAssessment.status(condition, value, food, completed)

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
