package com.personal.standby.security

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.net.URL
import java.security.MessageDigest

enum class MediaUriKind {
    REMOTE_HTTPS,
    LOCAL_CONTENT,
    UNSAFE
}

/**
 * Centralized trust-boundary guard for untrusted URIs and outbound HTTPS requests.
 * Enforces HTTPS-only, SSRF IP/CIDR filtering, validated redirect hops, bounded byte reads,
 * and image-bomb dimension limits.
 */
object SafeNetworkGuard {

    const val MAX_ALBUM_ART_BYTES = 2 * 1024 * 1024 // 2 MB
    const val MAX_WEATHER_JSON_BYTES = 64 * 1024    // 64 KB
    const val MAX_APK_BYTES = 20 * 1024 * 1024      // 20 MB cap for signed release APK
    const val MAX_IMAGE_SOURCE_DIM = 8192

    val APK_ALLOWED_HOSTS: Set<String> = setOf(
        "github.com",
        "release-assets.githubusercontent.com",
        "objects.githubusercontent.com"
    )

    /**
     * Classifies a URI string coming from third-party MediaMetadata.
     * Only https:// (default/443 port, no userinfo), content://, and android.resource:// are permitted.
     */
    fun classifyMediaUri(uriString: String?): MediaUriKind {
        if (uriString.isNullOrBlank()) return MediaUriKind.UNSAFE
        val trimmed = uriString.trim()
        if (trimmed.length > 2048) return MediaUriKind.UNSAFE

        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return MediaUriKind.UNSAFE
        val scheme = parsed.scheme?.lowercase() ?: return MediaUriKind.UNSAFE
        return when (scheme) {
            "https" -> {
                if (isValidHttpsUri(parsed)) MediaUriKind.REMOTE_HTTPS else MediaUriKind.UNSAFE
            }
            "content", "android.resource" -> {
                if (!parsed.authority.isNullOrBlank()) MediaUriKind.LOCAL_CONTENT else MediaUriKind.UNSAFE
            }
            else -> MediaUriKind.UNSAFE
        }
    }

    internal fun isValidHttpsUri(uri: URI): Boolean {
        if (uri.scheme?.lowercase() != "https") return false
        val host = uri.host?.trim()?.lowercase()
        if (host.isNullOrBlank()) return false
        if (!uri.userInfo.isNullOrEmpty()) return false
        // Restrict to standard HTTPS port to prevent arbitrary internal port scanning
        if (uri.port != -1 && uri.port != 443) return false
        if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local")) return false
        return true
    }

