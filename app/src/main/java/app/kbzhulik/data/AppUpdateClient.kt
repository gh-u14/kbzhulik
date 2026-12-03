package app.kbzhulik.data

import app.kbzhulik.domain.AppUpdate
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

class UpdateHttpException(val code: Int) : IOException("HTTP $code")

/** Читает `update/latest.json` и скачивает APK в cache. Дневник сюда не входит. */
class AppUpdateClient(
    private val cacheDir: File,
    private val manifestUrl: String = AppUpdate.MANIFEST_URL,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun fetchManifest(): String = withContext(io) {
        openStream(manifestUrl, "application/json") { connection ->
            val length = connection.contentLengthLong
            if (length > AppUpdate.MAX_MANIFEST_BYTES) throw IOException("Описание версии слишком большое")
            readLimited(connection, AppUpdate.MAX_MANIFEST_BYTES).toString(Charsets.UTF_8).removePrefix("\uFEFF")
        }
    }

    suspend fun downloadApk(url: String, onProgress: (Int?) -> Unit) = withContext(io) {
        if (!AppUpdate.isAllowedDownloadUrl(url)) throw IOException("Адрес APK не разрешён")
        val directory = File(cacheDir, "updates").apply { mkdirs() }
        val part = File(directory, PART_NAME)
        val target = File(directory, APK_NAME)
        if (part.exists() && !part.delete()) throw IOException("Не удалось очистить временный файл")
        try {
            openStream(url, "application/vnd.android.package-archive, application/octet-stream, */*") { connection ->
                val length = connection.contentLengthLong
                if (length > AppUpdate.MAX_APK_BYTES) throw IOException("APK слишком большой")
                connection.inputStream.use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        var readTotal = 0L
                        var lastPercent = -1
                        onProgress(if (length > 0) 0 else null)
                        while (true) {
                            coroutineContext.ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            readTotal += count
                            if (readTotal > AppUpdate.MAX_APK_BYTES) throw IOException("APK слишком большой")
                            output.write(buffer, 0, count)
                            if (length > 0) {
                                val percent = ((readTotal * 100) / length).toInt().coerceIn(0, 100)
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    onProgress(percent)
                                }
                            }
                        }
                    }
                }
            }
            if (!isZip(part)) throw IOException("Файл не APK")
            if (target.exists() && !target.delete()) throw IOException("Не удалось заменить APK")
            if (!part.renameTo(target)) throw IOException("Не удалось сохранить APK")
        } catch (error: Exception) {
            part.delete()
            throw error
        }
    }

    fun downloadedApk(): File? = apkFile().takeIf { it.isFile && it.length() > 2L }

    suspend fun deleteDownload() = withContext(io) {
        apkFile().delete()
        File(File(cacheDir, "updates"), PART_NAME).delete()
    }

    private fun apkFile(): File = File(File(cacheDir, "updates"), APK_NAME)

    private fun <T> openStream(startUrl: String, accept: String, block: (HttpURLConnection) -> T): T {
        var url = startUrl
        repeat(MAX_REDIRECTS) {
            if (!AppUpdate.isAllowedDownloadUrl(url)) throw IOException("Адрес не разрешён")
            val connection = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", accept)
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

    private fun isZip(file: File): Boolean {
        if (file.length() < 2L) return false
        file.inputStream().use { input ->
            val magic = ByteArray(2)
            return input.read(magic) == 2 && magic[0] == 0x50.toByte() && magic[1] == 0x4B.toByte()
        }
    }

    private companion object {
        const val APK_NAME = "kbzhulik-update.apk"
        const val PART_NAME = "kbzhulik-update.apk.part"
        const val USER_AGENT = "Kbzhulik"
        const val MAX_REDIRECTS = 5
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
        const val BUFFER_SIZE = 64 * 1024
    }
}
