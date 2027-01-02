package com.example.data.extractor

import com.example.data.model.ExtractedStreamLink
import com.example.data.model.StreamServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

object StreamExtractor {

    private val httpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(20, 5, TimeUnit.MINUTES))
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    /**
     * Extracts and generates all available streaming server links for a movie or TV episode
     */
    fun generateAllServerLinks(
        tmdbId: Int,
        title: String,
        isTv: Boolean,
        season: Int = 1,
        episode: Int = 1,
        favoriteServerId: String? = null
    ): List<ExtractedStreamLink> {
        return StreamServer.orderedWithFavorite(favoriteServerId).map { server ->
            val embedUrl = server.getStreamUrl(tmdbId, season, episode, isTv)
            ExtractedStreamLink(
                serverId = server.id,
                serverName = server.name,
                embedUrl = embedUrl,
                tmdbId = tmdbId,
                title = title,
                isTv = isTv,
                season = season,
                episode = episode
            )
        }
    }

    /**
     * Inspects a streaming page and attempts to sniff direct .m3u8, .mpd, .mp4, or master playlists with high precision
     */
    suspend fun sniffDirectStream(embedUrl: String): String? = withContext(Dispatchers.IO) {
        if (embedUrl.contains("vidzee.", ignoreCase = true)) {
            val info = VidzeeApiExtractor.extractTmdbInfoFromUrl(embedUrl)
            if (info != null) {
                val (tmdbId, season, episode) = info
                val isTv = embedUrl.contains("/tv/", ignoreCase = true)
                val streams = runCatching {
                    VidzeeApiExtractor.extractStreams(
                        client = httpClient,
                        tmdbId = tmdbId,
                        isTv = isTv,
                        season = season,
                        episode = episode,
                        userAgent = BROWSER_USER_AGENT
                    )
                }.getOrDefault(emptyList())
                streams.firstOrNull()?.streamUrl?.let { return@withContext it }
            }
        }
        runCatching {
            val cleanReferer = NativeStreamSniffer.extractOrigin(embedUrl)?.let { "$it/" } ?: embedUrl
            val request = Request.Builder()
                .url(embedUrl)
                .header("User-Agent", BROWSER_USER_AGENT)
                .header("Referer", cleanReferer)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .build()

            val body = httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                response.body?.string()?.replace("\\/", "/") ?: return@runCatching null
            }

            NativeStreamSniffer.extractMediaUrlsFromText(body).firstOrNull()?.let { return@runCatching it }

            // Fallback patterns for difficult and hidden stream URLs
            val patterns = listOf(
                Pattern.compile("https?://[^\"'\\s]+\\.m3u8[^\"'\\s]*", Pattern.CASE_INSENSITIVE),
                Pattern.compile("https?://[^\"'\\s]+/master\\.txt[^\"'\\s]*", Pattern.CASE_INSENSITIVE),
                Pattern.compile("https?://[^\"'\\s]+/hls\\.txt[^\"'\\s]*", Pattern.CASE_INSENSITIVE),
                Pattern.compile("https?://[^\"'\\s]+/playlist\\.txt[^\"'\\s]*", Pattern.CASE_INSENSITIVE),
                Pattern.compile("https?://[^\"'\\s]+\\.mpd[^\"'\\s]*", Pattern.CASE_INSENSITIVE),
                Pattern.compile("https?://[^\"'\\s]+\\.mp4[^\"'\\s]*", Pattern.CASE_INSENSITIVE),
                Pattern.compile("https?://[^\"'\\s]+\\.mkv[^\"'\\s]*", Pattern.CASE_INSENSITIVE)
            )

            val candidates = mutableSetOf<String>()
            for (p in patterns) {
                val matcher = p.matcher(body)
                while (matcher.find()) {
                    matcher.group(0)?.let { raw ->
                        val normalized = NativeStreamSniffer.normalizeStreamUrl(raw)
                        if (NativeStreamSniffer.isDirectMediaUrl(normalized) &&
                            !NativeStreamSniffer.isAudioOnlyUrl(normalized) &&
                            !NativeStreamSniffer.isSubtitlePlaylistUrl(normalized)
                        ) {
                            candidates.add(normalized)
                        }
                    }
                }
            }

            // Return the highest scoring stream candidate
            candidates.maxByOrNull { NativeStreamSniffer.streamQualityScore(it) }
        }.getOrNull()
    }
}
