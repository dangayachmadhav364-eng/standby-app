package com.personal.standby.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.personal.standby.security.SafeNetworkGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

sealed interface ApkDownloadResult {
    data class Ready(val apkFile: File, val sha256Hex: String) : ApkDownloadResult
    data class Error(val message: String) : ApkDownloadResult
}

/**
 * Downloads a signed Lume release APK from GitHub Releases through [SafeNetworkGuard],
 * verifies ZIP/APK magic bytes and optional GitHub SHA-256 digest, and launches Android's
 * native package installer via a strictly scoped [FileProvider] (`cacheDir/updates/`).
 */
object ApkUpdateInstaller {

    private const val UPDATES_SUBDIR = "updates"
    private val SAFE_TAG_REGEX = Regex("[^A-Za-z0-9._-]")

    fun canInstallPackages(context: Context): Boolean {
        return try {
            context.packageManager.canRequestPackageInstalls()
        } catch (_: Exception) {
            false
        }
    }

    fun openInstallPermissionSettings(context: Context): Boolean {
        return try {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun updatesDir(context: Context): File {
        return File(context.cacheDir, UPDATES_SUBDIR).apply { mkdirs() }
    }

    fun cachedApkFile(context: Context, tagName: String): File {
        val safeTag = tagName.trim().replace(SAFE_TAG_REGEX, "_").ifEmpty { "latest" }
        return File(updatesDir(context), "Lume-$safeTag.apk")
    }

    suspend fun downloadReleaseApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): ApkDownloadResult = withContext(Dispatchers.IO) {
        val url = release.apkDownloadUrl
        if (url.isNullOrBlank() || !ReleaseUpdateChecker.isAllowedReleaseUrl(url)) {
            return@withContext ApkDownloadResult.Error("No verified APK download URL found")
        }

        val dir = updatesDir(context)
        val targetFile = cachedApkFile(context, release.tagName)
        val tempFile = File(dir, "${targetFile.name}.part")

        // Clean up older downloaded APKs so cache stays lean
        dir.listFiles()?.forEach { f ->
            if (f != targetFile && f.isFile) {
                try {
                    f.delete()
                } catch (_: Exception) {
                    // Best-effort cleanup
                }
            }
        }
        if (targetFile.exists()) {
            try {
                targetFile.delete()
            } catch (_: Exception) {
                // Best-effort cleanup
            }
        }

        val actualSha256 = SafeNetworkGuard.downloadSafeHttpsFile(
            urlString = url,
            destination = tempFile,
            maxBytes = SafeNetworkGuard.MAX_APK_BYTES,
            connectTimeoutMs = 12_000,
            readTimeoutMs = 30_000,
            userAgent = "LumeAndroid/Updater",
            maxRedirects = 3,
            allowedHosts = SafeNetworkGuard.APK_ALLOWED_HOSTS,
            onProgress = onProgress
        )

        if (actualSha256 == null || !tempFile.isFile || tempFile.length() <= 0L) {
            try { tempFile.delete() } catch (_: Exception) {}
            return@withContext ApkDownloadResult.Error("Download failed · check connection and try again")
        }

        if (!SafeNetworkGuard.hasApkZipMagic(tempFile)) {
            try { tempFile.delete() } catch (_: Exception) {}
            return@withContext ApkDownloadResult.Error("Downloaded file is not a valid APK")
        }

        val expected = release.expectedSha256?.lowercase()
        if (expected != null && !actualSha256.equals(expected, ignoreCase = true)) {
            try { tempFile.delete() } catch (_: Exception) {}
            return@withContext ApkDownloadResult.Error("SHA-256 checksum mismatch · download discarded")
        }

        val renamed = try {
            tempFile.renameTo(targetFile)
        } catch (_: Exception) {
            false
        }
        val finalFile = if (renamed && targetFile.isFile) {
            targetFile
        } else {
            try {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
                targetFile
            } catch (_: Exception) {
                try { tempFile.delete() } catch (_: Exception) {}
                return@withContext ApkDownloadResult.Error("Could not save update file")
            }
        }

        ApkDownloadResult.Ready(finalFile, actualSha256)
    }

    fun launchPackageInstaller(context: Context, apkFile: File): Boolean {
        val dir = try { updatesDir(context).canonicalPath } catch (_: Exception) { return false }
        val fileCanonical = try { apkFile.canonicalPath } catch (_: Exception) { return false }
        if (!apkFile.isFile || !fileCanonical.startsWith("$dir${File.separator}")) {
            return false
        }
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
