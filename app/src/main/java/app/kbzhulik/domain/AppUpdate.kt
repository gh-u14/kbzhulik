package app.kbzhulik.domain

import java.net.URI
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
        if (!isAllowedDownloadUrl(apkUrl)) return ManifestRead.Invalid
        return ManifestRead.Ok(RemoteRelease(versionCode, versionName, apkUrl))
    }

    /** Новее только строго больший `versionCode`. Имя версии для решения не используется. */
    fun decide(currentVersionCode: Int, release: RemoteRelease): UpdateDecision =
        if (release.versionCode > currentVersionCode) UpdateDecision.Available(release) else UpdateDecision.UpToDate

    /** HTTPS на хосты GitHub: страница релиза и редирект на сам файл. */
    fun isAllowedDownloadUrl(url: String): Boolean {
        if (url.length > 2_000) return false
        val uri = try {
            URI(url)
        } catch (_: IllegalArgumentException) {
            return false
        }
        if (uri.scheme != "https" || uri.rawUserInfo != null) return false
        val host = uri.host ?: return false
        if (uri.port != -1 && uri.port != 443) return false
        return isGithubHost(host)
    }

    private fun isGithubHost(host: String): Boolean {
        val normalized = host.lowercase().trimEnd('.')
        return normalized == "github.com" ||
            normalized.endsWith(".github.com") ||
            normalized == "githubusercontent.com" ||
            normalized.endsWith(".githubusercontent.com")
    }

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
