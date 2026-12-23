package app.kbzhulik.data

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.os.PersistableBundle
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import app.kbzhulik.appContainer
import app.kbzhulik.domain.Backup
import app.kbzhulik.domain.DiaryService
import java.io.FileNotFoundException
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray

internal enum class BackupIssue { ACCESS, WRITE, INVALID, CLEANUP, SCHEDULE }

internal data class AutoBackupState(
    val enabled: Boolean = false,
    val folder: String = "",
    val days: Int = 1,
    val limit: Int = 7,
    val last: Long = 0,
    val issue: BackupIssue? = null,
    val running: Boolean = false,
    val minute: Int = 3 * 60,
    val nextAt: Long = 0,
)

// Считаем календарные дни по местному времени, чтобы переход на летнее время не сдвигал час.
internal fun AutoBackupState.nextTime(now: ZonedDateTime, afterRun: Boolean = false): Long {
    if (!enabled) return 0
    val time = LocalTime.of(minute / 60, minute % 60)
    val today = now.toLocalDate()
    var date = when {
        days == 1 && !afterRun -> today
        nextAt == 0L -> today.plusDays(days.toLong())
        else -> Instant.ofEpochMilli(nextAt).atZone(now.zone).toLocalDate()
    }
    if (afterRun) date = date.plusDays(days.toLong())
    while (!date.atTime(time).atZone(now.zone).isAfter(now)) date = date.plusDays(days.toLong())
    return date.atTime(time).atZone(now.zone).toInstant().toEpochMilli()
}

// Следующее задание получает другой ID, чтобы Android не отменил ещё работающий JobService.
private const val JOB_ID = 517
private const val OTHER_ID = 518
private const val TARGET = "target"
private const val GRANT = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

internal class AutoBackups(private val context: Context, private val service: DiaryService, private val files: BackupFiles) {
    private val prefs = context.getSharedPreferences("auto_backup", Context.MODE_PRIVATE)
    private val resolver = context.contentResolver
    private val scheduler = context.getSystemService(JobScheduler::class.java)!!
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val current = MutableStateFlow(
        AutoBackupState(
            prefs.getBoolean("enabled", false), prefs.getString("folder", "")!!,
            prefs.getInt("days", 1), prefs.getInt("limit", 7), prefs.getLong("last", 0),
            prefs.getString("issue", null)?.let { BackupIssue.valueOf(it) },
            minute = prefs.getInt("minute", 180), nextAt = prefs.getLong(TARGET, 0),
        ),
    )
    val state = current.asStateFlow()

    private fun save(s: AutoBackupState) {
        prefs.edit().putBoolean("enabled", s.enabled).putString("folder", s.folder)
            .putInt("days", s.days).putInt("limit", s.limit).putLong("last", s.last)
            .putInt("minute", s.minute).putLong(TARGET, s.nextAt)
            .putString("issue", s.issue?.name).apply()
        current.value = s
    }

    private fun schedule(target: Long, runningId: Int? = null, force: Boolean = false) {
        val ids = listOf(JOB_ID, OTHER_ID)
        if (target == 0L) {
            ids.forEach { scheduler.cancel(it) }
            return
        }
        if (!force && ids.any { scheduler.getPendingJob(it)?.extras?.getLong(TARGET) == target }) return
        val id = if (runningId == JOB_ID) OTHER_ID else JOB_ID
        val job = JobInfo.Builder(id, ComponentName(context, BackupJob::class.java))
            .setPersisted(true)
            .setExtras(PersistableBundle().apply { putLong(TARGET, target) })
            .setMinimumLatency((target - System.currentTimeMillis()).coerceAtLeast(0))
            .build()
        check(scheduler.schedule(job) == JobScheduler.RESULT_SUCCESS)
        if (runningId == null) scheduler.cancel(OTHER_ID)
    }

    fun configure(
        enabled: Boolean? = null, folder: Uri? = null, days: Int? = null, limit: Int? = null,
        minute: Int? = null, clockChanged: Boolean = false,
    ): Job =
        scope.launch {
            lock.withLock {
                val old = current.value
                if (folder != null) {
                    try {
                        resolver.takePersistableUriPermission(folder, GRANT)
                    } catch (_: Exception) {
                        save(old.copy(issue = BackupIssue.ACCESS))
                        return@withLock
                    }
                }
                val updated = old.copy(
                    minute = minute ?: old.minute,
                    enabled = enabled ?: old.enabled, folder = folder?.toString() ?: old.folder,
                    days = days ?: old.days, limit = limit ?: old.limit,
                    issue = old.issue?.takeUnless { it == BackupIssue.SCHEDULE },
                    last = if (folder != null && folder.toString() != old.folder) 0 else old.last,
                )
                val now = ZonedDateTime.now()
                val target = when {
                    !updated.enabled -> 0L
                    old.days != updated.days || old.nextAt == 0L -> updated.copy(nextAt = 0).nextTime(now)
                    clockChanged || old.minute != updated.minute -> updated.nextTime(now)
                    else -> old.nextAt
                }
                val next = updated.copy(nextAt = target)
                try {
                    schedule(target, force = clockChanged)
                } catch (_: Exception) {
                    save(old.copy(issue = BackupIssue.SCHEDULE))
                    return@withLock
                }
                save(next)
                if (folder != null && old.folder.isNotEmpty() && old.folder != next.folder) {
                    runCatching { resolver.releasePersistableUriPermission(Uri.parse(old.folder), GRANT) }
                }
                if (next.enabled && (!old.enabled || folder != null)) write(next)
            }
        }

