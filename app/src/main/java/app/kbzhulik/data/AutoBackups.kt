package app.kbzhulik.data

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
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
import java.util.concurrent.TimeUnit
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
)

internal enum class ScheduleAction { KEEP, CANCEL, REPLACE }

internal fun AutoBackupState.scheduleAction(pendingMillis: Long?): ScheduleAction = when {
    !enabled -> ScheduleAction.CANCEL
    pendingMillis == TimeUnit.DAYS.toMillis(days.toLong()) -> ScheduleAction.KEEP
    else -> ScheduleAction.REPLACE
}

private const val JOB_ID = 517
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
        ),
    )
    val state = current.asStateFlow()

    private fun save(s: AutoBackupState) {
        prefs.edit().putBoolean("enabled", s.enabled).putString("folder", s.folder)
            .putInt("days", s.days).putInt("limit", s.limit).putLong("last", s.last)
            .putString("issue", s.issue?.name).apply()
        current.value = s
    }

    private fun schedule(s: AutoBackupState) {
        when (s.scheduleAction(scheduler.getPendingJob(JOB_ID)?.intervalMillis)) {
            ScheduleAction.KEEP -> return
            ScheduleAction.CANCEL -> return scheduler.cancel(JOB_ID)
            ScheduleAction.REPLACE -> Unit
        }
        val interval = TimeUnit.DAYS.toMillis(s.days.toLong())
        val job = JobInfo.Builder(JOB_ID, ComponentName(context, BackupJob::class.java))
            .setPersisted(true).setPeriodic(interval, interval / 10).build()
        check(scheduler.schedule(job) == JobScheduler.RESULT_SUCCESS)
    }

    fun configure(enabled: Boolean? = null, folder: Uri? = null, days: Int? = null, limit: Int? = null) {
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
                val next = old.copy(
                    enabled = enabled ?: old.enabled, folder = folder?.toString() ?: old.folder,
                    days = days ?: old.days, limit = limit ?: old.limit,
                    issue = old.issue?.takeUnless { it == BackupIssue.SCHEDULE },
                    last = if (folder != null && folder.toString() != old.folder) 0 else old.last,
                )
                try {
                    schedule(next)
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

    fun runNow() = scope.launch { runScheduled() }

    suspend fun runScheduled() = lock.withLock {
        val s = current.value
        if (s.enabled) write(s)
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

class BackupJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var active: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        active = scope.launch {
            withContext(Dispatchers.IO) { appContainer.autoBackups.runScheduled() }
            jobFinished(params, false)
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
