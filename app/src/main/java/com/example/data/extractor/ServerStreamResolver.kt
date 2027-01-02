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

    private val BLOCKED_AD_HOSTS = listOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "adservice.google.com", "popads.net", "popcash.net", "propellerads.com",
        "histats.com", "mc.yandex.ru", "adserver.", "adsterra.com",
        "onclickalgo.com", "monetag.com", "exoclick.com", "juicyads.com",
        "effectivegatecpm.com", "highperformanceformat.com", "profitabledisplaynetwork.com"
    )

    private val SPA_EMBED_SERVERS = setOf(
        "vidly", "vidqueen", "cinezo", "vidup", "vidfast",
        "vidy", "vidzee", "vidrock_net", "vidrock_to", "movenerds", "vidlink"
    )

    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(24, 5, TimeUnit.MINUTES))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    val mediaHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(32, 5, TimeUnit.MINUTES))
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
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
        val host = runCatching { URI(url.trim()).host?.lowercase().orEmpty() }.getOrDefault("")
        if (host.isNotEmpty()) {
            if (BLOCKED_AD_HOSTS.any { blocked ->
                    val b = blocked.trimEnd('.')
                    if (blocked.endsWith(".")) host.startsWith(blocked) || host.contains(".$blocked")
                    else host == b || host.endsWith(".$b")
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
            lower.contains("facebook.com/tr")
    }

    fun stripQueryParams(url: String): String {
        return url.trim().substringBefore('?').substringBefore('#')
    }

    fun cleanRefererFor(url: String): String {
        return NativeStreamSniffer.extractOrigin(url)?.let { "$it/" } ?: url
    }

    fun requiresIframeWrapper(serverId: String, embedUrl: String): Boolean {
        if (serverId == "vidly" || serverId == "vidy") return true
        val host = runCatching { URI(embedUrl.trim()).host?.lowercase().orEmpty() }.getOrDefault("")
        return host == "vidly.pro" || host.endsWith(".vidly.pro") ||
            host == "vidy.st" || host.endsWith(".vidy.st")
    }

    fun iframeWrapperBaseUrl(embedUrl: String): String {
        return cleanRefererFor(embedUrl).ifBlank { "https://localhost/" }
    }

    fun buildIframeWrapperHtml(embedUrl: String): String {
        if (!isSafeHttpUrl(embedUrl)) return ""
        val escapedUrl = embedUrl.trim()
            .replace("&", "&amp;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
              <style>
                html, body {
                  margin: 0;
                  padding: 0;
                  width: 100%;
                  height: 100%;
                  background: #000000;
                  overflow: hidden;
                }
                iframe {
                  display: block;
                  width: 100%;
                  height: 100%;
                  border: 0;
                  margin: 0;
                  padding: 0;
                  background: #000000;
                }
              </style>
            </head>
            <body>
              <iframe
                src="$escapedUrl"
                width="100%"
                height="100%"
                frameborder="0"
                allowfullscreen
                allow="autoplay; encrypted-media; picture-in-picture"
              ></iframe>
            </body>
            </html>
        """.trimIndent()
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

        // Skip slow HTML scraping for SPA embed players (including Vidly Pro & Vidy Server)
        // so they open immediately in WebEmbed and intercept real authenticated stream URLs.
        if (server.id !in SPA_EMBED_SERVERS) {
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
        failedDirectUrls: Set<String>,
        failedDirectServerIds: Set<String> = emptySet(),
        allowFallbackForVidly: Boolean = false,
        mimeTypeOverride: String? = null,
        allowChunklistFallback: Boolean = false
    ): StreamResolution.DirectStream? {
        if (serverId.isNotBlank() && serverId in failedDirectServerIds) return null
        val normalized = NativeStreamSniffer.normalizeStreamUrl(rawUrl)
        if (!isSafeHttpUrl(normalized)) return null
        if (isBlockedAdUrl(normalized)) return null
        val baseNormalized = stripQueryParams(normalized)
        if (normalized in failedDirectUrls || baseNormalized in failedDirectUrls) return null
        val hasVerifiedMime = !mimeTypeOverride.isNullOrBlank() &&
            !baseNormalized.lowercase().endsWith(".ts") &&
            !baseNormalized.lowercase().endsWith(".m4s") &&
            !baseNormalized.lowercase().endsWith(".vtt") &&
            !baseNormalized.lowercase().endsWith(".srt")
        if (!hasVerifiedMime && !NativeStreamSniffer.isDirectMediaUrl(normalized)) return null
        if (NativeStreamSniffer.isAudioOnlyUrl(normalized) ||
            NativeStreamSniffer.isSubtitlePlaylistUrl(normalized)
        ) {
            return null
        }

        val lower = NativeStreamSniffer.decodeUrlHints(normalized)
        val isChunklist = lower.contains("chunklist")
        val isLowQualityVariant = Regex("""\b(240|360|480)p?\.m3u8""").containsMatchIn(lower)
        if ((isChunklist && !allowChunklistFallback) || isLowQualityVariant) return null

        // For Vidly Pro, lock onto main/master.m3u8 or master.m3u8 first so secondary playlists
        // never prematurely tear down the WebView before the real master stream loads.
        // Only accept other valid video streams once the caller enables fallback.
        if (serverId == "vidly" && !allowFallbackForVidly &&
            !NativeStreamSniffer.isMainMasterM3u8(normalized)
        ) {
            if (!lower.contains("master.m3u8")) return null
        }

        val sniffed = NativeStreamSniffer.buildSniffedStream(
            streamUrl = normalized,
            pageUrl = pageUrl,
            requestHeaders = requestHeaders,
            userAgent = userAgent,
            mimeTypeOverride = mimeTypeOverride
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
