package com.personal.standby.data

import com.personal.standby.BuildConfig
import com.personal.standby.security.SafeNetworkGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URI

data class ReleaseInfo(
    val tagName: String,
    val title: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val notesPreview: String,
    val isUpdateAvailable: Boolean,
    val expectedSha256: String? = null
)

/**
 * Checks public GitHub Releases via SafeNetworkGuard:
 * 1. Primary: GitHub REST API (pinned to api.github.com, HTTPS-only, maxRedirects = 0)
 * 2. Fallback: github.com/<owner>/<repo>/releases/latest redirect Location header
 *    (bypasses GitHub's 60 req/hr unauthenticated API limit on shared carrier CGNAT / VPN IPs)
 */
object ReleaseUpdateChecker {

    private const val REPO_OWNER = "dangayachmadhav364-eng"
    private const val REPO_NAME = "standby-app"
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    private const val LATEST_RELEASE_WEB =
        "https://github.com/$REPO_OWNER/$REPO_NAME/releases/latest"
    private const val ALLOWED_RELEASE_PREFIX =
        "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
    private const val MAX_RELEASE_JSON_BYTES = 128 * 1024
    private val SHA256_DIGEST_REGEX = Regex("^sha256:([0-9a-f]{64})$", RegexOption.IGNORE_CASE)

    @Volatile
    private var cachedResult: ReleaseInfo? = null

    suspend fun checkLatestRelease(
        currentVersion: String = BuildConfig.VERSION_NAME,
        forceRefresh: Boolean = false
    ): ReleaseInfo? = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            cachedResult?.let { return@withContext it }
        }
        val raw = SafeNetworkGuard.fetchSafeHttpsBytes(
            urlString = LATEST_RELEASE_API,
            maxBytes = MAX_RELEASE_JSON_BYTES,
            connectTimeoutMs = 8_000,
            readTimeoutMs = 8_000,
            userAgent = "LumeAndroid/$currentVersion",
            maxRedirects = 0,
            allowedHosts = setOf("api.github.com")
        )?.toString(Charsets.UTF_8)

        val apiResult = if (!raw.isNullOrBlank()) {
            parseLatestReleaseJson(raw, currentVersion)
        } else {
            null
        }
        if (apiResult != null) {
            cachedResult = apiResult
            return@withContext apiResult
        }

        // Fallback when api.github.com is rate-limited (HTTP 403 on shared carrier/VPN IP)
        val location = SafeNetworkGuard.fetchRedirectLocation(
            urlString = LATEST_RELEASE_WEB,
            connectTimeoutMs = 8_000,
            readTimeoutMs = 8_000,
            userAgent = "LumeAndroid/$currentVersion",
            allowedHosts = setOf("github.com")
        )
        parseRedirectReleaseLocation(location, currentVersion)?.also { cachedResult = it }
    }

    internal fun parseRedirectReleaseLocation(locationUrl: String?, currentVersion: String): ReleaseInfo? {
        if (locationUrl.isNullOrBlank()) return null
        val trimmed = locationUrl.trim()
        val tagPrefix = "$ALLOWED_RELEASE_PREFIX/tag/"
        if (!trimmed.startsWith(tagPrefix) || !isAllowedReleaseUrl(trimmed)) return null

        val tag = trimmed.removePrefix(tagPrefix)
            .substringBefore("?")
            .substringBefore("#")
            .substringBefore("/")
            .trim()
        if (tag.isEmpty() || parseSemver(tag) == null) return null

        val apkUrl = "$ALLOWED_RELEASE_PREFIX/download/$tag/Lume-$tag.apk"
        return ReleaseInfo(
            tagName = tag,
            title = "Lume $tag",
            releasePageUrl = trimmed,
            apkDownloadUrl = apkUrl,
            notesPreview = "Tap Download & Install to update directly from GitHub Releases",
            isUpdateAvailable = isNewerVersion(tag, currentVersion),
            expectedSha256 = null
        )
    }

    internal fun parseLatestReleaseJson(rawJson: String, currentVersion: String): ReleaseInfo? {
        if (rawJson.isBlank()) return null
        return runCatching {
            val root = JSONObject(rawJson)
            val tag = root.optString("tag_name", "").trim()
            if (tag.isEmpty()) return null

            val htmlUrl = root.optString("html_url", "").trim()
            if (!isAllowedReleaseUrl(htmlUrl)) return null

            val title = root.optString("name", tag).trim().ifEmpty { tag }
            val body = root.optString("body", "").trim()
            val preview = body.lineSequence()
                .map { it.trim().trimStart('#', '*', '-', ' ') }
                .filter { it.isNotEmpty() }
                .take(2)
                .joinToString(" · ")
                .take(140)

            var apkUrl: String? = null
            var expectedSha256: String? = null
            val assets = root.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "").trim()
                    if (name.endsWith(".apk", ignoreCase = true) && isAllowedReleaseUrl(url)) {
                        apkUrl = url
                        val digestRaw = asset.optString("digest", "").trim()
                        expectedSha256 = parseSha256Digest(digestRaw)
                        break
                    }
                }
            }

            ReleaseInfo(
                tagName = tag,
                title = title,
                releasePageUrl = htmlUrl,
                apkDownloadUrl = apkUrl,
                notesPreview = preview,
                isUpdateAvailable = isNewerVersion(tag, currentVersion),
                expectedSha256 = expectedSha256
            )
        }.getOrNull()
    }

    internal fun parseSha256Digest(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return SHA256_DIGEST_REGEX.matchEntire(raw.trim())?.groupValues?.get(1)?.lowercase()
    }

    internal fun isAllowedReleaseUrl(url: String): Boolean {
        if (!url.startsWith(ALLOWED_RELEASE_PREFIX)) return false
        val parsed = runCatching { URI(url) }.getOrNull() ?: return false
        return parsed.scheme.equals("https", ignoreCase = true) &&
            parsed.host.equals("github.com", ignoreCase = true) &&
            parsed.userInfo == null
    }

    internal fun parseSemver(version: String): List<Int>? {
        val cleaned = version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        if (cleaned.isEmpty()) return null
        val parts = cleaned.split(".")
        if (parts.isEmpty() || parts.size > 4) return null
        val nums = parts.map { it.toIntOrNull() ?: return null }
        return List(3) { idx -> nums.getOrElse(idx) { 0 } }
    }

    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remote = parseSemver(remoteTag) ?: return false
        val current = parseSemver(currentVersion) ?: return false
        for (i in 0..2) {
            if (remote[i] != current[i]) return remote[i] > current[i]
        }
        return false
    }
}
