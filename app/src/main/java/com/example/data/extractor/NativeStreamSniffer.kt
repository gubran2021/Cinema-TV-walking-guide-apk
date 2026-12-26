package com.example.data.extractor

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi

data class SniffedStream(
    val streamUrl: String,
    val referer: String,
    val origin: String?,
    val userAgent: String,
    val mimeType: String?
)

object NativeStreamSniffer {

    private val BLOCKED_AD_DOMAINS = listOf(
        "doubleclick", "googlesyndication", "googleadservices", "adservice",
        "popads", "popcash", "propellerads", "histats", "analytics",
        "yandex", "facebook.com/tr", "mc.yandex", "vast", "vmap", "adserver"
    )

    private val IGNORED_EXTENSIONS = listOf(
        ".js", ".mjs", ".css", ".png", ".jpg", ".jpeg", ".gif", ".webp", ".svg",
        ".woff", ".woff2", ".ttf", ".ico", ".vtt", ".srt", ".ass", ".ts", ".m4s",
        ".json", ".xml", ".html", ".htm", ".wasm", ".map"
    )

    private val NON_MEDIA_URL_HINTS = listOf(
        "/api/", "/graphql", "subtitle", "captions", "thumb", "poster", "sprite"
    )

    private val BAD_QUALITY_STRONG_PATTERNS: List<Pair<String, String>> = listOf(
        // HDCAM / CAM
        "hdcamrip" to "HDCAM",
        "hd-cam" to "HDCAM",
        "hd_cam" to "HDCAM",
        "hdcam" to "HDCAM",
        "camhd" to "HDCAM",
        "hqcam" to "CAM",
        "newcam" to "CAM",
        "v2cam" to "CAM",
        "v3cam" to "CAM",
        "camrip" to "CAM",
        "cam-rip" to "CAM",
        "cam_rip" to "CAM",
        // TS (Telesync)
        "hdtelesync" to "TS (Telesync)",
        "telesync" to "TS (Telesync)",
        "tele-sync" to "TS (Telesync)",
        "tele_sync" to "TS (Telesync)",
        "hdts" to "TS (Telesync)",
        "hd-ts" to "TS (Telesync)",
        "hd_ts" to "TS (Telesync)",
        "tsrip" to "TS (Telesync)",
        "ts-rip" to "TS (Telesync)",
        "ts_rip" to "TS (Telesync)",
        "pdts" to "TS (Telesync)",
        // TC (Telecine)
        "hdtelecine" to "TC (Telecine)",
        "telecine" to "TC (Telecine)",
        "tele-cine" to "TC (Telecine)",
        "tele_cine" to "TC (Telecine)",
        "hdtc" to "TC (Telecine)",
        "hd-tc" to "TC (Telecine)",
        "hd_tc" to "TC (Telecine)",
        "tcrip" to "TC (Telecine)",
        "tc-rip" to "TC (Telecine)",
        "tc_rip" to "TC (Telecine)",
        // SCR (Screener)
        "screener" to "SCR (Screener)",
        "dvdscr" to "SCR (Screener)",
        "dvd-scr" to "SCR (Screener)",
        "dvd_scr" to "SCR (Screener)",
        "bdscr" to "SCR (Screener)",
        "bd-scr" to "SCR (Screener)",
        "webscr" to "SCR (Screener)",
        "web-scr" to "SCR (Screener)",
        "scr-rip" to "SCR (Screener)",
        "r5scr" to "SCR (Screener)",
        // Workprint
        "workprint" to "Workprint",
        "work-print" to "Workprint",
        "work_print" to "Workprint",
        "wprip" to "Workprint",
        "wp-rip" to "Workprint",
        // R5 / R6
        "r5line" to "R5/R6",
        "r5-line" to "R5/R6",
        "r5.line" to "R5/R6",
        "r5rip" to "R5/R6",
        "r6rip" to "R5/R6",
        "r5dvd" to "R5/R6",
        // PreDVD / PDVD
        "predvdrip" to "PreDVD/PDVD",
        "predvd" to "PreDVD/PDVD",
        "pre-dvd" to "PreDVD/PDVD",
        "pre_dvd" to "PreDVD/PDVD",
        "pdvdrip" to "PreDVD/PDVD",
        "pdvd" to "PreDVD/PDVD",
        "p-dvd" to "PreDVD/PDVD"
    )

    private val BAD_QUALITY_TOKEN_PATTERNS: List<Pair<Regex, String>> = listOf(
        Regex("""(?:^|[^a-z0-9])cam(?:$|[^a-z0-9])""") to "CAM",
        Regex("""(?:^|[^a-z0-9])ts(?:$|[^a-z0-9])""") to "TS (Telesync)",
        Regex("""(?:^|[^a-z0-9])tc(?:$|[^a-z0-9])""") to "TC (Telecine)",
        Regex("""(?:^|[^a-z0-9])scr(?:$|[^a-z0-9])""") to "SCR (Screener)",
        Regex("""(?:^|[^a-z0-9])wp(?:$|[^a-z0-9])""") to "Workprint",
        Regex("""(?:^|[^a-z0-9])r5(?:$|[^a-z0-9])""") to "R5/R6",
        Regex("""(?:^|[^a-z0-9])r6(?:$|[^a-z0-9])""") to "R5/R6"
    )

    private val BENIGN_TS_SEGMENT_REGEX = Regex("""\.ts(?=$|[?#&])""")
    private val BENIGN_TS_QUERY_PARAM_REGEX = Regex("""([?&])ts=[0-9a-z_-]+""")

