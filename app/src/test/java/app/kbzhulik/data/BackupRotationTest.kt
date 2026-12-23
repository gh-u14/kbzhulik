package app.kbzhulik.data

import app.kbzhulik.domain.Backup
import app.kbzhulik.domain.BackupReadResult
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.InMemoryDiaryStore
import java.io.IOException
import java.time.ZonedDateTime
import kotlin.test.*
import kotlinx.coroutines.test.runTest

class BackupRotationTest {
    private val service = DiaryService(InMemoryDiaryStore())
    private var registry = emptyList<OwnedBackup>()
    private val files = mutableMapOf("manual" to "copy", "kbzhulik-auto-other.json" to "foreign")
    private var failure: Exception? = null
    private var truncate = false
    private var serial = 0
    private val folder = object : BackupFolder {
        override suspend fun create(text: String): String {
            failure?.let { throw it }
            val key = (++serial).toString()
            files[key] = if (truncate) text.dropLast(1) else text
            return key
        }

        override fun name(uri: String) = files[uri]?.let { uri }
        override suspend fun read(uri: String) = files[uri]
        override fun delete(uri: String) = files.remove(uri) != null
    }

    private suspend fun save(limit: Int = 1) {
        registry = folder.rotate(Backup.toJson(service.exportBackup()), registry, limit) { registry = it }
    }

    private fun at(value: String) = ZonedDateTime.parse(value).toInstant().toEpochMilli()
    private val daily = AutoBackupState(enabled = true)

    @Test fun dailyAndDisable() {
        val now = ZonedDateTime.parse("2026-12-23T20:00+05:00")
        assertEquals(7, daily.limit)
        val tomorrow = daily.nextTime(now)
        assertEquals(at("2026-12-24T03:00+05:00"), tomorrow)
        assertEquals(at("2026-12-23T20:15+05:00"), daily.copy(nextAt = tomorrow, minute = 1215).nextTime(now))
        assertEquals(0L, daily.copy(enabled = false).nextTime(now))
    }

    @Test fun delayedRunKeepsCalendarAndSkipsMissedDates() {
        val now = ZonedDateTime.parse("2026-12-23T20:00+05:00")
        val plan = daily.copy(days = 3)
        val target = plan.nextTime(now)
        assertEquals(at("2026-12-26T03:00+05:00"), target)
        assertEquals(at("2027-01-01T03:00+05:00"), plan.copy(nextAt = target).nextTime(now.plusDays(6), true))
        assertEquals(at("2026-12-30T03:00+05:00"), daily.copy(days = 7).nextTime(now))
    }

    @Test fun daylightSavingGapAndReturnToSelectedHour() {
        val now = ZonedDateTime.parse("2026-03-29T01:00+01:00[Europe/Berlin]")
        val plan = daily.copy(minute = 150)
        val target = plan.nextTime(now)
        assertEquals(at("2026-03-29T03:30+02:00"), target)
        assertEquals(at("2026-03-30T02:30+02:00"), plan.copy(nextAt = target).nextTime(now.plusHours(2), true))
    }

    @Test fun timeZoneChangeUsesLocalTime() {
        val plan = daily.copy(nextAt = at("2026-12-24T03:00+05:00"))
        assertEquals(at("2026-12-24T03:00-05:00"), plan.nextTime(ZonedDateTime.parse("2026-12-23T12:00-05:00")))
    }

    @Test fun restore() = runTest {
        service.setWeight("2026-12-01", 72.5)
        save()
        val restored = DiaryService(InMemoryDiaryStore())
        restored.importBackup(assertIs<BackupReadResult.Ok>(Backup.parse(files.getValue("1"))).data)
        assertEquals(service.exportBackup().weights, restored.exportBackup().weights)
    }

    @Test fun onlyRegisteredUnchangedFilesAreDeleted() = runTest {
        repeat(8) { save(7) }
        assertFalse("1" in files)
        files["2"] = "replacement"
        save(3)
        assertEquals(setOf("manual", "kbzhulik-auto-other.json", "2", "7", "8", "9"), files.keys)
        assertEquals("replacement", files["2"])
    }

    @Test fun noSpaceOrRevokedAccess() = runTest {
        save()
        val before = files.toMap()
        failure = IOException("ENOSPC")
        assertFailsWith<IOException> { save() }
        failure = SecurityException()
        assertFailsWith<SecurityException> { save() }
        assertEquals(before, files)
    }

    @Test fun failedVerificationSkipsCleanup() = runTest {
        save()
        truncate = true
        assertFailsWith<IOException> { save() }
        assertEquals("1", registry.single().uri)
        assertTrue("1" in files)
    }

    @Test fun missingDocumentDoesNotCountTowardsLimit() = runTest {
        repeat(3) { save(3) }
        files.remove("3")
        save(3)
        assertEquals(listOf("4", "2", "1"), registry.map { it.uri })
    }
}
