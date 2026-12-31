package com.example.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Network speed classification inferred from real manifest TTFB telemetry.
 */
enum class SshfeNetworkTier(val labelAr: String) {
    FAST("سريع جداً (FastStart)"),
    BALANCED("متوازن (Adaptive)"),
    SLOW("مُقوّى للشبكة البطيئة")
}

/**
 * Tuned Media3 ExoPlayer buffering and preparation plan produced by SSHFE.
 */
data class SshfeFastStartPlan(
    val streamFingerprint: String,
    val networkTier: SshfeNetworkTier,
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int,
    val targetBufferBytes: Int,
    val backBufferMs: Int,
    val allowChunklessPreparation: Boolean,
    val isHttps: Boolean
)

/**
 * Parsed HLS manifest summary captured non-destructively in-flight.
 */
data class SshfeManifestInfo(
    val isMasterPlaylist: Boolean = false,
    val isVod: Boolean = false,
    val isEncrypted: Boolean = false,
    val encryptionMethod: String? = null,
    val targetDurationSec: Int? = null,
    val variantCount: Int = 0,
    val maxBandwidthBps: Int = 0,
    val maxResolution: String? = null,
    val hasDiscontinuity: Boolean = false,
    val firstChildOrSegmentUrl: String? = null,
    val isHtmlChallenge: Boolean = false
)

/**
 * Live runtime telemetry snapshot for the player info overlay.
 */
data class SshfeTelemetry(
    val active: Boolean = false,
    val streamFingerprint: String = "",
    val isHttps: Boolean = false,
    val networkTier: SshfeNetworkTier = SshfeNetworkTier.BALANCED,
    val manifestTtfbMs: Long = 0L,
    val manifestTypeLabel: String = "قيد الفحص",
    val encryptionLabel: String = "غير محدد",
    val prewarmedCount: Int = 0,
    val blockedUnsafeRequests: Int = 0,
    val sanitizedHeadersCount: Int = 0,
    val htmlChallengeDetected: Boolean = false,
    val statusLabelAr: String = "جاهز (SSHFE)"
) {
    val compactBadge: String
        get() = when {
            htmlChallengeDetected -> "SSHFE • حماية"
            isHttps && manifestTtfbMs > 0L -> "SSHFE • HTTPS ${manifestTtfbMs}ms"
            isHttps -> "SSHFE • HTTPS آمن"
            active -> "SSHFE • FastStart"
            else -> "SSHFE"
        }
}

/**
 * Smart Secure HLS FastStart Engine (SSHFE) for Media3 ExoPlayer + OkHttp.
 *
 * Capabilities:
 * 1. Security Guard: Validates HTTP/HTTPS schemes, blocks SSRF/loopback/private-network targets
 *    and redirects, strips CRLF/hop-by-hop request headers, enforces `Accept-Encoding: identity`
 *    for reliable byte-range seeking, and strictly scopes cookies to the stream host.
 * 2. Zero-Overhead FastStart Analysis: Inspects HLS manifests non-destructively via OkHttp
 *    `peekBody` on the exact request ExoPlayer already issues (safe for single-use signed tokens
 *    and rate-limited CDNs), capturing TTFB, master/media type, VOD/live, encryption, and HTML
 *    anti-bot challenge pages.
 * 3. Connection Pre-Warming: Immediately warms DNS/TCP/TLS on the first valid media segment or
 *    sub-playlist in the shared OkHttp connection pool without blocking ExoPlayer.
 * 4. Adaptive Buffering: Tracks per-host TTFB EWMA to compute RAM-aware `LoadControl` parameters
 *    with fast initial playback (`bufferForPlaybackMs` 1.2s–2.0s) and deep 1080p/2K steady-state
 *    buffers to eliminate startup lag and mid-stream rebuffering.
 */
class SmartSecureHlsFastStartEngine {

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val hostTtfbEwmaMs = ConcurrentHashMap<String, Long>()
    private val prewarmedFingerprints = ConcurrentHashMap.newKeySet<String>()
    private val _telemetry = MutableStateFlow(SshfeTelemetry())
    val telemetry: StateFlow<SshfeTelemetry> = _telemetry.asStateFlow()

    @Volatile
    private var activeHeadersProvider: (() -> Map<String, String>)? = null

    @Volatile
    private var activeOkHttpClient: OkHttpClient? = null

    @Volatile
    private var activeStreamFingerprint: String = ""

