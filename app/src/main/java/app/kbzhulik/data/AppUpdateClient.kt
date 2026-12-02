package app.kbzhulik.data

import app.kbzhulik.domain.AppUpdate
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UpdateHttpException(val code: Int) : IOException("HTTP $code")

/** Читает `update/latest.json`. APK приложение не скачивает: загрузку открывает браузер. */
class AppUpdateClient(
    private val manifestUrl: String = AppUpdate.MANIFEST_URL,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun fetchManifest(): String = withContext(io) {
        openStream(manifestUrl) { connection ->
            val length = connection.contentLengthLong
            if (length > AppUpdate.MAX_MANIFEST_BYTES) throw IOException("Описание версии слишком большое")
            readLimited(connection, AppUpdate.MAX_MANIFEST_BYTES).toString(Charsets.UTF_8).removePrefix("\uFEFF")
        }
    }

    private fun <T> openStream(startUrl: String, block: (HttpURLConnection) -> T): T {
        var url = startUrl
        repeat(MAX_REDIRECTS) {
            if (!AppUpdate.isAllowedDownloadUrl(url)) throw IOException("Адрес не разрешён")
            val connection = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            try {
                val code = connection.responseCode
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location")?.trim().orEmpty()
                    if (location.isEmpty()) throw IOException("Нет адреса редиректа")
                    url = try {
                        URI(url).resolve(location).toString()
                    } catch (_: IllegalArgumentException) {
                        throw IOException("Некорректный редирект")
                    }
                    return@repeat
                }
                if (code != HttpURLConnection.HTTP_OK) throw UpdateHttpException(code)
                return block(connection)
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("Слишком много редиректов")
    }

    private fun readLimited(connection: HttpURLConnection, maxBytes: Int): ByteArray {
        connection.inputStream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (output.size() + count > maxBytes) throw IOException("Описание версии слишком большое")
                output.write(buffer, 0, count)
            }
            return output.toByteArray()
        }
    }

    private companion object {
        const val USER_AGENT = "Kbzhulik"
        const val MAX_REDIRECTS = 5
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
        const val BUFFER_SIZE = 8 * 1024
    }
}
