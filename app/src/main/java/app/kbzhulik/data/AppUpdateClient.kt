package app.kbzhulik.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import app.kbzhulik.domain.AppUpdate
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

class UpdateHttpException(val code: Int) : IOException("HTTP $code")

/**
 * Читает `update/latest.json` и скачивает APK через системный [DownloadManager].
 * Приложение само установщик не открывает: у файла нет `REQUEST_INSTALL_PACKAGES`,
 * иначе Google Защита помечает сборку как небезопасную. Ставит уведомление «Загрузки».
 */
class AppUpdateClient(
    context: Context,
    private val manifestUrl: String = AppUpdate.MANIFEST_URL,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val appContext = context.applicationContext
    private val downloads = appContext.getSystemService(DownloadManager::class.java)

    suspend fun fetchManifest(): String = withContext(io) {
        openStream(manifestUrl, "application/json") { connection ->
            val length = connection.contentLengthLong
            if (length > AppUpdate.MAX_MANIFEST_BYTES) throw IOException("Описание версии слишком большое")
            readLimited(connection, AppUpdate.MAX_MANIFEST_BYTES).toString(Charsets.UTF_8).removePrefix("\uFEFF")
        }
    }

    suspend fun downloadApk(url: String, versionName: String, onProgress: (Int?) -> Unit) = withContext(io) {
        val finalUrl = resolveFinalUrl(url)
        val request = DownloadManager.Request(Uri.parse(finalUrl))
            .setMimeType(APK_MIME)
            .setTitle("КБЖУлик $versionName")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "kbzhulik-$versionName.apk")
            .addRequestHeader("User-Agent", USER_AGENT)
        val id = downloads.enqueue(request)
        try {
            waitForDownload(id, onProgress)
        } catch (error: Exception) {
            downloads.remove(id)
            throw error
        }
    }

    private suspend fun waitForDownload(id: Long, onProgress: (Int?) -> Unit) {
        while (true) {
            coroutineContext.ensureActive()
            val row = query(id) ?: throw IOException("Не удалось скачать обновление")
            when (row.status) {
                DownloadManager.STATUS_SUCCESSFUL -> {
                    if (!isZip(row.localUri)) throw IOException("Файл не APK")
                    onProgress(100)
                    return
                }
                DownloadManager.STATUS_FAILED -> throw IOException("Не удалось скачать обновление")
                else -> {
                    if (row.total > AppUpdate.MAX_APK_BYTES || row.got > AppUpdate.MAX_APK_BYTES) {
                        throw IOException("APK слишком большой")
                    }
                    val percent = if (row.total > 0) ((row.got * 100) / row.total).toInt().coerceIn(0, 99) else null
                    onProgress(percent)
                    delay(POLL_MS)
                }
            }
        }
    }

    private fun query(id: Long): DownloadRow? {
        downloads.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
            if (!cursor.moveToFirst()) return null
            val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val got = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val local = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
            return DownloadRow(status, got, total, local)
        }
    }

    private fun isZip(localUri: String?): Boolean {
        if (localUri.isNullOrEmpty()) return false
        val uri = Uri.parse(localUri)
        val stream = when (uri.scheme) {
            "file" -> java.io.File(uri.path ?: return false).inputStream()
            else -> appContext.contentResolver.openInputStream(uri) ?: return false
        }
        stream.use { input ->
            val magic = ByteArray(2)
            return input.read(magic) == 2 && magic[0] == 0x50.toByte() && magic[1] == 0x4B.toByte()
        }
    }

    /** Финальный адрес после редиректов. Каждый хост проверяется, тело APK не читается. */
    private fun resolveFinalUrl(startUrl: String): String {
        var url = startUrl
        repeat(MAX_REDIRECTS) {
            if (!AppUpdate.isAllowedDownloadUrl(url)) throw IOException("Адрес APK не разрешён")
            val connection = openConnection(url, APK_ACCEPT)
            try {
                val code = connection.responseCode
                if (code in 300..399) {
                    url = nextUrl(url, connection)
                    return@repeat
                }
                if (code != HttpURLConnection.HTTP_OK) throw UpdateHttpException(code)
                val length = connection.contentLengthLong
                if (length > AppUpdate.MAX_APK_BYTES) throw IOException("APK слишком большой")
                return url
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("Слишком много редиректов")
    }

    private fun <T> openStream(startUrl: String, accept: String, block: (HttpURLConnection) -> T): T {
        var url = startUrl
        repeat(MAX_REDIRECTS) {
            if (!AppUpdate.isAllowedDownloadUrl(url)) throw IOException("Адрес не разрешён")
            val connection = openConnection(url, accept)
            try {
                val code = connection.responseCode
                if (code in 300..399) {
                    url = nextUrl(url, connection)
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

    private fun openConnection(url: String, accept: String): HttpURLConnection =
        (URI(url).toURL().openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", accept)
        }

    private fun nextUrl(current: String, connection: HttpURLConnection): String {
        val location = connection.getHeaderField("Location")?.trim().orEmpty()
        if (location.isEmpty()) throw IOException("Нет адреса редиректа")
        return try {
            URI(current).resolve(location).toString()
        } catch (_: IllegalArgumentException) {
            throw IOException("Некорректный редирект")
        }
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

    private data class DownloadRow(val status: Int, val got: Long, val total: Long, val localUri: String?)

    private companion object {
        const val APK_MIME = "application/vnd.android.package-archive"
        const val APK_ACCEPT = "application/vnd.android.package-archive, application/octet-stream, */*"
        const val USER_AGENT = "Kbzhulik"
        const val MAX_REDIRECTS = 5
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
        const val BUFFER_SIZE = 64 * 1024
        const val POLL_MS = 250L
    }
}