    private fun hasAccess(tree: Uri) =
        resolver.persistedUriPermissions.any { it.uri == tree && it.isReadPermission && it.isWritePermission }

    fun checkAccess() {
        scope.launch {
            lock.withLock {
                val s = current.value
                if (s.enabled && !runCatching { hasAccess(Uri.parse(s.folder)) }.getOrDefault(false)) {
                    save(s.copy(issue = BackupIssue.ACCESS))
                }
            }
        }
    }

    fun runNow() = scope.launch {
        lock.withLock { current.value.takeIf { it.enabled }?.let { write(it) } }
    }

    suspend fun runScheduled(id: Int, target: Long): Boolean = lock.withLock {
        val s = current.value
        if (!s.enabled || s.nextAt != target || target == 0L) return@withLock false
        val due = System.currentTimeMillis() >= target
        if (due) write(s)
        val next = current.value.nextTime(ZonedDateTime.now(), afterRun = due)
        try {
            schedule(next, runningId = id, force = true)
            save(current.value.copy(nextAt = next))
            false
        } catch (_: Exception) {
            save(current.value.copy(issue = BackupIssue.SCHEDULE))
            true
        }
    }

    private fun store(folder: String, items: List<OwnedBackup>) {
        val rows = JSONArray()
        items.forEach { rows.put(JSONArray().put(it.uri).put(it.name).put(it.digest)) }
        if (!prefs.edit().putString(folder, rows.toString()).commit()) throw IOException()
    }

    private suspend fun write(s: AutoBackupState) {
        current.value = s.copy(running = true)
        var verified = false
        try {
            val tree = Uri.parse(s.folder)
            if (!hasAccess(tree)) {
                throw SecurityException()
            }
            val rows = JSONArray(prefs.getString(s.folder, "[]"))
            val previous = List(rows.length()) {
                val row = rows.getJSONArray(it)
                OwnedBackup(row.getString(0), row.getString(1), row.getString(2))
            }
            val retained = Documents(tree).rotate(Backup.toJson(service.exportBackup()), previous, s.limit) {
                store(s.folder, it)
                verified = true
                save(s.copy(last = System.currentTimeMillis(), issue = null, running = true))
            }
            store(s.folder, retained)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val issue = when {
                e is SecurityException -> BackupIssue.ACCESS
                verified -> BackupIssue.CLEANUP
                e is InvalidBackup -> BackupIssue.INVALID
                e is FileNotFoundException -> BackupIssue.ACCESS
                else -> BackupIssue.WRITE
            }
            save(current.value.copy(issue = issue))
        } finally {
            current.value = current.value.copy(running = false)
        }
    }

    private inner class Documents(val tree: Uri) : BackupFolder {
        override suspend fun create(text: String): String {
            val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
            val file = DocumentsContract.createDocument(
                resolver, root, "application/json", "kbzhulik-auto-$stamp-${UUID.randomUUID()}.json",
            ) ?: throw IOException()
            try {
                files.write(file, text)
            } catch (e: Exception) {
                runCatching { DocumentsContract.deleteDocument(resolver, file) }
                throw e
            }
            return file.toString()
        }

        override fun name(uri: String): String? = try {
            val column = DocumentsContract.Document.COLUMN_DISPLAY_NAME
            val cursor = resolver.query(Uri.parse(uri), arrayOf(column), null, null, null) ?: throw IOException()
            cursor.use { if (it.moveToFirst()) it.getString(0) else null }
        } catch (_: FileNotFoundException) {
            null
        }

        override suspend fun read(uri: String) = (files.read(Uri.parse(uri)) as? FileReadResult.Text)?.value
        override fun delete(uri: String) = DocumentsContract.deleteDocument(resolver, Uri.parse(uri))
    }
}

class BackupClockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val backups = context.appContainer.autoBackups
        if (!backups.state.value.enabled) return
        val pending = goAsync()
        backups.configure(clockChanged = true).invokeOnCompletion { pending.finish() }
    }
}

class BackupJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var active: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        active = scope.launch {
            val retry = withContext(Dispatchers.IO) {
                appContainer.autoBackups.runScheduled(params.jobId, params.extras.getLong(TARGET))
            }
            jobFinished(params, retry)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        active?.cancel()
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
