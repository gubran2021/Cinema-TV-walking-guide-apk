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

    fun isDirectMediaUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        if (BLOCKED_AD_DOMAINS.any { lower.contains(it) }) return false

        val pathWithoutQuery = lower.substringBefore('?')
        if (IGNORED_EXTENSIONS.any { pathWithoutQuery.endsWith(it) }) return false

        val hasExplicitMediaExt = lower.contains(".m3u8") ||
            lower.contains(".mpd") ||
            lower.contains(".mp4") ||
            lower.contains(".mkv") ||
            lower.contains(".webm") ||
            lower.contains("/master.txt") ||
            lower.contains("format=hls") ||
            lower.contains("mime=video")
        if (hasExplicitMediaExt) return true

        // Only treat generic /playlist paths as media if they don't look like JSON/API or subtitle endpoints
        if (lower.contains("/playlist")) {
            return NON_MEDIA_URL_HINTS.none { lower.contains(it) }
        }
        return false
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
     */
    fun streamQualityScore(url: String): Int {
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
