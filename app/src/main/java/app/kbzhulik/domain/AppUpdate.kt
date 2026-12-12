package app.kbzhulik.domain

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** Описание версии, которое лежит в `update/latest.json` на GitHub. */
data class RemoteRelease(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String?,
)

sealed interface ManifestRead {
    data class Ok(val release: RemoteRelease) : ManifestRead
    data object Invalid : ManifestRead
}

sealed interface UpdateDecision {
    data object UpToDate : UpdateDecision
    data class Available(val release: RemoteRelease) : UpdateDecision
}

object AppUpdate {
    const val MANIFEST_URL = "https://raw.githubusercontent.com/gh-u14/kbzhulik/main/update/latest.json"
    const val APK_URL = "https://raw.githubusercontent.com/gh-u14/kbzhulik/main/kbzhulik-latest.apk"
    const val MAX_MANIFEST_BYTES = 16 * 1024
    const val MAX_APK_BYTES = 80L * 1024 * 1024

    fun parse(text: String): ManifestRead {
        val root = try {
            Json.parseToJsonElement(text)
        } catch (_: SerializationException) {
            return ManifestRead.Invalid
        }
        if (root !is JsonObject) return ManifestRead.Invalid
        val versionCode = intField(root["versionCode"]) ?: return ManifestRead.Invalid
        val versionName = stringField(root["versionName"]) ?: return ManifestRead.Invalid
        if (versionName.length > 40 || versionName.any { it.isISOControl() }) return ManifestRead.Invalid
        val apkUrl = stringField(root["apkUrl"]) ?: return ManifestRead.Invalid
        if (apkUrl != APK_URL) return ManifestRead.Invalid
        // Старый манифест может оставаться в кеше GitHub после публикации.
        val hash = root["sha256"]
        val sha256 = when {
            hash == null && versionCode < 106 -> null
            hash is JsonPrimitive && hash.isString && hash.content.matches(Regex("[0-9a-fA-F]{64}")) ->
                hash.content.lowercase()
            else -> return ManifestRead.Invalid
        }
        return ManifestRead.Ok(RemoteRelease(versionCode, versionName, apkUrl, sha256))
    }

    /** Новее только строго больший `versionCode`. Имя версии для решения не используется. */
    fun decide(currentVersionCode: Int, release: RemoteRelease): UpdateDecision =
        if (release.versionCode > currentVersionCode) UpdateDecision.Available(release) else UpdateDecision.UpToDate

    fun matchesDigest(release: RemoteRelease, digest: ByteArray): Boolean =
        digest.size == 32 && digest.toHexString() == release.sha256

    fun matchesRelease(
        release: RemoteRelease,
        installed: ApkIdentity,
        candidate: ApkIdentity,
    ): Boolean = candidate.packageName == installed.packageName &&
        candidate.versionCode > installed.versionCode &&
        candidate.versionCode == release.versionCode.toLong() &&
        candidate.versionName == release.versionName &&
        installed.signers.isNotEmpty() && candidate.signers == installed.signers

    private fun intField(element: JsonElement?): Int? {
        val primitive = element as? JsonPrimitive ?: return null
        if (primitive.isString) return null
        val content = primitive.content
        if (content.any { it == '.' || it == 'e' || it == 'E' }) return null
        return primitive.intOrNull?.takeIf { it > 0 }
    }

    private fun stringField(element: JsonElement?): String? {
        val primitive = element as? JsonPrimitive ?: return null
        if (!primitive.isString) return null
        return primitive.content.trim().takeIf { it.isNotEmpty() }
    }
}

data class ApkIdentity(
    val packageName: String,
    val versionCode: Long,
    val versionName: String?,
    val signers: Set<String>,
)