    private fun decodeForQualityCheck(raw: String): String {
        return runCatching {
            Uri.decode(raw)
        }.getOrDefault(raw).lowercase()
    }

    /**
     * Detects ONLY these bad release types:
     * CAM, HDCAM, TS (Telesync), TC (Telecine), SCR (Screener), Workprint, R5/R6, PreDVD/PDVD.
     */
    fun badQualityReason(text: String): String? {
        if (text.isBlank()) return null
        val decoded = decodeForQualityCheck(text)

        for ((pattern, label) in BAD_QUALITY_STRONG_PATTERNS) {
            if (decoded.contains(pattern)) {
                return label
            }
        }

        // Strip benign trailing .ts HLS segment extensions and numeric/id ?ts= cache-busting params
        val sanitizedForTokens = decoded
            .replace(BENIGN_TS_SEGMENT_REGEX, "")
            .replace(BENIGN_TS_QUERY_PARAM_REGEX, "$1")

        for ((regex, label) in BAD_QUALITY_TOKEN_PATTERNS) {
            if (regex.containsMatchIn(sanitizedForTokens)) {
                return label
            }
        }
        return null
    }

    fun isBadQuality(text: String): Boolean = badQualityReason(text) != null

    fun isCandidateMediaOrStreamUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        if (BLOCKED_AD_DOMAINS.any { lower.contains(it) }) return false

        val pathWithoutQuery = lower.substringBefore('?')
        if (IGNORED_EXTENSIONS.any { pathWithoutQuery.endsWith(it) }) return false

        return lower.contains(".m3u8") ||
            lower.contains(".mpd") ||
            lower.contains(".mp4") ||
            lower.contains(".mkv") ||
            lower.contains(".webm") ||
            lower.contains("/master.txt") ||
            lower.contains("format=hls") ||
            lower.contains("mime=video") ||
            (lower.contains("/playlist") && NON_MEDIA_URL_HINTS.none { lower.contains(it) })
    }

    fun isDirectMediaUrl(url: String): Boolean {
        if (isBadQuality(url)) return false
        return isCandidateMediaOrStreamUrl(url)
    }

    fun shouldSniffRequest(
        url: String,
        method: String?,
        requestHeaders: Map<String, String>?
    ): Boolean {
        if (!method.isNullOrBlank() && !method.equals("GET", ignoreCase = true)) {
            return false
        }
        val accept = requestHeaders?.entries
            ?.firstOrNull { it.key.equals("Accept", ignoreCase = true) }
            ?.value
            ?.lowercase()
            ?: ""
        if (accept.contains("application/json") ||
            accept.contains("text/html") ||
            accept.contains("text/css") ||
            accept.contains("javascript")
        ) {
            return false
        }
        return isDirectMediaUrl(url)
    }

    @OptIn(UnstableApi::class)
    fun detectMimeType(url: String): String? {
        val lower = url.lowercase()
        return when {
            lower.contains(".m3u8") || lower.contains("format=hls") || lower.contains("/playlist") ->
                MimeTypes.APPLICATION_M3U8
            lower.contains(".mpd") ->
                MimeTypes.APPLICATION_MPD
            lower.contains(".mp4") ->
                MimeTypes.VIDEO_MP4
            lower.contains(".webm") ->
                MimeTypes.VIDEO_WEBM
            lower.contains(".mkv") ->
                MimeTypes.VIDEO_MATROSKA
            else -> null
        }
    }

    /**
     * Scores candidate stream URLs so master playlists and higher-resolution streams are preferred
     * over lower-resolution variant playlists during stream extraction.
     * Blocked release types return -1000.
     */
    fun streamQualityScore(url: String): Int {
        if (isBadQuality(url)) return -1000
        val lower = url.lowercase()
        return when {
            lower.contains("master.m3u8") || lower.contains("master.txt") || lower.contains(".mpd") -> 100
            lower.contains("2160") || lower.contains("4k") || lower.contains("uhd") -> 90
            lower.contains("1440") || lower.contains("2k") -> 80
            lower.contains("1080") || lower.contains("fhd") -> 75
            lower.contains("720") || lower.contains("hd") -> 55
            lower.contains("480") || lower.contains("sd") -> 30
            lower.contains("360") -> 15
            lower.contains("240") -> 10
            lower.contains(".m3u8") || lower.contains("format=hls") -> 65
            lower.contains(".mkv") -> 70
            lower.contains(".mp4") -> 60
            else -> 50
        }
    }

    fun buildSniffedStream(
        streamUrl: String,
        pageUrl: String,
        requestHeaders: Map<String, String>?,
        userAgent: String
    ): SniffedStream {
        val referer = requestHeaders?.entries
            ?.firstOrNull { it.key.equals("Referer", ignoreCase = true) }
            ?.value
            ?.takeIf { it.isNotBlank() }
            ?: pageUrl

        val origin = requestHeaders?.entries
            ?.firstOrNull { it.key.equals("Origin", ignoreCase = true) }
            ?.value
            ?.takeIf { it.isNotBlank() }
            ?: runCatching {
                val uri = Uri.parse(referer)
                if (uri.scheme != null && uri.host != null) "${uri.scheme}://${uri.host}" else null
            }.getOrNull()

        val effectiveUa = requestHeaders?.entries
            ?.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
            ?.value
            ?.takeIf { it.isNotBlank() }
            ?: userAgent

        return SniffedStream(
            streamUrl = streamUrl,
            referer = referer,
            origin = origin,
            userAgent = effectiveUa,
            mimeType = detectMimeType(streamUrl)
        )
    }
}