    @Volatile
    private var activePrewarmJob: Job? = null

    fun reset() {
        activeStreamFingerprint = ""
        activeHeadersProvider = null
        activePrewarmJob?.cancel()
        activePrewarmJob = null
        _telemetry.value = SshfeTelemetry()
    }

    /**
     * Attaches the shared OkHttp client and current header provider for non-blocking segment
     * pre-warming. Never creates extra unmanaged connection pools.
     */
    fun bindClient(
        client: OkHttpClient,
        streamUrl: String,
        headersProvider: () -> Map<String, String>
    ) {
        activeOkHttpClient = client
        activeHeadersProvider = headersProvider
        activeStreamFingerprint = computeFingerprint(streamUrl)
        val isHttps = streamUrl.trim().startsWith("https://", ignoreCase = true)
        val host = extractHost(streamUrl)
        val tier = classifyNetworkTier(host?.let { hostTtfbEwmaMs[it] })
        _telemetry.value = SshfeTelemetry(
            active = true,
            streamFingerprint = activeStreamFingerprint,
            isHttps = isHttps,
            networkTier = tier,
            statusLabelAr = if (isHttps) "نشط • فحص آمن HTTPS وبدء سريع" else "نشط • بدء سريع (FastStart)"
        )
    }

    /**
     * Builds a RAM-aware, TTFB-adaptive FastStart buffering plan for ExoPlayer's `LoadControl`.
     */
    fun buildFastStartPlan(
        streamUrl: String,
        isLowRamDevice: Boolean,
        disableChunklessHls: Boolean
    ): SshfeFastStartPlan {
        val fingerprint = computeFingerprint(streamUrl)
        val isHttps = streamUrl.trim().startsWith("https://", ignoreCase = true)
        val host = extractHost(streamUrl)
        val avgTtfb = host?.let { hostTtfbEwmaMs[it] }
        val tier = classifyNetworkTier(avgTtfb)

        val playbackBufferMs = when (tier) {
            SshfeNetworkTier.FAST -> if (isLowRamDevice) 1_100 else 1_200
            SshfeNetworkTier.BALANCED -> if (isLowRamDevice) 1_400 else 1_500
            SshfeNetworkTier.SLOW -> if (isLowRamDevice) 1_800 else 2_000
        }
        val rebufferMs = when (tier) {
            SshfeNetworkTier.FAST -> if (isLowRamDevice) 3_000 else 3_500
            SshfeNetworkTier.BALANCED -> if (isLowRamDevice) 3_800 else 4_500
            SshfeNetworkTier.SLOW -> if (isLowRamDevice) 4_800 else 5_500
        }
        val minBufferMs = when {
            isLowRamDevice -> 18_000
            tier == SshfeNetworkTier.SLOW -> 35_000
            else -> 30_000
        }
        val maxBufferMs = when {
            isLowRamDevice -> 32_000
            tier == SshfeNetworkTier.SLOW -> 65_000
            else -> 55_000
        }
        val targetBytes = when {
            isLowRamDevice -> 24 * 1024 * 1024
            else -> 48 * 1024 * 1024
        }
        val backBufferMs = if (isLowRamDevice) 8_000 else 12_000

        return SshfeFastStartPlan(
            streamFingerprint = fingerprint,
            networkTier = tier,
            minBufferMs = minBufferMs,
            maxBufferMs = maxBufferMs,
            bufferForPlaybackMs = playbackBufferMs,
            bufferForPlaybackAfterRebufferMs = rebufferMs,
            targetBufferBytes = targetBytes,
            backBufferMs = backBufferMs,
            allowChunklessPreparation = !disableChunklessHls,
            isHttps = isHttps
        )
    }

