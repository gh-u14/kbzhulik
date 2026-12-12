package app.kbzhulik.data

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import app.kbzhulik.domain.ApkIdentity
import app.kbzhulik.domain.AppUpdate
import app.kbzhulik.domain.RemoteRelease
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

class InvalidUpdateException : IOException()

class UpdateHttpException(val code: Int) : IOException("HTTP $code")

/** Читает `update/latest.json` и скачивает APK в cache. Дневник сюда не входит. */
class AppUpdateClient(
    private val context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val cacheDir = context.cacheDir

    suspend fun fetchManifest(): String = withContext(io) {
        openStream(AppUpdate.MANIFEST_URL, "application/json") { connection ->
            val length = connection.contentLengthLong
            if (length > AppUpdate.MAX_MANIFEST_BYTES) throw IOException("Описание версии слишком большое")
            readLimited(connection, AppUpdate.MAX_MANIFEST_BYTES).toString(Charsets.UTF_8).removePrefix("\uFEFF")
        }
    }

    suspend fun downloadApk(release: RemoteRelease, onProgress: (Int?) -> Unit) = withContext(io) {
        if (release.apkUrl != AppUpdate.APK_URL) throw IOException("Адрес APK не разрешён")
        val directory = File(cacheDir, "updates").apply { mkdirs() }
        val part = File(directory, PART_NAME)
        val target = File(directory, APK_NAME)
        if (part.exists() && !part.delete()) throw IOException("Не удалось очистить временный файл")
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            openStream(release.apkUrl, "application/vnd.android.package-archive, application/octet-stream, */*") { connection ->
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
                            digest.update(buffer, 0, count)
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
            if (!AppUpdate.matchesDigest(release, digest.digest()) || !verifyApk(part, release)) {
                throw InvalidUpdateException()
            }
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

    private fun <T> openStream(url: String, accept: String, block: (HttpURLConnection) -> T): T {
        val connection = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", accept)
        }
        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) throw UpdateHttpException(code)
            return block(connection)
        } finally {
            connection.disconnect()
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

    @Suppress("DEPRECATION")
    private fun verifyApk(file: File, release: RemoteRelease): Boolean {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
            else PackageManager.GET_SIGNATURES
        val candidate = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: return false
        val installed = pm.getPackageInfo(context.packageName, flags)
        return AppUpdate.matchesRelease(release, installed.identity(), candidate.identity())
    }

    @Suppress("DEPRECATION")
    private fun PackageInfo.identity(): ApkIdentity {
        val certificates = if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures
        return ApkIdentity(
            packageName, PackageInfoCompat.getLongVersionCode(this), versionName,
            certificates.orEmpty().map { it.toCharsString() }.toSet(),
        )
    }

    private companion object {
        const val APK_NAME = "kbzhulik-update.apk"
        const val PART_NAME = "pending.apk"
        const val USER_AGENT = "Kbzhulik"
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
        const val BUFFER_SIZE = 64 * 1024
    }
}
