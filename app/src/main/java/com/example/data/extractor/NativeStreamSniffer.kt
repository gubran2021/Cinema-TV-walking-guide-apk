package com.example.data.extractor

import android.net.Uri

data class SniffedStream(
    val streamUrl: String,
    val referer: String,
    val origin: String?,
    val userAgent: String,
    val mimeType: String?,
    val hasRealRequestHeaders: Boolean = false,
    val hasExplicitOrigin: Boolean = false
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

    private val AUDIO_EXTENSIONS = listOf(
        ".m4a", ".aac", ".mp3", ".ogg", ".oga", ".opus", ".wav", ".flac",
        ".ac3", ".eac3", ".dts", ".dtshd"
    )

    /**
     * Identifies standalone audio-only links and HLS/DASH audio sub-renditions so the player
     * exclusively plays the full video stream instead of an audio-only link.
     */
    fun isAudioOnlyUrl(url: String): Boolean {
        val lower = url.lowercase()
        // Never treat master playlists, dual/multi-audio video releases, or explicit video streams as audio-only
        if (lower.contains("master.m3u8") || lower.contains("master.txt") ||
            lower.contains("mime=video") || lower.contains("type=video") ||
            lower.contains("format=video") ||
            lower.contains("dual-audio") || lower.contains("dual_audio") ||
            lower.contains("multi-audio") || lower.contains("multi_audio") ||
            lower.contains("with-audio") || lower.contains("with_audio")
        ) {
            return false
        }

        val pathWithoutQuery = lower.substringBefore('?')
        if (AUDIO_EXTENSIONS.any { pathWithoutQuery.endsWith(it) }) {
            return true
        }

        // Query parameters explicitly marking audio-only stream
        if (lower.contains("mime=audio") || lower.contains("type=audio") ||
            lower.contains("kind=audio") || lower.contains("format=audio") ||
            lower.contains("content=audio") || lower.contains("audio_only") ||
            lower.contains("audio-only") || lower.contains("only_audio=1") ||
            lower.contains("is_audio=1") || lower.contains("is_audio=true")
        ) {
            return true
        }

        // HLS/DASH audio sub-rendition paths (e.g. audio.m3u8, /audio/, /audios/)
        val hasAudioSegment = lower.contains("/audio/") || lower.contains("/audios/") ||
            lower.contains("audio.m3u8") || lower.contains("/audio.") ||
            lower.contains("_audio.") || lower.contains("_audio/") ||
            lower.contains("-audio.") || lower.contains("/audio-") ||
            lower.contains("/audio_") || lower.contains("/sound/") ||
            lower.contains("/snd/") || lower.contains("audio_track") ||
            lower.contains("audiotrack") || lower.contains("/audio-rendition/") ||
            lower.contains("/audio_rendition/")
        if (hasAudioSegment) {
            return !lower.contains("video")
        }

        return false
    }

    /**
     * Identifies HLS/DASH subtitle & closed-caption playlists (such as main/subs/er-cc-1/index.m3u8)
     * so they are never shown in the discovered stream list or selected for video playback.
     */
    fun isSubtitlePlaylistUrl(url: String): Boolean {
        val lower = url.lowercase()
        val pathWithoutQuery = lower.substringBefore('?').substringBefore('#')
        if (lower.contains("main/subs/") ||
            lower.contains("/subs/") ||
            lower.contains("/sub/") ||
            lower.contains("/subtitles/") ||
            lower.contains("/subtitle/") ||
            lower.contains("/captions/") ||
            lower.contains("/caption/") ||
            lower.contains("er-cc-") ||
            lower.contains("/cc-") ||
            lower.contains("/cc/")
        ) {
            return true
        }
        if (pathWithoutQuery.endsWith("/subs.m3u8") ||
            pathWithoutQuery.endsWith("/sub.m3u8") ||
            pathWithoutQuery.endsWith("/subtitle.m3u8") ||
            pathWithoutQuery.endsWith("/subtitles.m3u8") ||
            pathWithoutQuery.endsWith("/caption.m3u8") ||
            pathWithoutQuery.endsWith("/captions.m3u8") ||
            pathWithoutQuery.endsWith("/cc.m3u8")
        ) {
            return true
        }
        return lower.contains("type=subtitle") ||
            lower.contains("type=subs") ||
            lower.contains("kind=captions") ||
            lower.contains("kind=subtitles") ||
            lower.contains("mime=text") ||
            lower.contains("format=vtt") ||
            lower.contains("format=srt")
    }

    /**
     * Matches the primary Vidly Pro master playlist (main/master.m3u8) while rejecting
     * subtitle, audio-only, and secondary variant playlists. Also handles URL-encoded proxy URLs.
     */
    fun isMainMasterM3u8(url: String): Boolean {
        if (isAudioOnlyUrl(url) || isSubtitlePlaylistUrl(url)) return false
        val lower = url.lowercase()
        val decoded = lower
            .replace("%2f", "/")
            .replace("%3f", "?")
            .replace("%26", "&")
            .replace("%23", "#")
        val pathWithoutQuery = decoded.substringBefore('?').substringBefore('#').trimEnd('/')
        if (pathWithoutQuery.endsWith("/main/master.m3u8") ||
            pathWithoutQuery == "main/master.m3u8"
        ) {
            return true
        }
        // Handle proxy-wrapped URLs such as /proxy?url=https%3A%2F%2Fapi.rousav.tech%2Fmain%2Fmaster.m3u8%3Ftoken%3D...
        return decoded.contains("/main/master.m3u8?") ||
            decoded.contains("/main/master.m3u8&") ||
            decoded.contains("/main/master.m3u8#")
    }

    /**
     * Strictly matches the primary `api.rousav.tech` `main/master.m3u8` stream (including
     * URL-encoded proxy wrappers) so it stays locked as the primary link and is never
     * replaced by secondary links.
     */
    fun isPrimaryRousavMainMaster(url: String): Boolean {
        if (!isMainMasterM3u8(url)) return false
        val decoded = url.lowercase()
            .replace("%2f", "/")
            .replace("%3a", ":")
        return decoded.contains("api.rousav.tech")
    }

    /**
     * Filters discovered streams for the active server:
     * - Always drops audio-only and subtitle playlists.
     * - When any `main/master.m3u8` stream exists, returns strictly ONE entry
     *   (strictly locking onto `api.rousav.tech` `main/master.m3u8` first, then streams with real headers/origin).
     * - If no `main/master.m3u8` exists yet (or it already failed), returns the valid video
     *   fallback streams instead of leaving the server empty.
     */
    fun filterStreamsForServer(
        streams: List<SniffedStream>,
        onlyMainMaster: Boolean
    ): List<SniffedStream> {
        val validVideo = streams.filter { candidate ->
            val url = candidate.streamUrl
            !isAudioOnlyUrl(url) && !isSubtitlePlaylistUrl(url)
        }
        val mainMasters = validVideo.filter { isMainMasterM3u8(it.streamUrl) }
        if (mainMasters.isNotEmpty()) {
            return listOf(
                mainMasters.sortedWith(
                    compareByDescending<SniffedStream> { isPrimaryRousavMainMaster(it.streamUrl) }
                        .thenByDescending { it.hasRealRequestHeaders }
                        .thenByDescending { it.hasExplicitOrigin }
                ).first()
            )
        }
        if (!onlyMainMaster) return validVideo
        return validVideo.sortedByDescending { streamQualityScore(it.streamUrl) }
    }

    /**
     * Verifies that a stream URL is allowed to play for the current server.
     * Always rejects audio-only and subtitle playlists. When [vidlyProOnly] is true,
     * playback is strictly restricted to eligible links present in [discoveredStreams]
     * (excluding [failedUrls] and prioritizing `api.rousav.tech` `main/master.m3u8`).
     */
    fun isAllowedDiscoveredStream(
        streamUrl: String,
        discoveredStreams: List<SniffedStream>,
        vidlyProOnly: Boolean,
        failedUrls: Set<String> = emptySet()
    ): Boolean {
        if (isAudioOnlyUrl(streamUrl) || isSubtitlePlaylistUrl(streamUrl)) return false
        if (!vidlyProOnly) return true
        val eligible = filterStreamsForServer(
            discoveredStreams.filter { it.streamUrl !in failedUrls },
            onlyMainMaster = true
        )
        return eligible.any { it.streamUrl == streamUrl }
    }

    fun isDirectMediaUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        if (BLOCKED_AD_DOMAINS.any { lower.contains(it) }) return false
        if (isAudioOnlyUrl(url) || isSubtitlePlaylistUrl(url)) return false

        val pathWithoutQuery = lower.substringBefore('?')
        if (IGNORED_EXTENSIONS.any { pathWithoutQuery.endsWith(it) }) return false

        val hasExplicitMediaExt = lower.contains(".m3u8") ||
            lower.contains(".mpd") ||
            lower.contains(".mp4") ||
            lower.contains(".mkv") ||
            lower.contains(".webm") ||
            lower.contains("/master.txt") ||
            lower.contains("/hls.txt") ||
            lower.contains("/playlist.txt") ||
            lower.contains("/index.txt") ||
            lower.contains("format=hls") ||
            lower.contains("type=hls") ||
            lower.contains("mime=video") ||
            lower.contains("mime_type=video")
        if (hasExplicitMediaExt) return true

        // Only treat generic /playlist paths as media if they don't look like JSON/API or subtitle endpoints
        if (lower.contains("/playlist")) {
            val isFalsePlaylist = lower.contains("/playlists") ||
                lower.contains("playlist-info") ||
                lower.contains("playlist_info") ||
                lower.contains("manifest.json")
            return !isFalsePlaylist && NON_MEDIA_URL_HINTS.none { lower.contains(it) }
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
        val lower = url.lowercase()
        val hasExplicitMediaExt = lower.contains(".m3u8") ||
            lower.contains(".mpd") ||
            lower.contains(".mp4") ||
            lower.contains(".mkv") ||
            lower.contains(".webm") ||
            lower.contains("/master.txt") ||
            lower.contains("/hls.txt") ||
            lower.contains("/playlist.txt") ||
            lower.contains("/index.txt") ||
            lower.contains("format=hls") ||
            lower.contains("type=hls") ||
            lower.contains("mime=video") ||
            lower.contains("mime_type=video")
        val accept = requestHeaders?.entries
            ?.firstOrNull { it.key.equals("Accept", ignoreCase = true) }
            ?.value
            ?.lowercase()
            ?: ""
        if (accept.contains("text/html") ||
            accept.contains("text/css") ||
            accept.contains("javascript")
        ) {
            return false
        }
        // Reject ambiguous /playlist API JSON calls, but never drop explicit media fetches
        // made via axios/fetch (which commonly send Accept: application/json, text/plain, */*).
        if (accept.contains("application/json") && !hasExplicitMediaExt) {
            return false
        }
        return isDirectMediaUrl(url)
    }

    fun normalizeStreamUrl(rawUrl: String): String {
        val cleaned = rawUrl.trim().replace("\\/", "/")
        return when {
            cleaned.startsWith("//") -> "https:$cleaned"
            else -> cleaned
        }
    }

    fun extractOrigin(url: String): String? {
        return runCatching {
            val uri = java.net.URI(url)
            val scheme = uri.scheme?.takeIf { it.isNotBlank() } ?: return@runCatching null
            val host = uri.host?.takeIf { it.isNotBlank() } ?: return@runCatching null
            val portPart = if (uri.port > 0 && uri.port != 80 && uri.port != 443) ":${uri.port}" else ""
            "$scheme://$host$portPart"
        }.getOrNull()
    }

    private const val MIME_APPLICATION_M3U8 = "application/x-mpegURL"
    private const val MIME_APPLICATION_MPD = "application/dash+xml"
    private const val MIME_VIDEO_MP4 = "video/mp4"
    private const val MIME_VIDEO_WEBM = "video/webm"
    private const val MIME_VIDEO_MATROSKA = "video/x-matroska"

    fun detectMimeType(url: String): String? {
        val lower = url.lowercase()
        val path = lower.substringBefore('?').substringBefore('#')
        return when {
            path.endsWith(".m3u8") || lower.contains(".m3u8") ||
                lower.contains("format=hls") || lower.contains("type=hls") ||
                path.endsWith("/master.txt") || lower.contains("/master.txt") ||
                path.endsWith("/hls.txt") || lower.contains("/hls.txt") ||
                path.endsWith("/playlist.txt") || lower.contains("/playlist.txt") ||
                path.endsWith("/index.txt") || lower.contains("/index.txt") ->
                MIME_APPLICATION_M3U8
            path.endsWith(".mpd") || lower.contains(".mpd") ->
                MIME_APPLICATION_MPD
            path.endsWith(".mp4") ->
                MIME_VIDEO_MP4
            path.endsWith(".webm") ->
                MIME_VIDEO_WEBM
            path.endsWith(".mkv") ->
                MIME_VIDEO_MATROSKA
            lower.contains(".mp4") ->
                MIME_VIDEO_MP4
            lower.contains(".webm") ->
                MIME_VIDEO_WEBM
            lower.contains(".mkv") ->
                MIME_VIDEO_MATROSKA
            else -> null
        }
    }

    fun isMasterM3u8(url: String): Boolean {
        return !isAudioOnlyUrl(url) && !isSubtitlePlaylistUrl(url) && url.lowercase().contains("master.m3u8")
    }

    private val TOKEN_2K_REGEX = Regex("(^|[^a-z0-9])2k([^a-z0-9]|$)")

    /**
     * Detects 1440p / 2K / QHD / WQHD / DCI 2K stream URLs while avoiding false positives
     * such as random "2k" substrings inside query tokens or hashes.
     */
    fun is2kUrl(url: String): Boolean {
        val lower = url.lowercase()
        val path = lower.substringBefore('?').substringBefore('#')
        return lower.contains("1440") ||
            lower.contains("2560x1440") ||
            lower.contains("2560p") ||
            lower.contains("2048x1080") ||
            lower.contains("wqhd") ||
            lower.contains("qhd") ||
            TOKEN_2K_REGEX.containsMatchIn(path)
    }

    /**
     * Detects muxed video+audio streams such as s1080p-v1-a1.m3u8 / s1080p-v1-a1.mp4
     * where video and audio share synchronized PTS timestamps inside the same stream.
     */
    fun isMuxedVideoAudioUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("-v1-a1") ||
            lower.contains("_v1_a1") ||
            lower.contains("-v1a1") ||
            lower.contains("/v1-a1") ||
            lower.contains("tracks-v1a1")
    }

    /**
     * Scores candidate stream URLs so master.m3u8 playlists always take top priority,
     * followed by DASH/master manifests, then HLS and muxed video+audio streams up to 4K/2K/1440p/1080p.
     */
    fun streamQualityScore(url: String): Int {
        if (isAudioOnlyUrl(url) || isSubtitlePlaylistUrl(url)) return -100
        val lower = url.lowercase()
        val isHls = lower.contains(".m3u8") || lower.contains("format=hls")
        val hlsBonus = if (isHls) 4 else 0
        val muxedBonus = if (isMuxedVideoAudioUrl(lower)) 2 else 0
        return when {
            isPrimaryRousavMainMaster(url) -> 250
            isMainMasterM3u8(url) -> 200
            lower.contains("master.m3u8") -> 150
            lower.contains("master.txt") -> 110
            lower.contains(".mpd") -> 105
            lower.contains("2160") || lower.contains("4k") || lower.contains("uhd") -> 90 + hlsBonus + muxedBonus
            is2kUrl(lower) -> 80 + hlsBonus + muxedBonus
            lower.contains("1080") || lower.contains("fhd") -> 75 + hlsBonus + muxedBonus
            lower.contains("720") || lower.contains("hd") -> 55 + hlsBonus + muxedBonus
            lower.contains("480") || lower.contains("sd") -> 30 + hlsBonus + muxedBonus
            lower.contains("360") -> 15 + hlsBonus + muxedBonus
            lower.contains("240") -> 10 + hlsBonus + muxedBonus
            isHls -> 65 + muxedBonus
            lower.contains(".mkv") -> 70 + muxedBonus
            lower.contains(".mp4") -> 60 + muxedBonus
            else -> 50 + muxedBonus
        }
    }

    fun mergeBetterStream(existing: SniffedStream, incoming: SniffedStream): SniffedStream {
        val incomingImprovesHeaders = incoming.hasRealRequestHeaders && !existing.hasRealRequestHeaders
        val incomingImprovesOrigin = incoming.hasExplicitOrigin && !existing.hasExplicitOrigin
        return if (incomingImprovesHeaders || incomingImprovesOrigin) {
            existing.copy(
                referer = incoming.referer,
                origin = incoming.origin,
                userAgent = incoming.userAgent,
                hasRealRequestHeaders = existing.hasRealRequestHeaders || incoming.hasRealRequestHeaders,
                hasExplicitOrigin = existing.hasExplicitOrigin || incoming.hasExplicitOrigin
            )
        } else {
            existing
        }
    }

    const val MAX_HEADER_FALLBACK_LEVEL = 4

    /**
     * Builds ordered HTTP header strategies for ExoPlayer so CDNs rejecting Origin,
     * stale cookies, Linux TV User-Agent, or foreign Referers recover quickly instead
     * of spinning and failing over to another server.
     */
    fun buildRequestHeaders(
        stream: SniffedStream,
        headerFallbackLevel: Int,
        cookieHeader: String?,
        fallbackChromeUa: String
    ): Map<String, String> {
        val streamOrigin = extractOrigin(stream.streamUrl)
        val refererOrigin = extractOrigin(stream.referer)
        val isNgCloud = stream.streamUrl.contains("ngcloud.app", ignoreCase = true)
        val ngCloudReferer = "https://vidzee.wtf/"
        val ngCloudOrigin = "https://vidzee.wtf"
        return buildMap {
            put("Accept", "*/*")
            // Critical for HTTP byte-range seeking: prevent servers/proxies from gzip-compressing streams
            put("Accept-Encoding", "identity")
            when (headerFallbackLevel) {
                0 -> {
                    put("Referer", if (isNgCloud) ngCloudReferer else stream.referer)
                    put("User-Agent", stream.userAgent)
                    val effectiveOrigin = if (isNgCloud) ngCloudOrigin else stream.origin
                    if (!effectiveOrigin.isNullOrBlank()) {
                        put("Origin", effectiveOrigin)
                    }
                    if (!cookieHeader.isNullOrBlank()) {
                        put("Cookie", cookieHeader)
                    }
                }
                1 -> {
                    // Embed Referer only: avoids CORS Origin mismatches, stale cookies, and Linux TV UA blocks
                    put("Referer", if (isNgCloud) ngCloudReferer else stream.referer)
                    put("User-Agent", fallbackChromeUa)
                }
                2 -> {
                    // Clean embed origin + Fetch metadata for strict CORS/anti-hotlink CDNs
                    put("User-Agent", fallbackChromeUa)
                    if (isNgCloud) {
                        put("Referer", ngCloudReferer)
                        put("Origin", ngCloudOrigin)
                    } else if (!refererOrigin.isNullOrBlank()) {
                        put("Referer", "$refererOrigin/")
                        put("Origin", refererOrigin)
                    }
                    put("Sec-Fetch-Dest", "empty")
                    put("Sec-Fetch-Mode", "cors")
                    put("Sec-Fetch-Site", "cross-site")
                }
                3 -> {
                    // Self-referential CDN origin
                    put("User-Agent", fallbackChromeUa)
                    if (isNgCloud) {
                        put("Referer", ngCloudReferer)
                        put("Origin", ngCloudOrigin)
                    } else if (!streamOrigin.isNullOrBlank()) {
                        put("Referer", "$streamOrigin/")
                        put("Origin", streamOrigin)
                    }
                }
                else -> {
                    // Bare minimal request without Referer/Origin/Cookie
                    put("User-Agent", fallbackChromeUa)
                    if (isNgCloud) {
                        put("Referer", ngCloudReferer)
                    }
                }
            }
        }
    }

    fun buildSniffedStream(
        streamUrl: String,
        pageUrl: String,
        requestHeaders: Map<String, String>?,
        userAgent: String
    ): SniffedStream {
        val normalizedStreamUrl = normalizeStreamUrl(streamUrl)
        val normalizedFallbackReferer = extractOrigin(pageUrl)?.let { "$it/" } ?: when {
            pageUrl.contains("vidzee.site", ignoreCase = true) -> "https://vidzee.site/"
            else -> pageUrl
        }

        val isNgCloud = normalizedStreamUrl.contains("ngcloud.app", ignoreCase = true)
        val headerReferer = requestHeaders?.entries
            ?.firstOrNull { it.key.equals("Referer", ignoreCase = true) }
            ?.value
            ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        val referer = when {
            isNgCloud -> "https://vidzee.wtf/"
            else -> headerReferer ?: normalizedFallbackReferer
        }

        val headerOrigin = requestHeaders?.entries
            ?.firstOrNull { it.key.equals("Origin", ignoreCase = true) }
            ?.value
            ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        val origin = when {
            isNgCloud -> "https://vidzee.wtf"
            else -> headerOrigin ?: extractOrigin(referer)
        }

        val headerUa = requestHeaders?.entries
            ?.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
            ?.value
            ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        val effectiveUa = headerUa ?: userAgent

        val hasRealHeaders = headerReferer != null || headerOrigin != null

        return SniffedStream(
            streamUrl = normalizedStreamUrl,
            referer = referer,
            origin = origin,
            userAgent = effectiveUa,
            mimeType = detectMimeType(normalizedStreamUrl),
            hasRealRequestHeaders = hasRealHeaders,
            hasExplicitOrigin = headerOrigin != null
        )
    }

    private val TEXT_MEDIA_URL_REGEX = Regex(
        """https?://[^"'\s<>(){}\[\]]+(?:\.m3u8|\.mpd|\.mp4|\.mkv|\.webm|/master\.txt|/hls\.txt|/playlist\.txt|/index\.txt)[^"'\s<>(){}\[\]]*""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Extracts valid, non-audio/non-subtitle video URLs from raw JSON/HTML/JS response text.
     */
    fun extractMediaUrlsFromText(rawText: String): List<String> {
        if (rawText.isBlank()) return emptyList()
        val unescaped = rawText.replace("\\/", "/")
        return TEXT_MEDIA_URL_REGEX.findAll(unescaped)
            .map { match -> normalizeStreamUrl(match.value.trimEnd(',', ';', '\\')) }
            .filter { isDirectMediaUrl(it) && !isAudioOnlyUrl(it) && !isSubtitlePlaylistUrl(it) }
            .distinct()
            .sortedByDescending { streamQualityScore(it) }
            .toList()
    }
}
