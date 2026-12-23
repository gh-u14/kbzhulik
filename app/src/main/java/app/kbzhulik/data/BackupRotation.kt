package app.kbzhulik.data

import app.kbzhulik.domain.Backup
import app.kbzhulik.domain.BackupReadResult
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal data class OwnedBackup(val uri: String, val name: String, val digest: String)

internal interface BackupFolder {
    suspend fun create(text: String): String
    fun name(uri: String): String?
    suspend fun read(uri: String): String?
    fun delete(uri: String): Boolean
}

internal class InvalidBackup : IOException()

private fun digest(text: String) =
    java.util.Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(text.toByteArray()))

// Реестр упорядочен от новых к старым. Не ищем кандидатов по маске в самой папке.
internal suspend fun BackupFolder.rotate(
    text: String,
    previous: List<OwnedBackup>,
    limit: Int,
    verified: (List<OwnedBackup>) -> Unit,
): List<OwnedBackup> {
    require(limit > 0)
    if (text.toByteArray().size > Backup.MAX_FILE_BYTES || Backup.parse(text) !is BackupReadResult.Ok) {
        throw InvalidBackup()
    }
    val uri = create(text)
    if (read(uri) != text) throw IOException()
    val fresh = OwnedBackup(uri, name(uri) ?: throw IOException(), digest(text))
    val all = listOf(fresh) + previous.filterNot { it.uri == uri }
    verified(all)
    val retained = mutableListOf(fresh)
    for (old in all.drop(1)) {
        currentCoroutineContext().ensureActive()
        if (name(old.uri) != old.name) continue
        if (retained.size < limit) {
            retained += old
        } else if (read(old.uri)?.let(::digest) == old.digest) {
            currentCoroutineContext().ensureActive()
            if (!delete(old.uri)) throw IOException()
        }
    }
    return retained
}
