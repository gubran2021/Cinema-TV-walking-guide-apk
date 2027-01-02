package com.example.data.extractor

import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

import java.util.concurrent.TimeUnit

/**
 * Direct extractor for VidZee streams via core.vidzee.wtf plaintext API (e=0),
 * returning real playable HLS/MP4 URLs with their required Referer/Origin headers.
 */
object VidzeeApiExtractor {

    private const val CORE_BASE_URL = "https://core.vidzee.wtf/streams"
    private const val CORE_ORIGIN = "https://core.vidzee.wtf"
    private const val DEFAULT_REFERER = "https://vidzee.site/"
    private const val DEFAULT_ORIGIN = "https://vidzee.site"
    private const val PLAYER_REFERER = "https://player.vidzee.wtf/"
    private const val PLAYER_ORIGIN = "https://player.vidzee.wtf"
    private const val NGCLOUD_REFERER = "https://vidzee.wtf/"
    private const val NGCLOUD_ORIGIN = "https://vidzee.wtf"
    private val SERVER_SLUGS = listOf("tik", "dcloud", "ipcloud")
    private val moshi = Moshi.Builder().build()
    private val anyAdapter = moshi.adapter(Any::class.java)

    fun extractTmdbInfoFromUrl(url: String): Triple<Int, Int, Int>? {
        if (url.isBlank()) return null
        val tvRegex = Regex("""/tv/(\d+)(?:/(\d+)/(\d+))?""", RegexOption.IGNORE_CASE)
        val tvMatch = tvRegex.find(url)
        if (tvMatch != null) {
            val tmdbId = tvMatch.groupValues[1].toIntOrNull() ?: 0
            val season = tvMatch.groupValues.getOrNull(2)?.toIntOrNull() ?: 1
            val episode = tvMatch.groupValues.getOrNull(3)?.toIntOrNull() ?: 1
            if (tmdbId > 0) return Triple(tmdbId, season, episode)
        }
        val movieRegex = Regex("""/movie/(\d+)""", RegexOption.IGNORE_CASE)
        val movieMatch = movieRegex.find(url)
        if (movieMatch != null) {
            val tmdbId = movieMatch.groupValues[1].toIntOrNull() ?: 0
            if (tmdbId > 0) return Triple(tmdbId, 1, 1)
        }
        return null
    }

    suspend fun extractStreams(
        client: OkHttpClient,
        tmdbId: Int,
        isTv: Boolean,
        season: Int,
        episode: Int,
        userAgent: String
    ): List<SniffedStream> = withContext(Dispatchers.IO) {
        if (tmdbId <= 0) return@withContext emptyList()
        val results = LinkedHashMap<String, SniffedStream>()
        val callClient = client.newBuilder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()

        for (slug in SERVER_SLUGS) {
            val basePath = if (isTv) {
                "$CORE_BASE_URL/tv/$tmdbId/${season.coerceAtLeast(1)}/${episode.coerceAtLeast(1)}"
            } else {
                "$CORE_BASE_URL/movie/$tmdbId"
            }
            val endpoint = "$basePath?s=$slug&e=0"
            val fetched = fetchEndpoint(
                client = callClient,
                endpoint = endpoint,
                userAgent = userAgent,
                targetSeason = if (isTv) season.coerceAtLeast(1) else null,
                targetEpisode = if (isTv) episode.coerceAtLeast(1) else null
            )
            fetched.forEach { stream ->
                val existing = results[stream.streamUrl]
                results[stream.streamUrl] = if (existing != null) {
                    NativeStreamSniffer.mergeBetterStream(existing, stream)
                } else {
                    stream
                }
            }
            // Return immediately once a playable direct media or master playlist is available
            if (results.values.any { NativeStreamSniffer.isMasterM3u8(it.streamUrl) || NativeStreamSniffer.isDirectMediaUrl(it.streamUrl) }) {
                break
            }
        }

        results.values.sortedByDescending { NativeStreamSniffer.streamQualityScore(it.streamUrl) }
    }

