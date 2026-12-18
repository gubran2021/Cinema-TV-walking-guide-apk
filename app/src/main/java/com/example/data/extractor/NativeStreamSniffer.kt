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
        ".js", ".css", ".png", ".jpg", ".jpeg", ".gif", ".webp", ".svg",
        ".woff", ".woff2", ".ttf", ".ico", ".vtt", ".srt", ".ts", ".m4s", ".json"
    )

    fun isDirectMediaUrl(url: String): Boolean {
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
            lower.contains("mime=video") ||
            lower.contains("/master.txt") ||
            lower.contains("/playlist") ||
            lower.contains("format=hls")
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

    fun buildSniffedStream(
        streamUrl: String,
        pageUrl: String,
        requestHeaders: Map<String, String>?,
        userAgent: String
    ): SniffedStream {
        val referer = requestHeaders?.entries
            ?.firstOrNull { it.key.equals("Referer", ignoreCase = true) }
            ?.value
            ?: pageUrl

        val origin = requestHeaders?.entries
            ?.firstOrNull { it.key.equals("Origin", ignoreCase = true) }
            ?.value
            ?: runCatching {
                val uri = Uri.parse(referer)
                if (uri.scheme != null && uri.host != null) "${uri.scheme}://${uri.host}" else null
            }.getOrNull()

        return SniffedStream(
            streamUrl = streamUrl,
            referer = referer,
            origin = origin,
            userAgent = userAgent,
            mimeType = detectMimeType(streamUrl)
        )
    }
}
