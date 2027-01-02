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

    private val BLOCKED_AD_HOSTS = listOf(
        "doubleclick", "googlesyndication", "googleadservices", "adservice",
        "popads", "popcash", "propellerads", "histats", "mc.yandex",
        "adserver.", "adsterra", "onclickalgo", "monetag", "exoclick", "juicyads",
        "effectivegatecpm", "highperformanceformat", "profitabledisplaynetwork"
    )

    private val PROXY_HLS_HINTS = listOf(
        "/m3u8-proxy", "/hls-proxy", "/hls_proxy", "/m3u8_proxy",
        "/proxy/m3u8", "/proxy/hls", "format=m3u8", "format=hls",
        "type=m3u8", "type=hls", "mime=application/vnd.apple.mpegurl",
        "mime=application/x-mpegurl", "mime=video", "mime_type=video",
        "content_type=application/vnd.apple.mpegurl", "content_type=application/x-mpegurl"
    )

    private val PROXY_IGNORED_PATHS = listOf(
        "/ts-proxy", "/ts_proxy", "/seg-proxy", "/segment-proxy",
        "/sub-proxy", "/sub_proxy", "/subtitle-proxy", "/vtt-proxy", "/image-proxy"
    )

    internal fun decodeUrlHints(url: String): String {
        return url.lowercase()
            .replace("%252f", "/")
            .replace("%252e", ".")
            .replace("%253a", ":")
            .replace("%253f", "?")
            .replace("%2526", "&")
            .replace("%253d", "=")
            .replace("%2f", "/")
            .replace("%2e", ".")
            .replace("%3a", ":")
            .replace("%3f", "?")
            .replace("%26", "&")
            .replace("%3d", "=")
            .replace("%23", "#")
    }

    private fun isBlockedAdHostOrPath(url: String): Boolean {
        val lower = url.lowercase()
        val host = runCatching { java.net.URI(url.trim()).host?.lowercase().orEmpty() }.getOrDefault("")
        if (host.isNotEmpty()) {
            if (BLOCKED_AD_HOSTS.any { blocked ->
                    val b = blocked.trimEnd('.')
                    if (blocked.endsWith(".")) host.startsWith(blocked) || host.contains(".$blocked")
                    else host == b || host.endsWith(".$b") || host.contains(".$b.")
                }
            ) {
                return true
            }
        }
        val path = lower.substringBefore('?').substringBefore('#')
        return path.contains("/vast/") ||
            path.endsWith("/vast.xml") ||
            path.contains("/vmap/") ||
            path.endsWith("/vmap.xml") ||
            lower.contains("facebook.com/tr") ||
            host.endsWith("analytics.google.com") ||
            host.endsWith("google-analytics.com")
    }

    private fun hasExplicitMediaMarker(decodedLower: String): Boolean {
        return decodedLower.contains(".m3u8") ||
            decodedLower.contains(".mpd") ||
            decodedLower.contains(".mp4") ||
            decodedLower.contains(".mkv") ||
            decodedLower.contains(".webm") ||
            decodedLower.contains("/master.txt") ||
            decodedLower.contains("/hls.txt") ||
            decodedLower.contains("/playlist.txt") ||
            decodedLower.contains("/index.txt") ||
            decodedLower.contains("/manifest.txt") ||
            decodedLower.contains("/stream.txt") ||
            decodedLower.contains("/video.txt") ||
            decodedLower.contains("/main.txt") ||
            decodedLower.contains("/play.txt") ||
            PROXY_HLS_HINTS.any { decodedLower.contains(it) }
    }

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
        val isSubbedVideoMaster = (pathWithoutQuery.endsWith("/master.m3u8") ||
            pathWithoutQuery.endsWith("/master.txt") ||
            lower.contains("type=video") ||
            lower.contains("mime=video")) &&
            !lower.contains("main/subs/") &&
            !lower.contains("/subs/") &&
            !lower.contains("/subtitles/") &&
            !lower.contains("/subtitle/") &&
            !lower.contains("/captions/") &&
            !lower.contains("/caption/") &&
            !lower.contains("er-cc-")
        if (lower.contains("main/subs/") ||
            lower.contains("/subs/") ||
            (lower.contains("/sub/") && !isSubbedVideoMaster) ||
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
        if (isBlockedAdHostOrPath(url)) return false
        val decoded = decodeUrlHints(url)
        if (isAudioOnlyUrl(url) || isAudioOnlyUrl(decoded) ||
            isSubtitlePlaylistUrl(url) || isSubtitlePlaylistUrl(decoded)
        ) {
            return false
        }

        val pathWithoutQuery = lower.substringBefore('?').substringBefore('#')
        if (PROXY_IGNORED_PATHS.any { pathWithoutQuery.contains(it) }) return false
        if (IGNORED_EXTENSIONS.any { pathWithoutQuery.endsWith(it) }) return false

        // Reject proxy URLs whose wrapped target is a segment, subtitle, or image asset
        val query = decoded.substringAfter('?', "")
        if (query.isNotEmpty()) {
            val wrappedTargetPath = runCatching {
                val target = Regex("""(?:^|&)(?:url|src|u)=([^&]+)""").find(query)?.groupValues?.getOrNull(1)
                target?.substringBefore('?')?.substringBefore('#').orEmpty()
            }.getOrDefault("")
            if (wrappedTargetPath.isNotEmpty() && IGNORED_EXTENSIONS.any { wrappedTargetPath.endsWith(it) }) {
                return false
            }
        }

        if (hasExplicitMediaMarker(decoded)) return true

        // Only treat generic /playlist paths as media if they don't look like JSON/API or subtitle endpoints
        if (decoded.contains("/playlist")) {
            val isFalsePlaylist = decoded.contains("/playlists") ||
                decoded.contains("playlist-info") ||
                decoded.contains("playlist_info") ||
                decoded.contains("manifest.json")
            return !isFalsePlaylist && NON_MEDIA_URL_HINTS.none { decoded.contains(it) }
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
        val decoded = decodeUrlHints(url)
        val hasExplicitMediaExt = hasExplicitMediaMarker(decoded)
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
        val decoded = decodeUrlHints(url)
        val path = decoded.substringBefore('?').substringBefore('#')
        return when {
            path.endsWith(".m3u8") || decoded.contains(".m3u8") ||
                decoded.contains("format=hls") || decoded.contains("type=hls") ||
                decoded.contains("format=m3u8") || decoded.contains("type=m3u8") ||
                decoded.contains("/m3u8-proxy") || decoded.contains("/hls-proxy") ||
                decoded.contains("/m3u8_proxy") || decoded.contains("/hls_proxy") ||
                decoded.contains("/proxy/m3u8") || decoded.contains("/proxy/hls") ||
                decoded.contains("application/vnd.apple.mpegurl") ||
                decoded.contains("application/x-mpegurl") ||
                path.endsWith("/master.txt") || decoded.contains("/master.txt") ||
                path.endsWith("/hls.txt") || decoded.contains("/hls.txt") ||
                path.endsWith("/playlist.txt") || decoded.contains("/playlist.txt") ||
                path.endsWith("/index.txt") || decoded.contains("/index.txt") ||
                path.endsWith("/manifest.txt") || decoded.contains("/manifest.txt") ||
                path.endsWith("/stream.txt") || decoded.contains("/stream.txt") ||
                path.endsWith("/video.txt") || decoded.contains("/video.txt") ||
                path.endsWith("/main.txt") || decoded.contains("/main.txt") ||
                path.endsWith("/play.txt") || decoded.contains("/play.txt") ->
                MIME_APPLICATION_M3U8
            path.endsWith(".mpd") || decoded.contains(".mpd") ||
                decoded.contains("format=dash") || decoded.contains("application/dash+xml") ->
                MIME_APPLICATION_MPD
            path.endsWith(".mp4") ->
                MIME_VIDEO_MP4
            path.endsWith(".webm") ->
                MIME_VIDEO_WEBM
            path.endsWith(".mkv") ->
                MIME_VIDEO_MATROSKA
            decoded.contains(".mp4") || decoded.contains("mime_type=video/mp4") || decoded.contains("mime=video/mp4") ->
                MIME_VIDEO_MP4
            decoded.contains(".webm") || decoded.contains("mime_type=video/webm") || decoded.contains("mime=video/webm") ->
                MIME_VIDEO_WEBM
            decoded.contains(".mkv") ->
                MIME_VIDEO_MATROSKA
            else -> null
        }
    }

    fun isMasterM3u8(url: String): Boolean {
        val decoded = decodeUrlHints(url)
        return !isAudioOnlyUrl(url) && !isSubtitlePlaylistUrl(url) && decoded.contains("master.m3u8")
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
        val lower = decodeUrlHints(url)
        val isHls = lower.contains(".m3u8") || lower.contains("format=hls") || lower.contains("type=hls") ||
            lower.contains("format=m3u8") || lower.contains("type=m3u8") ||
            lower.contains("/m3u8-proxy") || lower.contains("/hls-proxy") ||
            lower.contains("/hls.txt") || lower.contains("/playlist.txt") ||
            lower.contains("/index.txt") || lower.contains("/manifest.txt") ||
            lower.contains("/stream.txt") || lower.contains("/video.txt") ||
            lower.contains("/main.txt") || lower.contains("/play.txt")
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
        val secFetchSite = when {
            isNgCloud -> "cross-site"
            !streamOrigin.isNullOrBlank() && !refererOrigin.isNullOrBlank() &&
                streamOrigin.equals(refererOrigin, ignoreCase = true) -> "same-origin"
            else -> "cross-site"
        }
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
                    // Browser client hints required by VidQueen and strict anti-bot CDNs
                    put("Sec-Ch-Ua", "\"Chromium\";v=\"131\", \"Not_A Brand\";v=\"24\", \"Google Chrome\";v=\"131\"")
                    put("Sec-Ch-Ua-Mobile", "?0")
                    put("Sec-Ch-Ua-Platform", "\"Windows\"")
                    put("Sec-Fetch-Dest", "empty")
                    put("Sec-Fetch-Mode", "cors")
                    put("Sec-Fetch-Site", secFetchSite)
                }
                1 -> {
                    // Embed Referer only: avoids CORS Origin mismatches, stale cookies, and Linux TV UA blocks
                    put("Referer", if (isNgCloud) ngCloudReferer else stream.referer)
                    put("User-Agent", fallbackChromeUa)
                }
                2 -> {
                    // Clean embed origin + Fetch metadata + client hints for strict CORS/anti-hotlink CDNs
                    put("User-Agent", fallbackChromeUa)
                    if (isNgCloud) {
                        put("Referer", ngCloudReferer)
                        put("Origin", ngCloudOrigin)
                    } else if (!refererOrigin.isNullOrBlank()) {
                        put("Referer", "$refererOrigin/")
                        put("Origin", refererOrigin)
                    }
                    put("Sec-Ch-Ua", "\"Chromium\";v=\"131\", \"Not_A Brand\";v=\"24\", \"Google Chrome\";v=\"131\"")
                    put("Sec-Ch-Ua-Mobile", "?0")
                    put("Sec-Ch-Ua-Platform", "\"Windows\"")
                    put("Sec-Fetch-Dest", "empty")
                    put("Sec-Fetch-Mode", "cors")
                    put("Sec-Fetch-Site", secFetchSite)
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
        userAgent: String,
        mimeTypeOverride: String? = null
    ): SniffedStream {
        val normalizedStreamUrl = normalizeStreamUrl(streamUrl)
        val normalizedFallbackReferer = extractOrigin(pageUrl)?.let { "$it/" } ?: when {
            pageUrl.contains("vidzee.site", ignoreCase = true) -> "https://vidzee.site/"
            pageUrl.contains("vidqueen.st", ignoreCase = true) -> "https://vidqueen.st/"
            pageUrl.contains("cinezo.live", ignoreCase = true) -> "https://player.cinezo.live/"
            pageUrl.contains("vidup.to", ignoreCase = true) -> "https://vidup.to/"
            pageUrl.contains("vidfast.vc", ignoreCase = true) -> "https://player.vidfast.vc/"
            pageUrl.contains("vidy.st", ignoreCase = true) -> "https://vidy.st/"
            pageUrl.contains("vidrock.net", ignoreCase = true) -> "https://vidrock.net/"
            pageUrl.contains("vidrock.to", ignoreCase = true) -> "https://vidrock.to/"
            pageUrl.contains("movenerds.space", ignoreCase = true) -> "https://movenerds.space/"
            pageUrl.contains("vidlink.pro", ignoreCase = true) -> "https://vidlink.pro/"
            pageUrl.contains("vidly.pro", ignoreCase = true) -> "https://vidly.pro/"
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
            mimeType = mimeTypeOverride?.takeIf { it.isNotBlank() } ?: detectMimeType(normalizedStreamUrl),
            hasRealRequestHeaders = hasRealHeaders,
            hasExplicitOrigin = headerOrigin != null
        )
    }

    private val TEXT_MEDIA_URL_REGEX = Regex(
        """(?:https?:)?//[^"'\s<>(){}\[\]]+(?:\.m3u8|%2em3u8|\.mpd|%2empd|\.mp4|%2emp4|\.mkv|%2emkv|\.webm|%2ewebm|/master\.txt|/hls\.txt|/playlist\.txt|/index\.txt|/manifest\.txt|/stream\.txt|/video\.txt|/main\.txt|/play\.txt|/m3u8-proxy|/hls-proxy|/m3u8_proxy|/hls_proxy|/proxy/m3u8|/proxy/hls|format=hls|format=m3u8|type=hls|type=m3u8|mime_type=video)[^"'\s<>(){}\[\]]*""",
        RegexOption.IGNORE_CASE
    )

    private val RELATIVE_PROXY_URL_REGEX = Regex(
        """/(?:m3u8-proxy|hls-proxy|m3u8_proxy|hls_proxy|proxy/m3u8|proxy/hls)\?[^"'\s<>(){}\[\]]+""",
        RegexOption.IGNORE_CASE
    )

    private val ENCODED_MEDIA_URL_REGEX = Regex(
        """https?%3a%2f%2f[^"'\s<>(){}\[\]]+(?:\.m3u8|%2em3u8|\.mpd|%2empd|\.mp4|%2emp4|/m3u8-proxy|/hls-proxy)[^"'\s<>(){}\[\]]*""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Extracts valid, non-audio/non-subtitle video URLs from raw JSON/HTML/JS response text.
     * Resolves protocol-relative and relative proxy URLs against [baseUrl] when provided.
     */
    fun extractMediaUrlsFromText(rawText: String, baseUrl: String? = null): List<String> {
        if (rawText.isBlank()) return emptyList()
        val unescaped = rawText
            .replace("\\/", "/")
            .replace("\\u002F", "/", ignoreCase = true)
            .replace("\\u0026", "&", ignoreCase = true)
            .replace("\\u003D", "=", ignoreCase = true)
            .replace("\\u003F", "?", ignoreCase = true)
            .replace("\\u003A", ":", ignoreCase = true)
            .replace("\\x2F", "/", ignoreCase = true)
            .replace("\\x26", "&", ignoreCase = true)
            .replace("\\x3D", "=", ignoreCase = true)
            .replace("\\x3F", "?", ignoreCase = true)
            .replace("\\x3A", ":", ignoreCase = true)

        val baseOrigin = baseUrl?.takeIf { it.isNotBlank() }?.let { extractOrigin(it) }
        val candidates = linkedSetOf<String>()
        for (match in TEXT_MEDIA_URL_REGEX.findAll(unescaped)) {
            val cleaned = normalizeStreamUrl(match.value.trimEnd(',', ';', '\\', '.'))
            if (isDirectMediaUrl(cleaned) && !isAudioOnlyUrl(cleaned) && !isSubtitlePlaylistUrl(cleaned)) {
                candidates.add(cleaned)
            }
        }
        if (!baseOrigin.isNullOrBlank()) {
            for (match in RELATIVE_PROXY_URL_REGEX.findAll(unescaped)) {
                val raw = match.value.trimEnd(',', ';', '\\', '.')
                val absolute = "$baseOrigin$raw"
                val alreadyAbsolute = candidates.any { it.contains(raw, ignoreCase = true) }
                if (!alreadyAbsolute && isDirectMediaUrl(absolute) && !isAudioOnlyUrl(absolute) && !isSubtitlePlaylistUrl(absolute)) {
                    candidates.add(absolute)
                }
            }
        }
        // Only fall back to standalone percent-encoded URLs (not already captured inside a proxy URL)
        for (match in ENCODED_MEDIA_URL_REGEX.findAll(unescaped)) {
            val decodedUrl = runCatching {
                java.net.URLDecoder.decode(match.value.trimEnd(',', ';', '\\'), "UTF-8")
            }.getOrNull() ?: continue
            val cleaned = normalizeStreamUrl(decodedUrl)
            val alreadyWrapped = candidates.any { it.contains(match.value, ignoreCase = true) }
            if (!alreadyWrapped && isDirectMediaUrl(cleaned) && !isAudioOnlyUrl(cleaned) && !isSubtitlePlaylistUrl(cleaned)) {
                candidates.add(cleaned)
            }
        }
        return candidates
            .sortedByDescending { streamQualityScore(it) }
            .toList()
    }
}
