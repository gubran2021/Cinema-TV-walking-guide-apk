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
        ".woff", ".woff2", ".ttf", ".ico", ".vtt", ".srt", ".json"
    )

    private val CHUNK_SEGMENT_EXTENSIONS = listOf(".ts", ".m4s")

    private val DIRECT_MEDIA_MARKERS = listOf(
        // Adaptive streaming protocols & manifests
        ".m3u8", ".m3u", ".mpd", ".ism/manifest", ".isml/manifest", ".ism", ".isml",
        "/master.txt", "/playlist", "format=hls", "format=dash", "format=smooth",
        // Video containers
        ".mp4", ".m4v", ".mov", ".mkv", ".webm", ".avi", ".flv", ".f4v",
        ".wmv", ".asf", ".mpg", ".mpeg", ".vob", ".ogv", ".3gp", ".3g2",
        ".divx", ".rmvb", ".mxf", "mime=video",
        // Audio containers & codecs (FFmpeg + Media3)
        ".mp3", ".aac", ".adts", ".m4a", ".mka", ".flac", ".wav",
        ".ogg", ".opus", ".wma", ".ac3", ".eac3", ".ec3", ".dts",
        ".amr", ".alac", ".aiff", "mime=audio"
    )

    private val TRANSPORT_STREAM_EXTENSIONS = listOf(".ts", ".m2ts", ".mts")

    fun isRtmpUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("rtmp://") || lower.startsWith("rtmps://")
    }

    fun isRtspUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("rtsp://") || lower.startsWith("rtsps://")
    }

    fun isDirectMediaUrl(url: String, allowTransportStream: Boolean = false): Boolean {
        val lower = url.trim().lowercase()
        if (lower.isBlank()) return false

        // Streaming & local schemes supported natively by Media3
        if (isRtspUrl(lower) || isRtmpUrl(lower) ||
            lower.startsWith("file://") || lower.startsWith("content://")
        ) {
            return true
        }

        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        if (BLOCKED_AD_DOMAINS.any { lower.contains(it) }) return false

        val pathWithoutQuery = lower.substringBefore('?').substringBefore('#')
        if (IGNORED_EXTENSIONS.any { pathWithoutQuery.endsWith(it) }) return false
        if (!allowTransportStream && CHUNK_SEGMENT_EXTENSIONS.any { pathWithoutQuery.endsWith(it) }) {
            return false
        }

        if (allowTransportStream && TRANSPORT_STREAM_EXTENSIONS.any { pathWithoutQuery.endsWith(it) }) {
            return true
        }

        return DIRECT_MEDIA_MARKERS.any { lower.contains(it) }
    }

    @OptIn(UnstableApi::class)
    fun detectMimeType(url: String): String? {
        val lower = url.trim().lowercase()
        val path = lower.substringBefore('?').substringBefore('#')
        return when {
            isRtspUrl(lower) -> MimeTypes.APPLICATION_RTSP
            lower.contains(".m3u8") || lower.contains("format=hls") || lower.contains("/playlist") ->
                MimeTypes.APPLICATION_M3U8
            lower.contains(".mpd") || lower.contains("format=dash") ->
                MimeTypes.APPLICATION_MPD
            lower.contains(".ism/manifest") || lower.contains(".isml/manifest") ||
                path.endsWith(".ism") || path.endsWith(".isml") || lower.contains("format=smooth") ->
                MimeTypes.APPLICATION_SS
            path.endsWith(".mp4") || path.endsWith(".m4v") || path.endsWith(".mov") ||
                lower.contains(".mp4") ->
                MimeTypes.VIDEO_MP4
            path.endsWith(".webm") || lower.contains(".webm") ->
                MimeTypes.VIDEO_WEBM
            path.endsWith(".mkv") || path.endsWith(".mka") || lower.contains(".mkv") ->
                MimeTypes.VIDEO_MATROSKA
            path.endsWith(".avi") || path.endsWith(".divx") || lower.contains(".avi") ->
                MimeTypes.VIDEO_AVI
            path.endsWith(".flv") || path.endsWith(".f4v") || lower.contains(".flv") ->
                MimeTypes.VIDEO_FLV
            path.endsWith(".ts") || path.endsWith(".m2ts") || path.endsWith(".mts") ->
                MimeTypes.VIDEO_MP2T
            path.endsWith(".mpg") || path.endsWith(".mpeg") || path.endsWith(".vob") ->
                MimeTypes.VIDEO_PS
            path.endsWith(".ogv") ->
                MimeTypes.VIDEO_OGG
            path.endsWith(".3gp") || path.endsWith(".3g2") ->
                MimeTypes.VIDEO_H263
            path.endsWith(".mp3") ->
                MimeTypes.AUDIO_MPEG
            path.endsWith(".aac") || path.endsWith(".adts") ->
                MimeTypes.AUDIO_AAC
            path.endsWith(".m4a") || path.endsWith(".alac") ->
                MimeTypes.AUDIO_MP4
            path.endsWith(".flac") ->
                MimeTypes.AUDIO_FLAC
            path.endsWith(".wav") || path.endsWith(".aiff") ->
                MimeTypes.AUDIO_WAV
            path.endsWith(".ogg") ->
                MimeTypes.AUDIO_OGG
            path.endsWith(".opus") ->
                MimeTypes.AUDIO_OPUS
            path.endsWith(".ac3") ->
                MimeTypes.AUDIO_AC3
            path.endsWith(".eac3") || path.endsWith(".ec3") ->
                MimeTypes.AUDIO_E_AC3
            path.endsWith(".dts") ->
                MimeTypes.AUDIO_DTS
            path.endsWith(".amr") ->
                MimeTypes.AUDIO_AMR_NB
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
            lower.contains("master.m3u8") || lower.contains("master.txt") ||
                lower.contains(".mpd") || lower.contains(".ism/manifest") || lower.contains(".isml/manifest") -> 100
            lower.contains("2160") || lower.contains("4k") || lower.contains("uhd") -> 90
            lower.contains("1440") || lower.contains("2k") -> 80
            lower.contains("1080") || lower.contains("fhd") -> 75
            lower.contains("720") || lower.contains("hd") -> 55
            lower.contains("480") || lower.contains("sd") -> 30
            lower.contains("360") -> 15
            lower.contains("240") -> 10
            lower.contains(".mkv") || lower.contains(".m2ts") -> 70
            lower.contains(".m3u8") || lower.contains("format=hls") -> 65
            lower.contains(".mp4") || lower.contains(".m4v") || lower.contains(".mov") -> 60
            lower.contains(".webm") || lower.contains(".avi") || lower.contains(".flv") -> 55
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
                val scheme = uri.scheme?.lowercase()
                if ((scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()) {
                    "${uri.scheme}://${uri.host}"
                } else {
                    null
                }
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
