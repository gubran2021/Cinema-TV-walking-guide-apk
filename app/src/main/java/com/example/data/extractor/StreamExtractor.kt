package com.example.data.extractor

import com.example.data.model.ExtractedStreamLink
import com.example.data.model.StreamServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

object StreamExtractor {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 12; Chromecast) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.6099.230 Safari/537.36"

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
     * Inspects a streaming page and attempts to sniff direct .m3u8 or .mp4 streams
     */
    suspend fun sniffDirectStream(embedUrl: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val cleanReferer = NativeStreamSniffer.extractOrigin(embedUrl)?.let { "$it/" } ?: embedUrl
            val request = Request.Builder()
                .url(embedUrl)
                .header("User-Agent", BROWSER_USER_AGENT)
                .header("Referer", cleanReferer)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .build()

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string()?.replace("\\/", "/") ?: return@runCatching null

            // Look for video .m3u8 or .mp4 in page source, ignoring audio-only URLs
            val m3u8Pattern = Pattern.compile("https?://[^\"'\\s]+\\.m3u8[^\"'\\s]*")
            val m3u8Matcher = m3u8Pattern.matcher(body)
            while (m3u8Matcher.find()) {
                val candidate = m3u8Matcher.group(0)?.let { NativeStreamSniffer.normalizeStreamUrl(it) }
                if (candidate != null && !NativeStreamSniffer.isNonVideoStreamUrl(candidate)) {
                    return@runCatching candidate
                }
            }

            val mp4Pattern = Pattern.compile("https?://[^\"'\\s]+\\.mp4[^\"'\\s]*")
            val mp4Matcher = mp4Pattern.matcher(body)
            while (mp4Matcher.find()) {
                val candidate = mp4Matcher.group(0)?.let { NativeStreamSniffer.normalizeStreamUrl(it) }
                if (candidate != null && !NativeStreamSniffer.isNonVideoStreamUrl(candidate)) {
                    return@runCatching candidate
                }
            }

            null
        }.getOrNull()
    }
}
