package com.senjya.android.core.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppUpdateRepositoryTest {
    @Test
    fun `compareSemver orders versions correctly`() {
        assertTrue(compareSemver("0.2.0", "0.1.9") > 0)
        assertTrue(compareSemver("1.0.0", "0.99.99") > 0)
        assertEquals(0, compareSemver("v1.2.3", "1.2.3"))
        assertTrue(compareSemver("1.2.3-rc.1", "1.2.3") < 0)
    }

    @Test
    fun `isNewerAppVersion ignores equal older and blank versions`() {
        assertTrue(isNewerAppVersion("0.1.4", "0.1.3"))
        assertTrue(isNewerAppVersion("v0.2.0", "0.1.4"))
        assertFalse(isNewerAppVersion("0.1.4", "0.1.4"))
        assertFalse(isNewerAppVersion("v0.1.4", "0.1.4"))
        assertFalse(isNewerAppVersion("0.1.3", "0.1.4"))
        assertFalse(isNewerAppVersion("", "0.1.4"))
        assertFalse(isNewerAppVersion("0.1.4", ""))
    }

    @Test
    fun `parseLatestReleaseUpdate selects matching variant and abi`() {
        val json =
            """
            {
              "tag_name": "v0.2.0",
              "draft": false,
              "prerelease": false,
              "body": "Notes",
              "html_url": "https://github.com/syfq91/senjya-android/releases/tag/v0.2.0",
              "assets": [
                {
                  "name": "senjya-mobile-0.2.0-arm64-v8a.apk",
                  "browser_download_url": "https://github.com/syfq91/senjya-android/releases/download/v0.2.0/senjya-mobile-0.2.0-arm64-v8a.apk",
                  "size": 1234
                },
                {
                  "name": "senjya-mobile-0.2.0-universal.apk",
                  "browser_download_url": "https://github.com/syfq91/senjya-android/releases/download/v0.2.0/senjya-mobile-0.2.0-universal.apk",
                  "size": 2345
                },
                {
                  "name": "senjya-tv-0.2.0-universal.apk",
                  "browser_download_url": "https://github.com/syfq91/senjya-android/releases/download/v0.2.0/senjya-tv-0.2.0-universal.apk",
                  "size": 3456
                },
                {
                  "name": "SHA256SUMS.txt",
                  "browser_download_url": "https://github.com/syfq91/senjya-android/releases/download/v0.2.0/SHA256SUMS.txt",
                  "size": 200
                }
              ]
            }
            """.trimIndent()

        val mobile = parseLatestReleaseUpdate(json, "0.1.0", AppUpdateVariant.MOBILE, listOf("arm64-v8a"))
        assertNotNull(mobile)
        assertEquals("senjya-mobile-0.2.0-arm64-v8a.apk", mobile?.assetName)
        assertNotNull(mobile?.checksumUrl)

        val mobileFallback = parseLatestReleaseUpdate(json, "0.1.0", AppUpdateVariant.MOBILE, listOf("mips"))
        assertEquals("senjya-mobile-0.2.0-universal.apk", mobileFallback?.assetName)

        val tv = parseLatestReleaseUpdate(json, "0.1.0", AppUpdateVariant.TV, listOf("arm64-v8a"))
        assertEquals("senjya-tv-0.2.0-universal.apk", tv?.assetName)

        assertNull(parseLatestReleaseUpdate(json, "0.2.0", AppUpdateVariant.MOBILE, listOf("arm64-v8a")))
    }

    @Test
    fun `checksum parser and url guards enforce security checks`() {
        val hash = "a".repeat(64)
        val sums = "$hash  senjya-mobile-0.2.0-arm64-v8a.apk\n"
        assertEquals(hash, parseSha256ForAsset(sums, "senjya-mobile-0.2.0-arm64-v8a.apk"))
        assertNull(parseSha256ForAsset(sums, "other.apk"))

        assertTrue(GitHubAppUpdateRepository.isAllowedUpdateUrl("https://github.com/syfq91/senjya-android/releases/download/v0.2.0/a.apk"))
        assertFalse(GitHubAppUpdateRepository.isAllowedUpdateUrl("http://github.com/a.apk"))
        assertFalse(GitHubAppUpdateRepository.isAllowedUpdateUrl("https://evil.example/a.apk"))
        assertEquals("app.apk", GitHubAppUpdateRepository.sanitizeApkFileName("../app.apk"))
    }

    @Test
    fun `downloadUpdate fails closed when the checksum is missing or not allowed`() =
        runTest {
            val repo = GitHubAppUpdateRepository(OkHttpClient(), ioDispatcher = Dispatchers.IO)
            val dir = File(System.getProperty("java.io.tmpdir"), "senjya-update-test-${System.nanoTime()}")
            try {
                val info =
                    AppUpdateInfo(
                        versionName = "0.2.0",
                        releaseNotes = null,
                        assetName = "senjya-mobile-0.2.0-arm64-v8a.apk",
                        downloadUrl =
                            "https://github.com/syfq91/senjya-android/releases/download/v0.2.0/" +
                                "senjya-mobile-0.2.0-arm64-v8a.apk",
                        sizeBytes = 0L,
                        checksumUrl = null,
                        htmlUrl = null,
                    )
                assertTrue(repo.downloadUpdate(info, dir).isFailure)

                val disallowedChecksum = info.copy(checksumUrl = "https://evil.example/SHA256SUMS.txt")
                assertTrue(repo.downloadUpdate(disallowedChecksum, dir).isFailure)
                assertFalse(File(dir, "senjya-mobile-0.2.0-arm64-v8a.apk").exists())
            } finally {
                dir.deleteRecursively()
            }
        }
}
