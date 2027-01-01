package com.example.data.extractor

import com.example.data.model.PlayerSession
import com.example.data.model.StreamResolution
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.net.URI
import java.util.concurrent.TimeUnit

object ServerStreamResolver {

    const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private val BLOCKED_AD_DOMAINS = listOf(
        "doubleclick", "googlesyndication", "googleadservices", "adservice",
        "popads", "popcash", "propellerads", "histats", "analytics",
        "yandex", "facebook.com/tr", "mc.yandex", "vast", "vmap", "adserver",
        "adsterra", "onclickalgo", "monetag", "exoclick", "juicyads"
    )

    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun isSafeHttpUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return false
        }
        return runCatching {
            val uri = URI(trimmed)
            val host = uri.host?.trim().orEmpty()
            host.isNotEmpty() && !trimmed.contains('\r') && !trimmed.contains('\n')
        }.getOrDefault(false)
    }

    fun isBlockedAdUrl(url: String): Boolean {
        val lower = url.lowercase()
        return BLOCKED_AD_DOMAINS.any { lower.contains(it) }
    }

    fun cleanRefererFor(url: String): String {
        return NativeStreamSniffer.extractOrigin(url)?.let { "$it/" } ?: url
    }

    suspend fun resolve(session: PlayerSession): StreamResolution = withContext(Dispatchers.IO) {
        val custom = session.customUrl?.trim().orEmpty()
        if (custom.isNotEmpty()) {
            val normalized = NativeStreamSniffer.normalizeStreamUrl(custom)
            val referer = cleanRefererFor(normalized)
            return@withContext if (isSafeHttpUrl(normalized) &&
                NativeStreamSniffer.isDirectMediaUrl(normalized) &&
                normalized !in session.failedDirectUrls
            ) {
                val headers = buildBaseHeaders(referer, USER_AGENT)
                StreamResolution.DirectStream(
                    streamUrl = normalized,
                    headers = headers,
                    serverName = "رابط مخصص",
                    serverId = "custom",
                    referer = referer,
                    mimeType = NativeStreamSniffer.detectMimeType(normalized)
                )
            } else {
                StreamResolution.WebEmbed(
                    embedUrl = normalized,
                    referer = referer,
                    serverName = "رابط مخصص",
                    serverId = "custom"
                )
            }
        }

        val server = session.activeServer
        if (server == null || session.tmdbId <= 0) {
            return@withContext StreamResolution.WebEmbed(
                embedUrl = "",
                referer = "",
                serverName = server?.name ?: "سيرفر",
                serverId = server?.id ?: ""
            )
        }

        val embedUrl = server.getStreamUrl(
            tmdbId = session.tmdbId,
            season = session.season,
            episode = session.episode,
            isTv = session.isTv
        )
        val cleanReferer = cleanRefererFor(embedUrl)

        // VidZee has a fast plaintext JSON API that bypasses SPA embed stalls
        if (server.id == "vidzee") {
            val apiStreams = runCatching {
                VidzeeApiExtractor.extractStreams(
                    client = httpClient,
                    tmdbId = session.tmdbId,
                    isTv = session.isTv,
                    season = session.season,
                    episode = session.episode,
                    userAgent = USER_AGENT
                )
            }.getOrDefault(emptyList())

            val best = apiStreams.firstOrNull {
                isSafeHttpUrl(it.streamUrl) && it.streamUrl !in session.failedDirectUrls
            }
            if (best != null) {
                val headers = NativeStreamSniffer.buildRequestHeaders(
                    stream = best,
                    headerFallbackLevel = 0,
                    cookieHeader = null,
                    fallbackChromeUa = USER_AGENT
                )
                return@withContext StreamResolution.DirectStream(
                    streamUrl = best.streamUrl,
                    headers = headers,
                    serverName = server.name,
                    serverId = server.id,
                    referer = headers["Referer"] ?: cleanReferer,
                    mimeType = best.mimeType ?: NativeStreamSniffer.detectMimeType(best.streamUrl)
                )
            }
        }

        // Vidly Pro and modern SPA servers load streams dynamically inside WebView
        if (server.id != "vidly" && server.id != "vidqueen" && server.id != "cinezo") {
            val sniffed = StreamExtractor.sniffDirectStream(embedUrl)
            if (sniffed != null &&
                isSafeHttpUrl(sniffed) &&
                sniffed !in session.failedDirectUrls
            ) {
                val headers = buildBaseHeaders(cleanReferer, USER_AGENT)
                return@withContext StreamResolution.DirectStream(
                    streamUrl = sniffed,
                    headers = headers,
                    serverName = server.name,
                    serverId = server.id,
                    referer = cleanReferer,
                    mimeType = NativeStreamSniffer.detectMimeType(sniffed)
                )
            }
        }

        StreamResolution.WebEmbed(
            embedUrl = embedUrl,
            referer = cleanReferer,
            serverName = server.name,
            serverId = server.id
        )
    }

    fun buildFallbackWebResolution(session: PlayerSession): StreamResolution.WebEmbed {
        val custom = session.customUrl?.trim().orEmpty()
        if (custom.isNotEmpty()) {
            val normalized = NativeStreamSniffer.normalizeStreamUrl(custom)
            return StreamResolution.WebEmbed(
                embedUrl = normalized,
                referer = cleanRefererFor(normalized),
                serverName = "رابط مخصص",
                serverId = "custom"
            )
        }
        val server = session.activeServer
        val embedUrl = server?.getStreamUrl(
            tmdbId = session.tmdbId,
            season = session.season,
            episode = session.episode,
            isTv = session.isTv
        ).orEmpty()
        return StreamResolution.WebEmbed(
            embedUrl = embedUrl,
            referer = cleanRefererFor(embedUrl),
            serverName = server?.name ?: "سيرفر",
            serverId = server?.id.orEmpty()
        )
    }

    fun buildInterceptedDirectResolution(
        rawUrl: String,
        requestHeaders: Map<String, String>?,
        cookieHeader: String?,
        pageUrl: String,
        serverName: String,
        serverId: String,
        userAgent: String,
        failedDirectUrls: Set<String>
    ): StreamResolution.DirectStream? {
        val normalized = NativeStreamSniffer.normalizeStreamUrl(rawUrl)
        if (!isSafeHttpUrl(normalized)) return null
        if (normalized in failedDirectUrls) return null
        if (!NativeStreamSniffer.isDirectMediaUrl(normalized)) return null
        if (NativeStreamSniffer.isAudioOnlyUrl(normalized) ||
            NativeStreamSniffer.isSubtitlePlaylistUrl(normalized)
        ) {
            return null
        }

        val lower = normalized.lowercase()
        val isChunklist = lower.contains("chunklist")
        val isLowQualityVariant = Regex("""\b(240|360|480)p?\.m3u8""").containsMatchIn(lower)
        if (isChunklist || isLowQualityVariant) return null

        // For Vidly Pro, prefer master playlist (main/master.m3u8) over variant playlists
        if (serverId == "vidly" && !NativeStreamSniffer.isMainMasterM3u8(normalized)) {
            val isExplicitHls = lower.contains("master.m3u8") || lower.contains(".m3u8")
            if (!isExplicitHls) return null
        }

        val sniffed = NativeStreamSniffer.buildSniffedStream(
            streamUrl = normalized,
            pageUrl = pageUrl,
            requestHeaders = requestHeaders,
            userAgent = userAgent
        )
        val headers = NativeStreamSniffer.buildRequestHeaders(
            stream = sniffed,
            headerFallbackLevel = 0,
            cookieHeader = cookieHeader,
            fallbackChromeUa = userAgent
        )
        return StreamResolution.DirectStream(
            streamUrl = sniffed.streamUrl,
            headers = headers,
            serverName = serverName,
            serverId = serverId,
            referer = headers["Referer"] ?: cleanRefererFor(pageUrl),
            mimeType = sniffed.mimeType ?: NativeStreamSniffer.detectMimeType(sniffed.streamUrl)
        )
    }

    private fun buildBaseHeaders(referer: String, userAgent: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        map["User-Agent"] = userAgent
        if (referer.isNotBlank()) {
            map["Referer"] = referer
            NativeStreamSniffer.extractOrigin(referer)?.let { origin ->
                map["Origin"] = origin
            }
        }
        return map
    }
}