    private fun fetchEndpoint(
        client: OkHttpClient,
        endpoint: String,
        userAgent: String,
        targetSeason: Int? = null,
        targetEpisode: Int? = null
    ): List<SniffedStream> {
        val headerPairs = listOf(
            DEFAULT_REFERER to DEFAULT_ORIGIN,
            PLAYER_REFERER to PLAYER_ORIGIN
        )
        for ((referer, origin) in headerPairs) {
            val parsed = runCatching {
                val request = Request.Builder()
                    .url(endpoint)
                    .get()
                    .header("Accept", "application/json, text/plain, */*")
                    .header("Referer", referer)
                    .header("Origin", origin)
                    .header("User-Agent", userAgent)
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use emptyList()
                    val body = response.body?.string()?.trim().orEmpty()
                    if (body.isEmpty() || (!body.startsWith("{") && !body.startsWith("["))) {
                        return@use emptyList()
                    }
                    parseStreamsJson(
                        rawJson = body,
                        userAgent = userAgent,
                        targetSeason = targetSeason,
                        targetEpisode = targetEpisode
                    )
                }
            }.getOrDefault(emptyList())
            if (parsed.isNotEmpty()) return parsed
        }
        return emptyList()
    }

    /**
     * Parses plaintext VidZee JSON responses (supporting top-level objects, arrays,
     * `sources`/`streams`/`data` wrappers, and `url`/`link`/`file`/`src` fields).
     * Encrypted blobs such as `{"c":"..."}` are safely ignored.
     */
    internal fun parseStreamsJson(
        rawJson: String,
        userAgent: String,
        targetSeason: Int? = null,
        targetEpisode: Int? = null
    ): List<SniffedStream> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()

        val found = mutableListOf<SniffedStream>()
        val root = runCatching { anyAdapter.fromJson(trimmed) }.getOrNull() ?: return emptyList()
        when (root) {
            is List<*> -> collectFromList(root, emptyMap(), userAgent, targetSeason, targetEpisode, found)
            is Map<*, *> -> collectFromMap(root, emptyMap(), userAgent, targetSeason, targetEpisode, found)
        }

        return found
            .distinctBy { it.streamUrl }
            .sortedByDescending { NativeStreamSniffer.streamQualityScore(it.streamUrl) }
    }

    private fun extractOptionalInt(value: Any?): Int? = when (value) {
        is Number -> value.toInt()
        is String -> value.trim().toIntOrNull()
        else -> null
    }

    private fun collectFromMap(
        map: Map<*, *>,
        inheritedHeaders: Map<String, String>,
        userAgent: String,
        targetSeason: Int?,
        targetEpisode: Int?,
        out: MutableList<SniffedStream>
    ) {
        // Skip encrypted payload blobs (e=1 fallback)
        if (map.containsKey("c") && map.size <= 2 &&
            !map.containsKey("url") && !map.containsKey("link") && !map.containsKey("sources")
        ) {
            return
        }

        // If a multi-episode payload tags entries with season/episode numbers, match only the requested one
        val entrySeason = extractOptionalInt(map["season"] ?: map["season_number"] ?: map["seasonNumber"])
        val entryEpisode = extractOptionalInt(map["episode"] ?: map["episode_number"] ?: map["episodeNumber"])
        if (targetSeason != null && entrySeason != null && entrySeason != targetSeason) return
        if (targetEpisode != null && entryEpisode != null && entryEpisode != targetEpisode) return

        val mergedHeaders = HashMap<String, String>(inheritedHeaders)
        val headersObj = map["headers"] as? Map<*, *>
        headersObj?.forEach { (k, v) ->
            val key = k?.toString()?.trim().orEmpty()
            val value = v?.toString()?.trim().orEmpty()
            if (key.isNotEmpty() && value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
                mergedHeaders[key] = value
            }
        }

        val directUrlKeys = listOf("url", "link", "file", "src", "streamUrl", "stream", "hls", "videoUrl", "proxyUrl", "source")
        for (key in directUrlKeys) {
            val raw = (map[key] as? String)?.trim().orEmpty()
            val candidateUrl = when {
                raw.startsWith("http://", ignoreCase = true) ||
                    raw.startsWith("https://", ignoreCase = true) ||
                    raw.startsWith("//") -> raw
                raw.startsWith("/m3u8-proxy", ignoreCase = true) ||
                    raw.startsWith("/hls-proxy", ignoreCase = true) ||
                    raw.startsWith("/proxy/m3u8", ignoreCase = true) ||
                    raw.startsWith("/proxy/hls", ignoreCase = true) -> "$CORE_ORIGIN$raw"
                else -> ""
            }
            if (candidateUrl.isNotEmpty()) {
                val normalized = NativeStreamSniffer.normalizeStreamUrl(candidateUrl)
                if (NativeStreamSniffer.isDirectMediaUrl(normalized) &&
                    !NativeStreamSniffer.isAudioOnlyUrl(normalized) &&
                    !NativeStreamSniffer.isSubtitlePlaylistUrl(normalized)
                ) {
                    val effectiveHeaders = HashMap(mergedHeaders)
                    val isNgCloud = normalized.contains("ngcloud.app", ignoreCase = true)
                    val defaultRef = if (isNgCloud) NGCLOUD_REFERER else DEFAULT_REFERER
                    val defaultOrig = if (isNgCloud) NGCLOUD_ORIGIN else DEFAULT_ORIGIN

                    if (isNgCloud) {
                        effectiveHeaders["Referer"] = NGCLOUD_REFERER
                        effectiveHeaders["Origin"] = NGCLOUD_ORIGIN
                    } else {
                        if (effectiveHeaders.keys.none { it.equals("Referer", ignoreCase = true) }) {
                            effectiveHeaders["Referer"] = defaultRef
                        }
                        if (effectiveHeaders.keys.none { it.equals("Origin", ignoreCase = true) }) {
                            val refVal = effectiveHeaders.entries
                                .firstOrNull { it.key.equals("Referer", ignoreCase = true) }
                                ?.value
                                ?: defaultRef
                            effectiveHeaders["Origin"] = NativeStreamSniffer.extractOrigin(refVal) ?: defaultOrig
                        }
                    }
                    out.add(
                        NativeStreamSniffer.buildSniffedStream(
                            streamUrl = normalized,
                            pageUrl = defaultRef,
                            requestHeaders = effectiveHeaders,
                            userAgent = userAgent
                        )
                    )
                }
            }
        }

        val nestedKeys = listOf(
            "sources", "streams", "data", "links", "results", "playlist",
            "servers", "providers", "episodes", "seasons", "items", "media", "files"
        )
        for (key in nestedKeys) {
            when (val nested = map[key]) {
                is List<*> -> collectFromList(nested, mergedHeaders, userAgent, targetSeason, targetEpisode, out)
                is Map<*, *> -> collectFromMap(nested, mergedHeaders, userAgent, targetSeason, targetEpisode, out)
            }
        }
    }

    private fun collectFromList(
        list: List<*>,
        inheritedHeaders: Map<String, String>,
        userAgent: String,
        targetSeason: Int?,
        targetEpisode: Int?,
        out: MutableList<SniffedStream>
    ) {
        for (item in list) {
            if (item is Map<*, *>) {
                collectFromMap(item, inheritedHeaders, userAgent, targetSeason, targetEpisode, out)
            }
        }
    }
}