    /**
     * OkHttp interceptor that enforces SSHFE URL security, header hygiene, manifest TTFB tracking,
     * HTML challenge detection, and non-blocking first-segment pre-warming.
     */
    fun createInterceptor(): Interceptor = Interceptor { chain ->
        val original = chain.request()
        val rawUrl = original.url.toString()

        // 1. Validate URL safety before sending any network traffic
        if (!isSafeStreamUrl(rawUrl)) {
            updateTelemetry {
                it.copy(
                    blockedUnsafeRequests = it.blockedUnsafeRequests + 1,
                    statusLabelAr = "تم حظر طلب غير آمن تلقائياً"
                )
            }
            throw java.io.IOException("SSHFE blocked unsafe stream URL")
        }

        // 2. Sanitize outbound request headers (strip CRLF/hop-by-hop, enforce identity encoding)
        var sanitizedCount = 0
        val cleanBuilder = original.newBuilder()
        for (i in 0 until original.headers.size) {
            val name = original.headers.name(i)
            val value = original.headers.value(i)
            if (isForbiddenOutboundHeader(name) || containsUnsafeHeaderChars(name) || containsUnsafeHeaderChars(value)) {
                cleanBuilder.removeHeader(name)
                sanitizedCount++
            }
        }
        cleanBuilder.header("Accept-Encoding", "identity")
        val sanitizedRequest = cleanBuilder.build()

        if (sanitizedCount > 0) {
            updateTelemetry { it.copy(sanitizedHeadersCount = it.sanitizedHeadersCount + sanitizedCount) }
        }

        val startNs = System.nanoTime()
        val response: Response = chain.proceed(sanitizedRequest)
        val ttfbMs = TimeUnit.NANOSECONDS.toMillis((System.nanoTime() - startNs).coerceAtLeast(0L))

        // 3. Re-validate final URL after any redirects (prevents open-redirect SSRF)
        val finalUrl = response.request.url.toString()
        if (!isSafeStreamUrl(finalUrl)) {
            response.close()
            updateTelemetry {
                it.copy(
                    blockedUnsafeRequests = it.blockedUnsafeRequests + 1,
                    statusLabelAr = "تم حظر إعادة توجيه غير آمنة"
                )
            }
            throw java.io.IOException("SSHFE blocked unsafe redirect destination")
        }

        // 4. Inspect HLS manifests non-destructively (zero extra manifest requests, skip binary/range/large bodies)
        val contentType = response.header("Content-Type")?.lowercase().orEmpty()
        val contentLength = response.header("Content-Length")?.toLongOrNull() ?: -1L
        val isBinaryOrMediaChunk = contentType.startsWith("video/") ||
            contentType.startsWith("audio/") ||
            contentType.startsWith("image/") ||
            contentType.contains("octet-stream")
        val looksLikeManifest = !isBinaryOrMediaChunk &&
            response.code != 206 &&
            (contentLength < 0L || contentLength <= MAX_INSPECTABLE_CONTENT_LENGTH) &&
            isLikelyHlsManifestRequest(finalUrl, contentType)
        if (looksLikeManifest && response.isSuccessful) {
            val host = extractHost(finalUrl)
            if (host != null) {
                recordHostTtfb(host, ttfbMs)
            }
            val peekText = runCatching {
                response.peekBody(MAX_MANIFEST_PEEK_BYTES).string()
            }.getOrNull()
            if (!peekText.isNullOrBlank()) {
                val info = analyzeManifest(peekText, finalUrl)
                val tier = classifyNetworkTier(host?.let { hostTtfbEwmaMs[it] } ?: ttfbMs)
                val typeLabel = when {
                    info.isHtmlChallenge -> "HTML Challenge"
                    info.isMasterPlaylist -> "Master HLS (${info.variantCount} جودة)"
                    info.isVod -> "VOD HLS"
                    else -> "Live/Media HLS"
                }
                val encLabel = when {
                    info.isEncrypted && !info.encryptionMethod.isNullOrBlank() -> "مشفر (${info.encryptionMethod})"
                    info.isEncrypted -> "مشفر"
                    else -> "مباشر (غير مشفر)"
                }
                updateTelemetry {
                    it.copy(
                        active = true,
                        isHttps = finalUrl.startsWith("https://", ignoreCase = true),
                        networkTier = tier,
                        manifestTtfbMs = if (it.manifestTtfbMs == 0L) ttfbMs else (it.manifestTtfbMs + ttfbMs) / 2L,
                        manifestTypeLabel = typeLabel,
                        encryptionLabel = encLabel,
                        htmlChallengeDetected = info.isHtmlChallenge,
                        statusLabelAr = when {
                            info.isHtmlChallenge -> "تم رصد صفحة حماية HTML — جاري التبديل الذكي"
                            info.isMasterPlaylist -> "نشط • تحليل Master HLS فوري (${ttfbMs}ms)"
                            else -> "نشط • تشغيل سريع HLS (${ttfbMs}ms)"
                        }
                    )
                }
                if (!info.isHtmlChallenge && !info.firstChildOrSegmentUrl.isNullOrBlank()) {
                    schedulePrewarm(info.firstChildOrSegmentUrl, finalUrl)
                }
            }
        }

        response
    }

