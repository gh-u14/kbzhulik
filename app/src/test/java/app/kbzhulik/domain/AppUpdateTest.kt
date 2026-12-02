package app.kbzhulik.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AppUpdateTest {
    private val apkUrl = "https://github.com/gh-u14/kbzhulik/releases/download/v1.7.0/kbzhulik-native-debug-1.7.0.apk"

    @Test
    fun `описание версии читает номер и адрес apk`() {
        val parsed = AppUpdate.parse(
            """{"versionCode":8,"versionName":"1.7.0","apkUrl":"$apkUrl","note":"лишнее"}""",
        )
        assertEquals(ManifestRead.Ok(RemoteRelease(8, "1.7.0", apkUrl)), parsed)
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
    fun `скачивать можно только https-адрес github`() {
        assertTrue(AppUpdate.isAllowedDownloadUrl(AppUpdate.MANIFEST_URL))
        assertTrue(AppUpdate.isAllowedDownloadUrl(apkUrl))
        assertTrue(AppUpdate.isAllowedDownloadUrl("https://objects.githubusercontent.com/github-production-release-asset/a"))
        assertFalse(AppUpdate.isAllowedDownloadUrl("http://github.com/gh-u14/kbzhulik/releases/download/v1.7.0/a.apk"))
        assertFalse(AppUpdate.isAllowedDownloadUrl("https://user:token@github.com/a.apk"))
        assertFalse(AppUpdate.isAllowedDownloadUrl("https://example.com/a.apk"))
        assertFalse(AppUpdate.isAllowedDownloadUrl("https://github.com.evil.com/a.apk"))
        assertFalse(AppUpdate.isAllowedDownloadUrl("https://github.com:8443/a.apk"))
    }

    @Test
    fun `обновление есть только при большем versionCode`() {
        val release = RemoteRelease(8, "1.7.0", apkUrl)
        assertEquals(UpdateDecision.Available(release), AppUpdate.decide(7, release))
        assertEquals(UpdateDecision.UpToDate, AppUpdate.decide(8, release))
        assertEquals(UpdateDecision.UpToDate, AppUpdate.decide(9, release))
    }
}
