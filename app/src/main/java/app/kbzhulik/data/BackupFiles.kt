package app.kbzhulik.data

import android.content.ContentResolver
import android.net.Uri
import app.kbzhulik.domain.Backup
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface FileReadResult {
    data class Text(val value: String) : FileReadResult
    data object TooLarge : FileReadResult
}

/** Чтение и запись резервной копии через документ, выбранный пользователем (Storage Access Framework). */
class BackupFiles(private val resolver: ContentResolver, private val io: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.IO) {
    suspend fun write(uri: Uri, text: String) = withContext(io) {
        val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("Не удалось открыть файл для записи")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    /** Читает не больше [Backup.MAX_FILE_BYTES]; файл больше лимита не загружается в память целиком. */
    suspend fun read(uri: Uri): FileReadResult = withContext(io) {
        val stream = resolver.openInputStream(uri) ?: throw IOException("Не удалось открыть файл")
        stream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                output.write(buffer, 0, count)
                if (output.size() > Backup.MAX_FILE_BYTES) return@withContext FileReadResult.TooLarge
            }
            FileReadResult.Text(String(output.toByteArray(), Charsets.UTF_8).removePrefix("\uFEFF"))
        }
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}
