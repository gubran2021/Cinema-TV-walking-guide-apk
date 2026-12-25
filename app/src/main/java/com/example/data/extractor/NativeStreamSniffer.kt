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
        ".woff", ".woff2", ".ttf", ".ico", ".vtt", ".srt", ".ass", ".ssa",
        ".m4s", ".json", ".xml"
    )

    private val SUPPORTED_PROTOCOLS = listOf(
        "http://", "https://", "rtsp://", "rtmp://", "rtmps://", "file://", "content://"
    )

    private val STREAM_EXTENSIONS = listOf(
        // Adaptive streaming manifests
        ".m3u8", ".m3u", ".mpd", ".ism", ".isml",
        // Video containers
        ".mp4", ".m4v", ".mkv", ".webm", ".avi", ".flv", ".f4v",
        ".mov", ".qt", ".m2ts", ".mts", ".mpg", ".mpeg", ".mpe",
        ".3gp", ".3g2", ".wmv", ".asf", ".vob", ".ogv", ".divx",
        ".xvid", ".rm", ".rmvb", ".mxf",
        // Audio containers & codecs (FFmpeg-extended)
        ".mp3", ".m4a", ".aac", ".ac3", ".eac3", ".ec3", ".dts",
        ".dtshd", ".truehd", ".flac", ".alac", ".opus", ".ogg",
        ".oga", ".wav", ".wma", ".amr", ".aiff", ".ape", ".mka"
    )

    private val STREAM_QUERY_HINTS = listOf(
        "mime=video", "mime=audio", "/master.txt", "/playlist",
        "/manifest", "format=hls", "format=dash", "type=hls", "type=dash"
    )

    /**
     * Checks whether [url] is a direct playable media stream or container.
     * Keep [allowTs] false when sniffing WebView sub-requests so HLS `.ts` chunks
     * are never mistaken for standalone streams, and true for direct user/server links.
     */
    fun isDirectMediaUrl(url: String, allowTs: Boolean = false): Boolean {
        val lower = url.lowercase().trim()
        if (SUPPORTED_PROTOCOLS.none { lower.startsWith(it) }) return false
        if (lower.startsWith("rtsp://") || lower.startsWith("rtmp://") || lower.startsWith("rtmps://")) {
            return true
        }
        if (BLOCKED_AD_DOMAINS.any { lower.contains(it) }) return false

        val pathWithoutQuery = lower.substringBefore('?').substringBefore('#')
        if (IGNORED_EXTENSIONS.any { pathWithoutQuery.endsWith(it) }) {
            // SmoothStreaming manifests can end with /Manifest without extension
            if (!lower.contains(".ism/manifest") && !lower.contains(".isml/manifest")) {
                return false
            }
        }
        if (!allowTs && pathWithoutQuery.endsWith(".ts")) return false

        if (allowTs && pathWithoutQuery.endsWith(".ts")) return true
        if (STREAM_EXTENSIONS.any { pathWithoutQuery.endsWith(it) || lower.contains("$it?") || lower.contains("$it&") }) {
            return true
        }
        return STREAM_QUERY_HINTS.any { lower.contains(it) }
    }

    /**
     * Returns an explicit Media3 MIME hint for adaptive manifests and unambiguous containers.
     * Returns null for ambiguous containers (MOV, WMV, ASF, RMVB, etc.) so Media3's
     * DefaultExtractorsFactory auto-sniffs the real container headers accurately.
     */
    @OptIn(UnstableApi::class)
    fun detectMimeType(url: String): String? {
        val lower = url.lowercase().trim()
        val path = lower.substringBefore('?').substringBefore('#')
        return when {
            lower.startsWith("rtsp://") -> MimeTypes.APPLICATION_RTSP
            path.endsWith(".m3u8") || lower.contains(".m3u8?") || lower.contains("format=hls") ||
                lower.contains("type=hls") || lower.contains("/playlist") ->
                MimeTypes.APPLICATION_M3U8
            path.endsWith(".mpd") || lower.contains(".mpd?") || lower.contains("format=dash") ||
                lower.contains("type=dash") ->
                MimeTypes.APPLICATION_MPD
            path.endsWith(".ism") || path.endsWith(".isml") ||
                lower.contains(".ism/manifest") || lower.contains(".isml/manifest") ->
                MimeTypes.APPLICATION_SS
            path.endsWith(".mp4") || path.endsWith(".m4v") || path.endsWith(".3gp") || path.endsWith(".3g2") ->
                MimeTypes.VIDEO_MP4
            path.endsWith(".mkv") -> MimeTypes.VIDEO_MATROSKA
            path.endsWith(".webm") -> MimeTypes.VIDEO_WEBM
            path.endsWith(".avi") || path.endsWith(".divx") || path.endsWith(".xvid") -> MimeTypes.VIDEO_AVI
            path.endsWith(".flv") || path.endsWith(".f4v") -> MimeTypes.VIDEO_FLV
            path.endsWith(".ts") || path.endsWith(".m2ts") || path.endsWith(".mts") -> MimeTypes.VIDEO_MP2T
            path.endsWith(".mpg") || path.endsWith(".mpeg") || path.endsWith(".mpe") || path.endsWith(".vob") ->
                MimeTypes.VIDEO_PS
            path.endsWith(".ogv") -> MimeTypes.VIDEO_OGG
            path.endsWith(".mp3") -> MimeTypes.AUDIO_MPEG
            path.endsWith(".m4a") -> MimeTypes.AUDIO_MP4
            path.endsWith(".aac") -> MimeTypes.AUDIO_AAC
            path.endsWith(".ac3") -> MimeTypes.AUDIO_AC3
            path.endsWith(".eac3") || path.endsWith(".ec3") -> MimeTypes.AUDIO_E_AC3
            path.endsWith(".flac") -> MimeTypes.AUDIO_FLAC
            path.endsWith(".opus") -> MimeTypes.AUDIO_OPUS
            path.endsWith(".ogg") || path.endsWith(".oga") -> MimeTypes.AUDIO_OGG
            path.endsWith(".wav") -> MimeTypes.AUDIO_WAV
            path.endsWith(".amr") -> MimeTypes.AUDIO_AMR
            else -> null
        }
    }

    fun isRtmpStream(url: String): Boolean {
        val lower = url.lowercase().trim()
        return lower.startsWith("rtmp://") || lower.startsWith("rtmps://")
    }

    /**
     * Scores candidate stream URLs so master playlists and higher-resolution streams are preferred
     * over lower-resolution variant playlists during stream extraction.
     */
    fun streamQualityScore(url: String): Int {
        val lower = url.lowercase()
        return when {
            lower.contains("master.m3u8") || lower.contains("master.txt") || lower.contains(".mpd") ||
                lower.contains(".ism/manifest") || lower.contains(".isml/manifest") -> 100
            lower.contains("2160") || lower.contains("4k") || lower.contains("uhd") -> 90
            lower.contains("1440") || lower.contains("2k") -> 80
            lower.contains("1080") || lower.contains("fhd") -> 75
            lower.contains("720") || lower.contains("hd") -> 55
            lower.contains("480") || lower.contains("sd") -> 30
            lower.contains("360") -> 15
            lower.contains("240") -> 10
            lower.contains(".m3u8") || lower.contains("format=hls") -> 65
            lower.contains(".mkv") || lower.contains(".m2ts") -> 70
            lower.contains(".mp4") || lower.contains(".mov") -> 60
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
