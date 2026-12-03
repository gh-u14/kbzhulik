package app.kbzhulik.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * JSON резервной копии для системного листа отправки.
 * Пишется в `cache/backups/`, не в `cache/updates/` и не в «Загрузки».
 */
class BackupShare(
    private val cacheDir: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun write(name: String, text: String): File = withContext(io) {
        if (name.isEmpty() || name != File(name).name) throw IOException("Неверное имя файла")
        val directory = File(cacheDir, DIRECTORY)
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Не удалось создать каталог копии")
        val target = File(directory, name)
        val part = File(directory, "$name.part")
        if (part.exists() && !part.delete()) throw IOException("Не удалось очистить временный файл")
        try {
            part.writeText(text, Charsets.UTF_8)
            if (target.exists() && !target.delete()) throw IOException("Не удалось заменить файл копии")
            if (!part.renameTo(target)) throw IOException("Не удалось сохранить файл копии")
            target
        } catch (error: CancellationException) {
            part.delete()
            throw error
        } catch (error: Exception) {
            part.delete()
            throw error
        }
    }

    /** Лист `ACTION_SEND`. Право чтения выдаётся только на этот файл. */
    fun intent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val clip = ClipData.newRawUri(file.name, uri)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = JSON_MIME
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = clip
        }
        return Intent.createChooser(send, null).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = clip
        }
    }

    private companion object {
        const val DIRECTORY = "backups"
        const val JSON_MIME = "application/json"
    }
}