    private fun recordHostTtfb(host: String, ttfbMs: Long) {
        val clamped = ttfbMs.coerceIn(1L, 15_000L)
        hostTtfbEwmaMs.compute(host) { _, prev ->
            if (prev == null) clamped else ((prev * 3L) + clamped) / 4L
        }
    }

    private fun schedulePrewarm(targetUrl: String, manifestUrl: String) {
        if (activePrewarmJob?.isActive == true) return
        val client = activeOkHttpClient ?: return
        val normalized = runCatching { resolveUrlSafely(manifestUrl, targetUrl) }.getOrNull() ?: return
        if (!isSafeStreamUrl(normalized)) return

        val key = computeFingerprint(normalized)
        if (!prewarmedFingerprints.add(key)) return
        // Keep the prewarm set bounded to prevent memory creep across long sessions
        if (prewarmedFingerprints.size > MAX_PREWARMED_CACHE) {
            prewarmedFingerprints.clear()
            prewarmedFingerprints.add(key)
        }

        val headersSnapshot = sanitizeHeaders(activeHeadersProvider?.invoke().orEmpty())
        activePrewarmJob = engineScope.launch {
            runCatching {
                val reqBuilder = Request.Builder()
                    .url(normalized)
                    .get()
                    .header("Range", "bytes=0-16383")
                    .header("Accept-Encoding", "identity")
                headersSnapshot.forEach { (k, v) ->
                    if (!k.equals("Range", ignoreCase = true) && !k.equals("Accept-Encoding", ignoreCase = true)) {
                        reqBuilder.header(k, v)
                    }
                }
                val warmClient = client.newBuilder()
                    .connectTimeout(3, TimeUnit.SECONDS)
                    .readTimeout(3, TimeUnit.SECONDS)
                    .build()
                warmClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (resp.isSuccessful) {
                        updateTelemetry { it.copy(prewarmedCount = it.prewarmedCount + 1) }
                    }
                }
            }
        }
    }

    private fun updateTelemetry(transform: (SshfeTelemetry) -> SshfeTelemetry) {
        val current = _telemetry.value
        val next = transform(current)
        if (next != current) {
            _telemetry.value = next
        }
    }

    companion object {
        private const val MAX_MANIFEST_PEEK_BYTES = 32L * 1024L
        private const val MAX_INSPECTABLE_CONTENT_LENGTH = 256L * 1024L
        private const val MAX_PREWARMED_CACHE = 64

        private val FORBIDDEN_OUTBOUND_HEADERS = setOf(
            "host", "connection", "keep-alive", "proxy-authenticate",
            "proxy-authorization", "te", "trailers", "transfer-encoding", "upgrade",
            "content-length"
        )

        private val BANDWIDTH_REGEX = Regex("""BANDWIDTH=(\d+)""", RegexOption.IGNORE_CASE)
        private val RESOLUTION_REGEX = Regex("""RESOLUTION=(\d+x\d+)""", RegexOption.IGNORE_CASE)
        private val ENCRYPTION_METHOD_REGEX = Regex("""METHOD=([A-Z0-9-]+)""", RegexOption.IGNORE_CASE)

        fun classifyNetworkTier(ttfbMs: Long?): SshfeNetworkTier {
            if (ttfbMs == null || ttfbMs <= 0L) return SshfeNetworkTier.BALANCED
            return when {
                ttfbMs <= 450L -> SshfeNetworkTier.FAST
                ttfbMs <= 1_400L -> SshfeNetworkTier.BALANCED
                else -> SshfeNetworkTier.SLOW
            }
        }

        /**
         * Strictly validates that a stream or redirect URL uses HTTP/HTTPS and does not target
         * loopback, link-local, unspecified, or private RFC 1918 / IPv6 unique-local addresses.
         */
        fun isSafeStreamUrl(rawUrl: String): Boolean {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty() || containsUnsafeHeaderChars(trimmed)) return false
            val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
            val scheme = uri.scheme?.lowercase() ?: return false
            if (scheme != "http" && scheme != "https") return false
            val host = uri.host?.lowercase()?.trim('[', ']')?.takeIf { it.isNotBlank() } ?: return false

            if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local") ||
                host == "metadata.google.internal"
            ) {
                return false
            }

            // Reject literal IP addresses pointing to private/loopback/link-local ranges
            if (isLiteralIpAddress(host)) {
                return !isPrivateOrLocalLiteralIp(host)
            }
            return true
        }

        private fun isLiteralIpAddress(host: String): Boolean {
            if (host.contains(':')) return true
            return host.all { it.isDigit() || it == '.' }
        }

        private fun isPrivateOrLocalLiteralIp(host: String): Boolean {
            return runCatching {
                val addr = InetAddress.getByName(host)
                if (addr.isAnyLocalAddress || addr.isLoopbackAddress || addr.isLinkLocalAddress ||
                    addr.isSiteLocalAddress || addr.isMulticastAddress
                ) {
                    return@runCatching true
                }
                when (addr) {
                    is Inet4Address -> {
                        val b = addr.address
                        val first = b[0].toInt() and 0xFF
                        val second = b[1].toInt() and 0xFF
                        // 0.0.0.0/8, 100.64.0.0/10 (CGNAT), 169.254.0.0/16
                        first == 0 || (first == 100 && second in 64..127) || (first == 169 && second == 254)
                    }
                    is Inet6Address -> {
                        val first = addr.address[0].toInt() and 0xFF
                        // Unique local address fc00::/7
                        (first and 0xFE) == 0xFC
                    }
                    else -> false
                }
            }.getOrDefault(true)
        }

        /**
         * Strips CRLF/null characters and hop-by-hop headers before attaching headers to requests.
         */
        fun sanitizeHeaders(headers: Map<String, String>): Map<String, String> {
            return buildMap {
                headers.forEach { (rawKey, rawValue) ->
                    val key = rawKey.trim()
                    val value = rawValue.trim()
                    if (key.isNotEmpty() &&
                        value.isNotEmpty() &&
                        !isForbiddenOutboundHeader(key) &&
                        !containsUnsafeHeaderChars(key) &&
                        !containsUnsafeHeaderChars(value)
                    ) {
                        put(key, value)
                    }
                }
            }
        }

        private fun isForbiddenOutboundHeader(name: String): Boolean {
            return name.lowercase() in FORBIDDEN_OUTBOUND_HEADERS
        }

        private fun containsUnsafeHeaderChars(text: String): Boolean {
            return text.any { it == '\r' || it == '\n' || it == '\u0000' }
        }

        /**
         * Scopes cookies strictly to the stream host so tokens are never leaked cross-domain.
         */
        fun selectCookieSourceUrls(streamUrl: String, refererUrl: String): List<String> {
            val streamHost = extractHost(streamUrl)
            val refererHost = extractHost(refererUrl)
            return if (!streamHost.isNullOrBlank() && streamHost == refererHost) {
                listOf(streamUrl, refererUrl).distinct()
            } else {
                listOf(streamUrl)
            }
        }

        fun extractHost(url: String): String? {
            return runCatching {
                URI(url.trim()).host?.lowercase()?.takeIf { it.isNotBlank() }
            }.getOrNull()
        }

        /**
         * Produces a short, non-reversible SHA-256 fingerprint for safe logging/caching without
         * exposing signed query parameters or session tokens.
         */
        fun computeFingerprint(url: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(url.trim().toByteArray(Charsets.UTF_8))
            return digest.take(6).joinToString("") { "%02x".format(it) }
        }

        fun isLikelyHlsManifestRequest(url: String, contentType: String): Boolean {
            val lowerUrl = url.lowercase()
            val path = lowerUrl.substringBefore('?').substringBefore('#')
            if (path.endsWith(".ts") || path.endsWith(".m4s") || path.endsWith(".mp4") ||
                path.endsWith(".mkv") || path.endsWith(".webm") || path.endsWith(".key")
            ) {
                return false
            }
            return contentType.contains("mpegurl") ||
                contentType.contains("vnd.apple.mpegurl") ||
                path.endsWith(".m3u8") ||
                lowerUrl.contains(".m3u8?") ||
                lowerUrl.contains("format=hls") ||
                path.endsWith("/master.txt") ||
                path.endsWith("/hls.txt") ||
                path.endsWith("/playlist.txt") ||
                path.endsWith("/index.txt")
        }

        fun resolveUrlSafely(baseUrl: String, relativeOrAbsolute: String): String? {
            val candidate = relativeOrAbsolute.trim()
            if (candidate.isEmpty() || containsUnsafeHeaderChars(candidate)) return null
            val resolved = runCatching {
                when {
                    candidate.startsWith("http://", ignoreCase = true) ||
                        candidate.startsWith("https://", ignoreCase = true) -> candidate
                    candidate.startsWith("//") -> "https:$candidate"
                    else -> URI(baseUrl).resolve(candidate).toString()
                }
            }.getOrNull() ?: return null
            return resolved.takeIf { isSafeStreamUrl(it) }
        }

        /**
         * Non-destructively analyzes an HLS playlist body to detect master vs media structure,
         * encryption method, VOD/live, max resolution/bandwidth, HTML challenge pages, and the
         * first child playlist or media segment URL for pre-warming.
         */
        fun analyzeManifest(body: String, baseUrl: String): SshfeManifestInfo {
            val trimmed = body.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
            val lowerHead = trimmed.take(256).lowercase()
            if (lowerHead.startsWith("<!doctype html") ||
                lowerHead.startsWith("<html") ||
                lowerHead.contains("<title>just a moment") ||
                lowerHead.contains("cf-browser-verification")
            ) {
                return SshfeManifestInfo(isHtmlChallenge = true)
            }
            if (!trimmed.startsWith("#EXTM3U", ignoreCase = true)) {
                return SshfeManifestInfo()
            }

            var isMaster = false
            var isVod = false
            var isEncrypted = false
            var encryptionMethod: String? = null
            var targetDuration: Int? = null
            var variantCount = 0
            var maxBandwidth = 0
            var maxRes: String? = null
            var maxResPixels = 0
            var hasDiscontinuity = false
            var firstUrl: String? = null
            var nextLineIsSegmentOrVariant = false

            for (rawLine in trimmed.lineSequence()) {
                val line = rawLine.trim()
                if (line.isEmpty()) continue
                when {
                    line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true) -> {
                        isMaster = true
                        variantCount++
                        nextLineIsSegmentOrVariant = true
                        BANDWIDTH_REGEX.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { bw ->
                            if (bw > maxBandwidth) maxBandwidth = bw
                        }
                        RESOLUTION_REGEX.find(line)?.groupValues?.getOrNull(1)?.let { res ->
                            val dims = res.split('x')
                            val w = dims.getOrNull(0)?.toIntOrNull() ?: 0
                            val h = dims.getOrNull(1)?.toIntOrNull() ?: 0
                            if (w * h > maxResPixels) {
                                maxResPixels = w * h
                                maxRes = res
                            }
                        }
                    }
                    line.startsWith("#EXTINF:", ignoreCase = true) -> {
                        nextLineIsSegmentOrVariant = true
                    }
                    line.startsWith("#EXT-X-TARGETDURATION:", ignoreCase = true) -> {
                        targetDuration = line.substringAfter(':').trim().toIntOrNull()
                    }
                    line.startsWith("#EXT-X-PLAYLIST-TYPE:VOD", ignoreCase = true) ||
                        line.startsWith("#EXT-X-ENDLIST", ignoreCase = true) -> {
                        isVod = true
                    }
                    line.startsWith("#EXT-X-DISCONTINUITY", ignoreCase = true) -> {
                        hasDiscontinuity = true
                    }
                    line.startsWith("#EXT-X-KEY:", ignoreCase = true) -> {
                        val method = ENCRYPTION_METHOD_REGEX.find(line)?.groupValues?.getOrNull(1)?.uppercase()
                        if (method != null && method != "NONE") {
                            isEncrypted = true
                            encryptionMethod = method
                        }
                    }
                    !line.startsWith("#") && nextLineIsSegmentOrVariant -> {
                        if (firstUrl == null) {
                            firstUrl = resolveUrlSafely(baseUrl, line)
                        }
                        nextLineIsSegmentOrVariant = false
                    }
                }
            }

            return SshfeManifestInfo(
                isMasterPlaylist = isMaster,
                isVod = isVod,
                isEncrypted = isEncrypted,
                encryptionMethod = encryptionMethod,
                targetDurationSec = targetDuration,
                variantCount = variantCount,
                maxBandwidthBps = maxBandwidth,
                maxResolution = maxRes,
                hasDiscontinuity = hasDiscontinuity,
                firstChildOrSegmentUrl = firstUrl,
                isHtmlChallenge = false
            )
        }
    }
}
