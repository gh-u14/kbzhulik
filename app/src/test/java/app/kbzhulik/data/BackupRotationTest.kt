package app.kbzhulik.data

import app.kbzhulik.domain.Backup
import app.kbzhulik.domain.BackupReadResult
import app.kbzhulik.domain.DiaryService
import app.kbzhulik.domain.InMemoryDiaryStore
import java.io.IOException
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

    @Test fun restartChangeAndDisable() {
        val daily = AutoBackupState(enabled = true)
        val interval = 86_400_000L
        assertEquals(7, daily.limit)
        assertEquals(ScheduleAction.KEEP, daily.scheduleAction(interval))
        assertEquals(ScheduleAction.REPLACE, daily.scheduleAction(null))
        assertEquals(ScheduleAction.REPLACE, daily.copy(days = 7).scheduleAction(interval))
        assertEquals(ScheduleAction.CANCEL, daily.copy(enabled = false).scheduleAction(interval))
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