    /**
     * Returns true if the address is loopback, private/RFC1918, CGNAT, link-local/metadata,
     * multicast, IPv6 ULA (fc00::/7), or reserved/unspecified.
     */
    fun isDisallowedAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress ||
            address.isLoopbackAddress ||
            address.isLinkLocalAddress ||
            address.isSiteLocalAddress ||
            address.isMulticastAddress
        ) {
            return true
        }

        val bytes = address.address
        return when (address) {
            is Inet4Address -> isDisallowedIpv4(bytes)
            is Inet6Address -> isDisallowedIpv6(bytes)
            else -> true
        }
    }

    private fun isDisallowedIpv4(b: ByteArray): Boolean {
        if (b.size != 4) return true
        val o0 = b[0].toInt() and 0xFF
        val o1 = b[1].toInt() and 0xFF
        val o2 = b[2].toInt() and 0xFF

        return when {
            o0 == 0 -> true                                // 0.0.0.0/8 (this-network)
            o0 == 10 -> true                               // 10.0.0.0/8 (RFC1918)
            o0 == 100 && (o1 in 64..127) -> true           // 100.64.0.0/10 (CGNAT)
            o0 == 127 -> true                              // 127.0.0.0/8 (loopback)
            o0 == 169 && o1 == 254 -> true                 // 169.254.0.0/16 (link-local / metadata)
            o0 == 172 && (o1 in 16..31) -> true            // 172.16.0.0/12 (RFC1918)
            o0 == 192 && o1 == 0 && o2 == 0 -> true        // 192.0.0.0/24 (IETF protocol assignments)
            o0 == 192 && o1 == 0 && o2 == 2 -> true        // 192.0.2.0/24 (TEST-NET-1)
            o0 == 192 && o1 == 168 -> true                 // 192.168.0.0/16 (RFC1918)
            o0 == 198 && (o1 == 18 || o1 == 19) -> true    // 198.18.0.0/15 (benchmarking)
            o0 >= 224 -> true                              // 224.0.0.0/4 multicast + 240.0.0.0/4 reserved
            else -> false
        }
    }

    private fun isDisallowedIpv6(b: ByteArray): Boolean {
        if (b.size != 16) return true
        val b0 = b[0].toInt() and 0xFF
        val b1 = b[1].toInt() and 0xFF

        // Unique Local Addresses fc00::/7 (not flagged by Java's isSiteLocalAddress)
        if ((b0 and 0xFE) == 0xFC) return true
        // Link-local fe80::/10
        if (b0 == 0xFE && (b1 and 0xC0) == 0x80) return true
        // Deprecated site-local fec0::/10
        if (b0 == 0xFE && (b1 and 0xC0) == 0xC0) return true
        // Multicast ff00::/8
        if (b0 == 0xFF) return true

        // IPv4-mapped IPv6 (::ffff:a.b.c.d) -> check underlying IPv4
        val isIpv4Mapped = (0 until 10).all { b[it].toInt() == 0 } &&
            (b[10].toInt() and 0xFF) == 0xFF &&
            (b[11].toInt() and 0xFF) == 0xFF
        if (isIpv4Mapped) {
            return isDisallowedIpv4(byteArrayOf(b[12], b[13], b[14], b[15]))
        }

        // Unspecified :: or loopback ::1
        val allZeroPrefix = (0 until 15).all { b[it].toInt() == 0 }
        if (allZeroPrefix && (b[15].toInt() == 0 || b[15].toInt() == 1)) return true

        return false
    }

    /**
     * Resolves host and validates that every returned address is publicly routable.
     */
    fun isHostPubliclyRoutable(
        host: String,
        resolver: (String) -> Array<InetAddress> = { InetAddress.getAllByName(it) }
    ): Boolean {
        val addresses = runCatching { resolver(host) }.getOrNull() ?: return false
        if (addresses.isEmpty()) return false
        return addresses.none { isDisallowedAddress(it) }
    }

    /**
     * Reads up to [maxBytes] from [input]. Returns null immediately if stream exceeds [maxBytes].
     */
    fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray? {
        if (maxBytes <= 0) return null
        val out = ByteArrayOutputStream(minOf(maxBytes, 16 * 1024))
        val chunk = ByteArray(8192)
        var total = 0
        while (true) {
            val n = input.read(chunk)
            if (n < 0) break
            total += n
            if (total > maxBytes) return null
            out.write(chunk, 0, n)
        }
        return out.toByteArray()
    }

    /**
     * Fetches bytes over HTTPS with SSRF IP validation, manual HTTPS-only redirect validation,
     * optional host allowlisting, and strict response size limits.
     */
    fun fetchSafeHttpsBytes(
        urlString: String,
        maxBytes: Int,
        connectTimeoutMs: Int = 5000,
        readTimeoutMs: Int = 5000,
        userAgent: String = "LumeAndroid/2.1",
        maxRedirects: Int = 2,
        allowedHosts: Set<String>? = null,
        resolver: (String) -> Array<InetAddress> = { InetAddress.getAllByName(it) }
    ): ByteArray? {
        var currentUri = runCatching { URI(urlString.trim()) }.getOrNull() ?: return null
        var hops = 0

        while (hops <= maxRedirects) {
            if (!isValidHttpsUri(currentUri)) return null
            val host = currentUri.host?.lowercase() ?: return null
            if (allowedHosts != null && host !in allowedHosts) return null
            if (!isHostPubliclyRoutable(host, resolver)) return null

            val conn = runCatching {
                (URL(currentUri.toString()).openConnection() as HttpURLConnection).apply {
                    connectTimeout = connectTimeoutMs
                    readTimeout = readTimeoutMs
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", userAgent)
                }
            }.getOrNull() ?: return null

            try {
                val code = conn.responseCode
                if (code in setOf(301, 302, 303, 307, 308)) {
                    if (hops >= maxRedirects) return null
                    val location = conn.getHeaderField("Location")?.takeIf { it.isNotBlank() } ?: return null
                    currentUri = runCatching { currentUri.resolve(location) }.getOrNull() ?: return null
                    hops++
                    continue
                }
                if (code !in 200..299) return null

                val contentLen = conn.contentLengthLong
                if (contentLen > maxBytes.toLong()) return null

                return conn.inputStream.use { readBoundedBytes(it, maxBytes) }
            } catch (_: Exception) {
                return null
            } finally {
                conn.disconnect()
            }
        }
        return null
    }

    /**
     * Fetches a single HTTPS redirect Location header (301/302/303/307/308) with SSRF IP checks
     * and host allowlisting, without downloading any response body.
     */
    fun fetchRedirectLocation(
        urlString: String,
        connectTimeoutMs: Int = 5000,
        readTimeoutMs: Int = 5000,
        userAgent: String = "LumeAndroid/2.6",
        allowedHosts: Set<String>,
        resolver: (String) -> Array<InetAddress> = { InetAddress.getAllByName(it) }
    ): String? {
        val uri = try {
            URI(urlString.trim())
        } catch (_: Exception) {
            return null
        }
        if (!isValidHttpsUri(uri)) return null
        val host = uri.host?.lowercase() ?: return null
        if (host !in allowedHosts) return null
        if (!isHostPubliclyRoutable(host, resolver)) return null

        val conn = try {
            (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", userAgent)
            }
        } catch (_: Exception) {
            return null
        }

        return try {
            val code = conn.responseCode
            if (code in setOf(301, 302, 303, 307, 308)) {
                conn.getHeaderField("Location")?.trim()?.takeIf { it.isNotEmpty() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Streams a remote HTTPS file directly to [destination] while enforcing SSRF IP checks,
     * manual HTTPS-only redirect validation, host allowlisting, and [maxBytes] cap.
     * Computes and returns the lowercase SHA-256 hex digest on success, or null on any failure.
     */
    fun downloadSafeHttpsFile(
        urlString: String,
        destination: File,
        maxBytes: Int,
        connectTimeoutMs: Int = 10_000,
        readTimeoutMs: Int = 30_000,
        userAgent: String = "LumeAndroid/Updater",
        maxRedirects: Int = 3,
        allowedHosts: Set<String>,
        resolver: (String) -> Array<InetAddress> = { InetAddress.getAllByName(it) },
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): String? {
        if (maxBytes <= 0) return null
        var currentUri = try {
            URI(urlString.trim())
        } catch (_: Exception) {
            return null
        }
        var hops = 0

        while (hops <= maxRedirects) {
            if (!isValidHttpsUri(currentUri)) return null
            val host = currentUri.host?.lowercase() ?: return null
            if (host !in allowedHosts) return null
            if (!isHostPubliclyRoutable(host, resolver)) return null

            val conn = try {
                (URL(currentUri.toString()).openConnection() as HttpURLConnection).apply {
                    connectTimeout = connectTimeoutMs
                    readTimeout = readTimeoutMs
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", userAgent)
                }
            } catch (_: Exception) {
                return null
            }

            try {
                val code = conn.responseCode
                if (code in setOf(301, 302, 303, 307, 308)) {
                    if (hops >= maxRedirects) return null
                    val location = conn.getHeaderField("Location")?.takeIf { it.isNotBlank() } ?: return null
                    currentUri = try {
                        currentUri.resolve(location)
                    } catch (_: Exception) {
                        return null
                    }
                    hops++
                    continue
                }
                if (code !in 200..299) return null

                val contentLen = conn.contentLengthLong
                if (contentLen > maxBytes.toLong()) return null

                val digest = MessageDigest.getInstance("SHA-256")
                val chunk = ByteArray(16 * 1024)
                var total = 0L
                var lastReportMs = 0L

                destination.parentFile?.mkdirs()
                conn.inputStream.use { input ->
                    FileOutputStream(destination).use { output ->
                        while (true) {
                            val n = input.read(chunk)
                            if (n < 0) break
                            total += n
                            if (total > maxBytes.toLong()) {
                                return null
                            }
                            digest.update(chunk, 0, n)
                            output.write(chunk, 0, n)
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 80L || (contentLen > 0L && total >= contentLen)) {
                                lastReportMs = now
                                onProgress(total, contentLen)
                            }
                        }
                        output.flush()
                    }
                }
                if (total <= 0L) return null
                onProgress(total, if (contentLen > 0L) contentLen else total)
                return digest.digest().joinToString("") { "%02x".format(it) }
            } catch (_: Exception) {
                return null
            } finally {
                conn.disconnect()
            }
        }
        return null
    }

    /**
     * Verifies a downloaded APK begins with a standard ZIP local file header (`PK\x03\x04`).
     */
    fun hasApkZipMagic(file: File): Boolean {
        if (!file.isFile || file.length() < 4L) return false
        return try {
            val header = ByteArray(4)
            file.inputStream().use { input ->
                val read = input.read(header)
                read == 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Safely decodes an image byte array with dimension bounds check and downsampling to [maxDim].
     */
    fun decodeBoundedBitmap(bytes: ByteArray, maxDim: Int = 320): Bitmap? {
        if (bytes.isEmpty()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0 || w > MAX_IMAGE_SOURCE_DIM || h > MAX_IMAGE_SOURCE_DIM) {
                return null
            }
            var sample = 1
            while (w / sample > maxDim * 2 || h / sample > maxDim * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        }.getOrNull()
    }
}
