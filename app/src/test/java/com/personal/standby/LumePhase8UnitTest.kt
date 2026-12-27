package com.personal.standby

import com.personal.standby.data.ReleaseUpdateChecker
import com.personal.standby.security.SafeNetworkGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LumePhase8UnitTest {

    @Test
    fun parseLatestReleaseJsonExtractsValidSha256Digest() {
        val digestHex = "75d930d25bae599ac8ea383112d1fd65ac6da2b382435f9184064f02792a8a73"
        val json = """
            {
              "tag_name": "v2.9.0",
              "name": "Lume v2.9.0",
              "html_url": "https://github.com/dangayachmadhav364-eng/standby-app/releases/tag/v2.9.0",
              "body": "Phase 7 release",
              "assets": [
                {
                  "name": "Lume-v2.9.0.apk",
                  "browser_download_url": "https://github.com/dangayachmadhav364-eng/standby-app/releases/download/v2.9.0/Lume-v2.9.0.apk",
                  "digest": "sha256:$digestHex"
                }
              ]
            }
        """.trimIndent()

        val parsed = ReleaseUpdateChecker.parseLatestReleaseJson(json, "2.8.0")
        assertNotNull(parsed)
        assertTrue(parsed!!.isUpdateAvailable)
        assertEquals(digestHex, parsed.expectedSha256)
    }

    @Test
    fun parseSha256DigestRejectsMalformedValues() {
        assertNull(ReleaseUpdateChecker.parseSha256Digest(null))
        assertNull(ReleaseUpdateChecker.parseSha256Digest(""))
        assertNull(ReleaseUpdateChecker.parseSha256Digest("md5:abcdef"))
        assertNull(ReleaseUpdateChecker.parseSha256Digest("sha256:tooshort"))
        assertNull(ReleaseUpdateChecker.parseSha256Digest("sha256:" + "z".repeat(64)))

        val upper = "A".repeat(64)
        assertEquals(upper.lowercase(), ReleaseUpdateChecker.parseSha256Digest("sha256:$upper"))
    }

    @Test
    fun apkAllowedHostsContainsExactGitHubReleaseHostsOnly() {
        assertTrue("github.com" in SafeNetworkGuard.APK_ALLOWED_HOSTS)
        assertTrue("release-assets.githubusercontent.com" in SafeNetworkGuard.APK_ALLOWED_HOSTS)
        assertTrue("objects.githubusercontent.com" in SafeNetworkGuard.APK_ALLOWED_HOSTS)
        assertFalse("evil.githubusercontent.com" in SafeNetworkGuard.APK_ALLOWED_HOSTS)
        assertFalse("github.com.evil.example" in SafeNetworkGuard.APK_ALLOWED_HOSTS)
    }

    @Test
    fun hasApkZipMagicDetectsValidZipHeaderAndRejectsHtmlOrShortFiles() {
        val validFile = File.createTempFile("lume-valid-", ".apk")
        val htmlFile = File.createTempFile("lume-html-", ".apk")
        val tinyFile = File.createTempFile("lume-tiny-", ".apk")
        try {
            validFile.writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00))
            htmlFile.writeText("<html>error</html>")
            tinyFile.writeBytes(byteArrayOf(0x50, 0x4B))

            assertTrue(SafeNetworkGuard.hasApkZipMagic(validFile))
            assertFalse(SafeNetworkGuard.hasApkZipMagic(htmlFile))
            assertFalse(SafeNetworkGuard.hasApkZipMagic(tinyFile))
        } finally {
            validFile.delete()
            htmlFile.delete()
            tinyFile.delete()
        }
    }
}
