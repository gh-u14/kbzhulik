package app.kbzhulik.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AppUpdateTest {
    private val apkUrl = "https://raw.githubusercontent.com/gh-u14/kbzhulik/main/kbzhulik-latest.apk"

    @Test
    fun `описание версии читает номер и адрес apk`() {
        val parsed = AppUpdate.parse(
            """{"versionCode":8,"versionName":"1.7.0","apkUrl":"$apkUrl","note":"лишнее"}""",
        )
        assertEquals(ManifestRead.Ok(RemoteRelease(8, "1.7.0", apkUrl, null)), parsed)
    }

    @Test
    fun `повреждённое описание отклоняется`() {
        assertIs<ManifestRead.Invalid>(AppUpdate.parse("не json"))
        assertIs<ManifestRead.Invalid>(AppUpdate.parse("""{"versionName":"1.7.0","apkUrl":"$apkUrl"}"""))
        assertIs<ManifestRead.Invalid>(AppUpdate.parse("""{"versionCode":"8","versionName":"1.7.0","apkUrl":"$apkUrl"}"""))
        assertIs<ManifestRead.Invalid>(AppUpdate.parse("""{"versionCode":0,"versionName":"1.7.0","apkUrl":"$apkUrl"}"""))
        assertIs<ManifestRead.Invalid>(AppUpdate.parse("""{"versionCode":8.5,"versionName":"1.7.0","apkUrl":"$apkUrl"}"""))
        assertIs<ManifestRead.Invalid>(AppUpdate.parse("""{"versionCode":8,"versionName":" ","apkUrl":"$apkUrl"}"""))
        assertIs<ManifestRead.Invalid>(
            AppUpdate.parse("""{"versionCode":8,"versionName":"1.7.0","apkUrl":"http://github.com/a.apk"}"""),
        )
    }

    @Test
    fun `принимается только точный адрес APK проекта`() {
        for (url in listOf(
            apkUrl.replace("gh-u14", "other"),
            apkUrl.replace("/main/", "/test/"),
            apkUrl.replace("https:", "http:"),
            "$apkUrl?other",
            AppUpdate.MANIFEST_URL,
        )) {
            assertIs<ManifestRead.Invalid>(AppUpdate.parse(
                """{"versionCode":8,"versionName":"1.7.0","apkUrl":"$url"}""",
            ))
        }
    }

    private val installed = ApkIdentity("app.kbzhulik", 7, "1.6.0", setOf("release"))
    private val candidate = installed.copy(versionCode = 8, versionName = "1.7.0")
    private val expected = RemoteRelease(8, "1.7.0", apkUrl, null)

    @Test
    fun `только свой пакет и ожидаемая новая версия`() {
        assertTrue(AppUpdate.matchesRelease(expected, installed, candidate))
        assertFalse(AppUpdate.matchesRelease(expected, installed, candidate.copy(packageName = "other")))
        assertFalse(AppUpdate.matchesRelease(expected, installed, candidate.copy(versionCode = 9)))
        assertFalse(AppUpdate.matchesRelease(expected, installed, candidate.copy(versionName = null)))
        assertFalse(AppUpdate.matchesRelease(expected, candidate, candidate))
        assertFalse(AppUpdate.matchesRelease(expected, installed.copy(versionCode = 9), candidate))
    }

    @Test
    fun `чужая дополнительная или отсутствующая подпись останавливает установку`() {
        for (signers in listOf(emptySet(), setOf("debug"), setOf("release", "other"))) {
            assertFalse(AppUpdate.matchesRelease(expected, installed, candidate.copy(signers = signers)))
        }
        assertFalse(AppUpdate.matchesRelease(
            expected, installed.copy(signers = emptySet()), candidate.copy(signers = emptySet()),
        ))
    }

    @Test
    fun `обновление есть только при большем versionCode`() {
        val release = RemoteRelease(8, "1.7.0", apkUrl, null)
        assertEquals(UpdateDecision.Available(release), AppUpdate.decide(7, release))
        assertEquals(UpdateDecision.UpToDate, AppUpdate.decide(8, release))
        assertEquals(UpdateDecision.UpToDate, AppUpdate.decide(9, release))
    }

    @Test
    fun newReleasesRequireFullSha256() {
        for (field in listOf("", ""","sha256":null""", ""","sha256":123""",
            ""","sha256":"${"a".repeat(63)}"""", ""","sha256":"${"z".repeat(64)}"""")) {
            assertIs<ManifestRead.Invalid>(AppUpdate.parse(
                """{"versionCode":106,"versionName":"3.25.0","apkUrl":"$apkUrl"$field}""",
            ))
        }
    }

    @Test
    fun onlyExactBytesMatchPublishedDigest() {
        val hash = "BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD"
        val parsed = AppUpdate.parse(
            """{"versionCode":106,"versionName":"3.25.0","apkUrl":"$apkUrl","sha256":"$hash"}""",
        )
        val release = assertIs<ManifestRead.Ok>(parsed).release
        fun digest(text: String) = java.security.MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
        assertTrue(AppUpdate.matchesDigest(release, digest("abc")))
        assertFalse(AppUpdate.matchesDigest(release, digest("abd")))
        assertFalse(AppUpdate.matchesDigest(expected, digest("abc")))
    }
}
