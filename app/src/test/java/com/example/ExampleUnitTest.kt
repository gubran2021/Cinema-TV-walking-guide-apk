package com.example

import com.example.data.extractor.NativeStreamSniffer
import com.example.data.extractor.StreamExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun testServerLinksGeneration() {
        val tmdbId = 1515392
        val links = StreamExtractor.generateAllServerLinks(
            tmdbId = tmdbId,
            title = "Test Movie",
            isTv = false
        )

        assertEquals(11, links.size)
        assertFalse(links.any {
            it.embedUrl.contains("vidstuck") ||
                it.embedUrl.contains("vixcloud") ||
                it.embedUrl.contains("vidplayz") ||
                it.embedUrl.contains("vidsrc") ||
                it.embedUrl.contains("xpass")
        })

        assertEquals("vidly", links[0].serverId)
        assertEquals("vidqueen", links[1].serverId)
        assertEquals("cinezo", links[2].serverId)
        assertEquals("vidup", links[3].serverId)
        assertEquals("vidlink", links.last().serverId)

        val vidfast = links.find { it.serverName.contains("VidFast", ignoreCase = true) }
        assertTrue(vidfast != null)
        assertEquals("https://player.vidfast.vc/movie/$tmdbId", vidfast?.embedUrl)

        val vidzee = links.find { it.serverId == "vidzee" }
        assertTrue(vidzee != null)
        assertEquals("https://vidzee.site/embed/movie/$tmdbId?autoplay=true", vidzee?.embedUrl)

        val cinezo = links.find { it.serverId == "cinezo" }
        assertTrue(cinezo != null)
        val expectedCinezoParams = "autoplay=false&poster=true&chromecast=true&servericon=true&setting=true&pip=true&font=Roboto&fontcolor=6f63ff&fontsize=20&opacity=0.5&primarycolor=e8b86d&secondarycolor=0a0a12&iconcolor=ffffff"
        assertEquals("https://player.cinezo.live/embed/movie/$tmdbId?$expectedCinezoParams", cinezo?.embedUrl)
    }

    @Test
    fun testTvShowsServerLinksGeneration() {
        val tmdbId = 94605
        val season = 2
        val episode = 5
        val links = StreamExtractor.generateAllServerLinks(
            tmdbId = tmdbId,
            title = "Arcane",
            isTv = true,
            season = season,
            episode = episode
        )

        assertEquals(11, links.size)

        val vidfast = links.find { it.serverName.contains("VidFast", ignoreCase = true) }
        assertEquals("https://player.vidfast.vc/tv/$tmdbId/$season/$episode", vidfast?.embedUrl)

        val vidzee = links.find { it.serverId == "vidzee" }
        assertEquals("https://vidzee.site/embed/tv/$tmdbId/$season/$episode?autoplay=true", vidzee?.embedUrl)

        val expectedCinezoParams = "autoplay=false&poster=true&chromecast=true&servericon=true&setting=true&pip=true&font=Roboto&fontcolor=6f63ff&fontsize=20&opacity=0.5&primarycolor=e8b86d&secondarycolor=0a0a12&iconcolor=ffffff"
        val cinezoTv = links.find { it.serverId == "cinezo" }
        assertEquals("https://player.cinezo.live/embed/tv/$tmdbId/$season/$episode?$expectedCinezoParams", cinezoTv?.embedUrl)

        val cinezoServer = com.example.data.model.StreamServer.findById("cinezo")
        assertEquals(
            "https://player.cinezo.live/embed/anime/$tmdbId/$episode?$expectedCinezoParams",
            cinezoServer?.getStreamUrl(tmdbId = tmdbId, season = season, episode = episode, isTv = true, isAnime = true)
        )
    }

    @Test
    fun testFavoriteServerOrderingAndExtraction() {
        val preferred = com.example.data.model.StreamServer.resolvePreferredServer("vidzee")
        assertEquals("vidzee", preferred.id)

        val ordered = com.example.data.model.StreamServer.orderedWithFavorite("vidrock_to")
        assertEquals(11, ordered.size)
        assertEquals("vidrock_to", ordered.first().id)

        val extractedMovie = StreamExtractor.generateAllServerLinks(
            tmdbId = 1515392,
            title = "Movie",
            isTv = false,
            favoriteServerId = "vidfast"
        )
        assertEquals("vidfast", extractedMovie.first().serverId)
        assertTrue(extractedMovie.first().serverName.contains("VidFast", ignoreCase = true))

        val fallback = com.example.data.model.StreamServer.resolvePreferredServer("non_existent_id")
        assertEquals(com.example.data.model.StreamServer.DEFAULT_SERVER.id, fallback.id)
    }

    @Test
    fun testNativeStreamSnifferDetection() {
        assertTrue(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/stream/master.m3u8?token=abc"))
        assertTrue(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/video/movie.mp4"))
        assertTrue(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/dash/manifest.mpd"))

        assertFalse(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/stream/segment_01.ts"))
        assertFalse(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/assets/player.js?v=2"))
        assertFalse(NativeStreamSniffer.isDirectMediaUrl("https://doubleclick.net/vast/video.mp4"))
        assertFalse(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/hls/audio.m3u8"))
        assertFalse(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/hls/audio/128k/index.m3u8"))
        assertFalse(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/stream.m4a"))
        assertFalse(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/audio-en.m3u8"))

        assertTrue(NativeStreamSniffer.isAudioOnlyUrl("https://cdn.example.com/hls/audio.m3u8"))
        assertTrue(NativeStreamSniffer.isAudioOnlyUrl("https://cdn.example.com/hls/audio/128k/index.m3u8"))
        assertTrue(NativeStreamSniffer.isAudioOnlyUrl("https://cdn.example.com/stream.mp3"))
        assertFalse(NativeStreamSniffer.isAudioOnlyUrl("https://cdn.example.com/stream/master.m3u8"))
        assertFalse(NativeStreamSniffer.isAudioOnlyUrl("https://cdn.example.com/video/movie.mp4"))
        assertFalse(NativeStreamSniffer.isAudioOnlyUrl("https://cdn.example.com/movie-dual-audio/index.m3u8"))
        assertFalse(NativeStreamSniffer.isAudioOnlyUrl("https://cdn.example.com/movie_multi_audio/playlist.m3u8"))
        assertTrue(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/movie-dual-audio/index.m3u8"))

        val vidzeeSniffed = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://cdn.example.com/vidzee/index.m3u8",
            pageUrl = "https://vidzee.site/embed/movie/1515392?autoplay=true",
            requestHeaders = mapOf("Origin" to "null", "Referer" to "null"),
            userAgent = "TestUA"
        )
        assertEquals("https://vidzee.site/", vidzeeSniffed.referer)
        assertEquals("https://vidzee.site", vidzeeSniffed.origin)

        val cinezoSniffed = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://cdn.example.com/cinezo/master.m3u8",
            pageUrl = "https://player.cinezo.live/embed/movie/1515392?autoplay=true&poster=true&font=Roboto",
            requestHeaders = null,
            userAgent = "TestUA"
        )
        assertEquals("https://player.cinezo.live/", cinezoSniffed.referer)
        assertEquals("https://player.cinezo.live", cinezoSniffed.origin)

        assertTrue(NativeStreamSniffer.isMasterM3u8("https://cdn.example.com/hls/master.m3u8?token=xyz"))
        assertFalse(NativeStreamSniffer.isMasterM3u8("https://cdn.example.com/hls/1080p.m3u8"))
        val masterScore = NativeStreamSniffer.streamQualityScore("https://cdn.example.com/hls/master.m3u8")
        assertTrue(masterScore > NativeStreamSniffer.streamQualityScore("https://cdn.example.com/hls/master.txt"))
        assertTrue(masterScore > NativeStreamSniffer.streamQualityScore("https://cdn.example.com/dash/manifest.mpd"))
        assertTrue(masterScore > NativeStreamSniffer.streamQualityScore("https://cdn.example.com/video/4k.mp4"))
        assertTrue(masterScore > NativeStreamSniffer.streamQualityScore("https://cdn.example.com/hls/1080p.m3u8"))

        assertEquals(
            "application/x-mpegURL",
            NativeStreamSniffer.detectMimeType("https://cdn.example.com/master.m3u8")
        )
        assertEquals(
            "video/mp4",
            NativeStreamSniffer.detectMimeType("https://cdn.example.com/film.mp4")
        )
        assertEquals(
            "application/dash+xml",
            NativeStreamSniffer.detectMimeType("https://cdn.example.com/manifest.mpd")
        )
    }

    @Test
    fun testAiErrorFormatting() {
        val appCheckMsg = com.example.util.NetworkErrorFormatter.sanitizeMessage(
            "HTTP 403: App Check token is invalid",
            "fallback"
        )
        assertTrue(appCheckMsg.contains("App Check"))

        val quotaMsg = com.example.util.NetworkErrorFormatter.sanitizeMessage(
            "HTTP 429 RESOURCE_EXHAUSTED quota exceeded",
            "fallback"
        )
        assertTrue(quotaMsg.contains("الحد") || quotaMsg.contains("حد الاستخدام"))
    }

    @Test
    fun testStreamHeaderMergingAndMimeDetection() {
        val url = "https://cdn.example.com/stream/master.m3u8?token=abc"
        val fromJsHook = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "  https:\\/\\/cdn.example.com\\/stream\\/master.m3u8?token=abc  ",
            pageUrl = "https://embed.example.com/movie/123",
            requestHeaders = null,
            userAgent = "TV-UA"
        )
        assertEquals(url, fromJsHook.streamUrl)
        assertFalse(fromJsHook.hasRealRequestHeaders)

        val fromNetwork = NativeStreamSniffer.buildSniffedStream(
            streamUrl = url,
            pageUrl = "https://embed.example.com/movie/123",
            requestHeaders = mapOf(
                "Referer" to "https://real-iframe.example.net/",
                "Origin" to "https://real-iframe.example.net",
                "User-Agent" to "Chrome-UA"
            ),
            userAgent = "TV-UA"
        )
        assertTrue(fromNetwork.hasRealRequestHeaders)

        val merged = NativeStreamSniffer.mergeBetterStream(fromJsHook, fromNetwork)
        assertEquals("https://real-iframe.example.net/", merged.referer)
        assertEquals("https://real-iframe.example.net", merged.origin)
        assertEquals("Chrome-UA", merged.userAgent)
        assertTrue(merged.hasRealRequestHeaders)

        // Do not blindly overwrite real headers with empty JS headers
        val unchanged = NativeStreamSniffer.mergeBetterStream(merged, fromJsHook)
        assertEquals("https://real-iframe.example.net/", unchanged.referer)

        // Generic /playlist without .m3u8 or format=hls should not force HLS MIME
        assertNull(NativeStreamSniffer.detectMimeType("https://cdn.example.com/playlist/video123"))
        assertEquals(
            "https://cdn.example.com:8443",
            NativeStreamSniffer.extractOrigin("https://cdn.example.com:8443/hls/master.m3u8")
        )
    }

    @Test
    fun testStreamQualityScoringFor2kAndMuxedStreams() {
        val scoreMaster = NativeStreamSniffer.streamQualityScore("https://cdn.example.com/hls/master.m3u8")
        val score2kHls = NativeStreamSniffer.streamQualityScore("https://cdn.example.com/hls/1440p.m3u8")
        val score1080MuxedHls = NativeStreamSniffer.streamQualityScore("https://cdn.example.com/hls/s1080p-v1-a1.m3u8")
        val score1080MuxedMp4 = NativeStreamSniffer.streamQualityScore("https://cdn.example.com/video/s1080p-v1-a1.mp4")
        assertTrue(scoreMaster > score2kHls)
        assertTrue(score2kHls > score1080MuxedHls)
        assertTrue(score1080MuxedHls > score1080MuxedMp4)
        assertTrue(NativeStreamSniffer.is2kUrl("https://cdn.example.com/hls/qhd/index.m3u8"))
        assertFalse(NativeStreamSniffer.is2kUrl("https://cdn.example.com/hls/720p.m3u8?token=abc2k9def"))
    }

    @Test
    fun testStreamRecoveryHeaderLadderAndMasterTxtMime() {
        // /master.txt must resolve to HLS MIME while generic /playlist/id remains null
        assertEquals(
            "application/x-mpegURL",
            NativeStreamSniffer.detectMimeType("https://cdn.example.com/hls/master.txt?token=abc")
        )
        assertNull(NativeStreamSniffer.detectMimeType("https://cdn.example.com/playlist/video123"))

        // False-positive playlist endpoints must be rejected
        assertFalse(NativeStreamSniffer.isDirectMediaUrl("https://embed.example.com/playlists"))
        assertFalse(NativeStreamSniffer.isDirectMediaUrl("https://embed.example.com/playlist_info?id=1"))
        assertFalse(NativeStreamSniffer.isDirectMediaUrl("https://embed.example.com/playlist/manifest.json"))
        assertTrue(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/hls/playlist?token=xyz"))

        // hasExplicitOrigin tracks whether Chromium actually sent an Origin header
        val withoutOrigin = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://cdn.example.com/hls/master.m3u8",
            pageUrl = "https://embed.example.com/movie/10",
            requestHeaders = mapOf("Referer" to "https://inner.example.net/"),
            userAgent = "TV-UA"
        )
        assertTrue(withoutOrigin.hasRealRequestHeaders)
        assertFalse(withoutOrigin.hasExplicitOrigin)

        val withOrigin = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://cdn.example.com/hls/master.m3u8",
            pageUrl = "https://embed.example.com/movie/10",
            requestHeaders = mapOf(
                "Referer" to "https://inner.example.net/embed/10",
                "Origin" to "https://inner.example.net"
            ),
            userAgent = "TV-UA"
        )
        assertTrue(withOrigin.hasExplicitOrigin)
        val upgraded = NativeStreamSniffer.mergeBetterStream(withoutOrigin, withOrigin)
        assertTrue(upgraded.hasExplicitOrigin)
        assertEquals("https://inner.example.net", upgraded.origin)

        // Verify 5-level header fallback ladder covers captured, referer-only, CORS origin, self-origin, and bare
        val chromeUa = "Chrome-UA"
        val lvl0 = NativeStreamSniffer.buildRequestHeaders(withOrigin, 0, "sid=123", chromeUa)
        val lvl1 = NativeStreamSniffer.buildRequestHeaders(withOrigin, 1, "sid=123", chromeUa)
        val lvl2 = NativeStreamSniffer.buildRequestHeaders(withOrigin, 2, "sid=123", chromeUa)
        val lvl3 = NativeStreamSniffer.buildRequestHeaders(withOrigin, 3, "sid=123", chromeUa)
        val lvl4 = NativeStreamSniffer.buildRequestHeaders(withOrigin, 4, "sid=123", chromeUa)

        assertEquals("https://inner.example.net/embed/10", lvl0["Referer"])
        assertEquals("https://inner.example.net", lvl0["Origin"])
        assertEquals("sid=123", lvl0["Cookie"])
        assertEquals("TV-UA", lvl0["User-Agent"])

        assertEquals("https://inner.example.net/embed/10", lvl1["Referer"])
        assertNull(lvl1["Origin"])
        assertNull(lvl1["Cookie"])
        assertEquals(chromeUa, lvl1["User-Agent"])

        assertEquals("https://inner.example.net/", lvl2["Referer"])
        assertEquals("https://inner.example.net", lvl2["Origin"])
        assertEquals("cors", lvl2["Sec-Fetch-Mode"])

        assertEquals("https://cdn.example.com/", lvl3["Referer"])
        assertEquals("https://cdn.example.com", lvl3["Origin"])

        assertNull(lvl4["Referer"])
        assertNull(lvl4["Origin"])
        assertNull(lvl4["Cookie"])
        assertEquals(chromeUa, lvl4["User-Agent"])
    }

    @Test
    fun testVidlyProShowsOnlySingleMainMasterM3u8() {
        val mainMasterNoHeaders = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://api.rousav.tech/main/master.m3u8?token=old",
            pageUrl = "https://vidly.pro/movie/12345",
            requestHeaders = null,
            userAgent = "TestUA"
        )
        val mainMasterWithHeaders = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://api.rousav.tech/main/master.m3u8?token=fresh",
            pageUrl = "https://vidly.pro/movie/12345",
            requestHeaders = mapOf(
                "Referer" to "https://vidly.pro/",
                "Origin" to "https://vidly.pro"
            ),
            userAgent = "TestUA"
        )
        val subtitlePlaylist = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://api.rousav.tech/main/subs/er-cc-1/index.m3u8",
            pageUrl = "https://vidly.pro/movie/12345",
            requestHeaders = null,
            userAgent = "TestUA"
        )
        val variantPlaylist = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://api.rousav.tech/main/1080p/index.m3u8",
            pageUrl = "https://vidly.pro/movie/12345",
            requestHeaders = null,
            userAgent = "TestUA"
        )
        val otherHostMaster = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://other.cdn.example/master.m3u8",
            pageUrl = "https://vidly.pro/movie/12345",
            requestHeaders = null,
            userAgent = "TestUA"
        )
        val audioOnly = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://api.rousav.tech/main/audio/en/index.m3u8",
            pageUrl = "https://vidly.pro/movie/12345",
            requestHeaders = null,
            userAgent = "TestUA"
        )

        assertTrue(NativeStreamSniffer.isSubtitlePlaylistUrl(subtitlePlaylist.streamUrl))
        assertFalse(NativeStreamSniffer.isDirectMediaUrl(subtitlePlaylist.streamUrl))
        assertTrue(NativeStreamSniffer.isMainMasterM3u8(mainMasterWithHeaders.streamUrl))
        assertFalse(NativeStreamSniffer.isMainMasterM3u8(variantPlaylist.streamUrl))
        assertFalse(NativeStreamSniffer.isMainMasterM3u8(otherHostMaster.streamUrl))
        assertFalse(NativeStreamSniffer.isMainMasterM3u8(subtitlePlaylist.streamUrl))
        assertFalse(NativeStreamSniffer.isMainMasterM3u8("https://api.rousav.tech/main/master.m3u8.bak"))

        val all = listOf(
            subtitlePlaylist,
            variantPlaylist,
            otherHostMaster,
            audioOnly,
            mainMasterNoHeaders,
            mainMasterWithHeaders
        )
        val vidlyFiltered = NativeStreamSniffer.filterStreamsForServer(all, onlyMainMaster = true)
        assertEquals(listOf(mainMasterWithHeaders), vidlyFiltered)

        // When no main/master.m3u8 is present (or after it failed), keep valid video fallbacks instead of returning empty
        val withoutMainMaster = listOf(subtitlePlaylist, variantPlaylist, otherHostMaster, audioOnly)
        val vidlyFallback = NativeStreamSniffer.filterStreamsForServer(withoutMainMaster, onlyMainMaster = true)
        assertEquals(listOf(otherHostMaster, variantPlaylist), vidlyFallback)

        // Proxy URL containing encoded main/master.m3u8 must match while .bak stays rejected
        assertTrue(
            NativeStreamSniffer.isMainMasterM3u8(
                "https://vidly.pro/proxy?url=https%3A%2F%2Fapi.rousav.tech%2Fmain%2Fmaster.m3u8%3Ftoken%3Dabc"
            )
        )

        val forcedMainMaster = NativeStreamSniffer.filterStreamsForServer(all, onlyMainMaster = false)
        assertEquals(listOf(mainMasterWithHeaders), forcedMainMaster)
        assertTrue(
            NativeStreamSniffer.streamQualityScore(mainMasterWithHeaders.streamUrl) >
                NativeStreamSniffer.streamQualityScore(otherHostMaster.streamUrl)
        )

        val nonRousavMainMaster = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://other.cdn.example/main/master.m3u8?token=fresh",
            pageUrl = "https://vidly.pro/movie/12345",
            requestHeaders = mapOf("Referer" to "https://vidly.pro/", "Origin" to "https://vidly.pro"),
            userAgent = "TestUA"
        )
        assertTrue(NativeStreamSniffer.isPrimaryRousavMainMaster(mainMasterNoHeaders.streamUrl))
        assertFalse(NativeStreamSniffer.isPrimaryRousavMainMaster(nonRousavMainMaster.streamUrl))
        assertTrue(
            NativeStreamSniffer.isPrimaryRousavMainMaster(
                "https://vidly.pro/proxy?url=https%3A%2F%2Fapi.rousav.tech%2Fmain%2Fmaster.m3u8%3Ftoken%3Dabc"
            )
        )
        assertEquals(
            listOf(mainMasterNoHeaders),
            NativeStreamSniffer.filterStreamsForServer(listOf(nonRousavMainMaster, mainMasterNoHeaders), onlyMainMaster = false)
        )
        assertTrue(
            NativeStreamSniffer.streamQualityScore(mainMasterNoHeaders.streamUrl) >
                NativeStreamSniffer.streamQualityScore(nonRousavMainMaster.streamUrl)
        )
    }

    @Test
    fun testVidlyProAllowsOnlyDiscoveredStreams() {
        val primaryRousav = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://api.rousav.tech/main/master.m3u8?token=fresh",
            pageUrl = "https://vidly.pro/movie/12345",
            requestHeaders = mapOf("Referer" to "https://vidly.pro/"),
            userAgent = "TestUA"
        )
        val secondaryVariant = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://api.rousav.tech/main/1080p/index.m3u8",
            pageUrl = "https://vidly.pro/movie/12345",
            requestHeaders = null,
            userAgent = "TestUA"
        )
        val audioOnly = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://api.rousav.tech/main/audio/en/index.m3u8",
            pageUrl = "https://vidly.pro/movie/12345",
            requestHeaders = null,
            userAgent = "TestUA"
        )
        val subtitleOnly = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://api.rousav.tech/main/subs/er-cc-1/index.m3u8",
            pageUrl = "https://vidly.pro/movie/12345",
            requestHeaders = null,
            userAgent = "TestUA"
        )
        val undiscoveredUrl = "https://vidly.pro/movie/12345"

        // Empty discovered list blocks everything on Vidly Pro
        assertFalse(
            NativeStreamSniffer.isAllowedDiscoveredStream(
                streamUrl = primaryRousav.streamUrl,
                discoveredStreams = emptyList(),
                vidlyProOnly = true
            )
        )

        val discovered = listOf(primaryRousav, secondaryVariant, audioOnly, subtitleOnly)

        // Primary discovered link is allowed; secondary, audio, subtitle, and undiscovered links are rejected
        assertTrue(
            NativeStreamSniffer.isAllowedDiscoveredStream(
                streamUrl = primaryRousav.streamUrl,
                discoveredStreams = discovered,
                vidlyProOnly = true
            )
        )
        assertFalse(
            NativeStreamSniffer.isAllowedDiscoveredStream(
                streamUrl = secondaryVariant.streamUrl,
                discoveredStreams = discovered,
                vidlyProOnly = true
            )
        )
        assertFalse(
            NativeStreamSniffer.isAllowedDiscoveredStream(
                streamUrl = audioOnly.streamUrl,
                discoveredStreams = discovered,
                vidlyProOnly = true
            )
        )
        assertFalse(
            NativeStreamSniffer.isAllowedDiscoveredStream(
                streamUrl = subtitleOnly.streamUrl,
                discoveredStreams = discovered,
                vidlyProOnly = true
            )
        )
        assertFalse(
            NativeStreamSniffer.isAllowedDiscoveredStream(
                streamUrl = undiscoveredUrl,
                discoveredStreams = discovered,
                vidlyProOnly = true
            )
        )

        // After primary fails, fallback discovered video stream is allowed, while undiscovered stays rejected
        assertTrue(
            NativeStreamSniffer.isAllowedDiscoveredStream(
                streamUrl = secondaryVariant.streamUrl,
                discoveredStreams = discovered,
                vidlyProOnly = true,
                failedUrls = setOf(primaryRousav.streamUrl)
            )
        )
        assertFalse(
            NativeStreamSniffer.isAllowedDiscoveredStream(
                streamUrl = undiscoveredUrl,
                discoveredStreams = discovered,
                vidlyProOnly = true,
                failedUrls = setOf(primaryRousav.streamUrl)
            )
        )

        // Non-Vidly Pro servers still allow non-audio/non-subtitle streams
        assertTrue(
            NativeStreamSniffer.isAllowedDiscoveredStream(
                streamUrl = undiscoveredUrl,
                discoveredStreams = emptyList(),
                vidlyProOnly = false
            )
        )
    }

    @Test
    fun testShouldSniffRequestAcceptsExplicitMediaWithJsonAcceptHeader() {
        val jsonAccept = mapOf("Accept" to "application/json, text/plain, */*")
        assertTrue(
            NativeStreamSniffer.shouldSniffRequest(
                "https://api.rousav.tech/main/master.m3u8?token=abc",
                "GET",
                jsonAccept
            )
        )
        assertTrue(
            NativeStreamSniffer.shouldSniffRequest(
                "https://cdn.example.com/movie/index.mpd",
                "GET",
                jsonAccept
            )
        )
        assertFalse(
            NativeStreamSniffer.shouldSniffRequest(
                "https://api.example.com/playlist?id=123",
                "GET",
                jsonAccept
            )
        )
        assertFalse(
            NativeStreamSniffer.shouldSniffRequest(
                "https://api.rousav.tech/main/subs/er-cc-1/index.m3u8",
                "GET",
                jsonAccept
            )
        )
        assertFalse(
            NativeStreamSniffer.shouldSniffRequest(
                "https://api.rousav.tech/main/master.m3u8",
                "GET",
                mapOf("Accept" to "text/html")
            )
        )
        assertTrue(
            NativeStreamSniffer.shouldSniffRequest(
                "https://cdn.example.com/stream?format=hls&id=1",
                "GET",
                jsonAccept
            )
        )
    }

    @Test
    fun testVidQueenUrlsAndHlsTxtDetection() {
        val vidqueen = com.example.data.model.StreamServer.findById("vidqueen")
        assertEquals(
            "https://vidqueen.st/embed/movie/12345?autoplay=true",
            vidqueen?.getStreamUrl(tmdbId = 12345, isTv = false)
        )
        assertEquals(
            "https://vidqueen.st/embed/tv/94605/2/5?autoplay=true",
            vidqueen?.getStreamUrl(tmdbId = 94605, season = 2, episode = 5, isTv = true)
        )

        assertTrue(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/stream/hls.txt"))
        assertTrue(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/stream/playlist.txt?t=1"))
        assertEquals(
            "application/x-mpegURL",
            NativeStreamSniffer.detectMimeType("https://cdn.example.com/stream/hls.txt")
        )
        assertFalse(NativeStreamSniffer.isDirectMediaUrl("https://example.com/robots.txt"))
    }

    @Test
    fun testVidzeeApiExtractorJsonParsing() {
        val sampleJson = """
            {
              "sources": [
                {
                  "url": "https://cdn1.1shows.app/movie/master.m3u8?token=xyz",
                  "headers": {
                    "Referer": "https://vidzee.site/"
                  }
                },
                {
                  "link": "https://cdn2.example.com/movie/audio.m3u8"
                },
                {
                  "file": "https://cdn3.example.com/main/subs/er-cc-1/index.m3u8"
                },
                {
                  "src": "https://cdn4.example.com/movie/1080p.mp4"
                }
              ]
            }
        """.trimIndent()

        val parsed = com.example.data.extractor.VidzeeApiExtractor.parseStreamsJson(
            rawJson = sampleJson,
            userAgent = "Chrome-UA"
        )
        assertEquals(2, parsed.size)
        assertEquals("https://cdn1.1shows.app/movie/master.m3u8?token=xyz", parsed[0].streamUrl)
        assertEquals("https://vidzee.site/", parsed[0].referer)
        assertEquals("https://vidzee.site", parsed[0].origin)
        assertEquals("https://cdn4.example.com/movie/1080p.mp4", parsed[1].streamUrl)

        val encryptedBlob = """{"c":"aGVsbG8gd29ybGQ="}"""
        assertTrue(
            com.example.data.extractor.VidzeeApiExtractor.parseStreamsJson(
                rawJson = encryptedBlob,
                userAgent = "Chrome-UA"
            ).isEmpty()
        )
    }

    @Test
    fun testVidzeeNgCloudStreamHeadersAndUrlParsing() {
        val movieInfo = com.example.data.extractor.VidzeeApiExtractor.extractTmdbInfoFromUrl(
            "https://vidzee.site/embed/movie/550"
        )
        assertNotNull(movieInfo)
        assertEquals(550, movieInfo?.first)
        assertEquals(1, movieInfo?.second)
        assertEquals(1, movieInfo?.third)

        val tvInfo = com.example.data.extractor.VidzeeApiExtractor.extractTmdbInfoFromUrl(
            "https://vidzee.site/embed/tv/1399/2/7"
        )
        assertNotNull(tvInfo)
        assertEquals(1399, tvInfo?.first)
        assertEquals(2, tvInfo?.second)
        assertEquals(7, tvInfo?.third)

        // ngcloud.app responses from core.vidzee.wtf API
        val ngCloudJson = """
            {
              "language": "Auto",
              "url": "https://cdn.ngcloud.app/movie/abc123xyz/bigtits.m3u8",
              "headers": {}
            }
        """.trimIndent()
        val parsed = com.example.data.extractor.VidzeeApiExtractor.parseStreamsJson(
            rawJson = ngCloudJson,
            userAgent = "Chrome-UA"
        )
        assertEquals(1, parsed.size)
        assertEquals("https://cdn.ngcloud.app/movie/abc123xyz/bigtits.m3u8", parsed[0].streamUrl)
        assertEquals("https://vidzee.wtf/", parsed[0].referer)
        assertEquals("https://vidzee.wtf", parsed[0].origin)

        // NativeStreamSniffer.buildRequestHeaders must keep https://vidzee.wtf/ referer across all fallback levels
        val ngStream = parsed[0]
        val lvl0 = NativeStreamSniffer.buildRequestHeaders(ngStream, 0, null, "Chrome-UA")
        val lvl1 = NativeStreamSniffer.buildRequestHeaders(ngStream, 1, null, "Chrome-UA")
        val lvl2 = NativeStreamSniffer.buildRequestHeaders(ngStream, 2, null, "Chrome-UA")
        val lvl3 = NativeStreamSniffer.buildRequestHeaders(ngStream, 3, null, "Chrome-UA")
        val lvl4 = NativeStreamSniffer.buildRequestHeaders(ngStream, 4, null, "Chrome-UA")

        assertEquals("https://vidzee.wtf/", lvl0["Referer"])
        assertEquals("https://vidzee.wtf/", lvl1["Referer"])
        assertEquals("https://vidzee.wtf/", lvl2["Referer"])
        assertEquals("https://vidzee.wtf/", lvl3["Referer"])
        assertEquals("https://vidzee.wtf/", lvl4["Referer"])
    }

    @Test
    fun testServerStreamResolverFilteringAndHeaders() {
        val resolver = com.example.data.extractor.ServerStreamResolver
        assertTrue(resolver.isSafeHttpUrl("https://cdn.example.com/main/master.m3u8?token=1"))
        assertFalse(resolver.isSafeHttpUrl("javascript:alert(1)"))
        assertFalse(resolver.isSafeHttpUrl("file:///etc/passwd"))
        assertFalse(resolver.isSafeHttpUrl("https://cdn.example.com/a\r\nb"))

        assertTrue(resolver.isBlockedAdUrl("https://doubleclick.net/vast/ad.mp4"))
        assertTrue(resolver.isBlockedAdUrl("https://popads.net/script.js"))
        assertFalse(resolver.isBlockedAdUrl("https://api.rousav.tech/main/master.m3u8"))

        val rejectedAudio = resolver.buildInterceptedDirectResolution(
            rawUrl = "https://cdn.example.com/main/audio/en/index.m3u8",
            requestHeaders = mapOf("Referer" to "https://vidly.pro/"),
            cookieHeader = null,
            pageUrl = "https://vidly.pro/movie/12345",
            serverName = "Vidly Pro",
            serverId = "vidly",
            userAgent = "Chrome-UA",
            failedDirectUrls = emptySet()
        )
        assertNull(rejectedAudio)

        val rejectedSubtitle = resolver.buildInterceptedDirectResolution(
            rawUrl = "https://api.rousav.tech/main/subs/er-cc-1/index.m3u8",
            requestHeaders = null,
            cookieHeader = null,
            pageUrl = "https://vidly.pro/movie/12345",
            serverName = "Vidly Pro",
            serverId = "vidly",
            userAgent = "Chrome-UA",
            failedDirectUrls = emptySet()
        )
        assertNull(rejectedSubtitle)

        val rejectedLowRes = resolver.buildInterceptedDirectResolution(
            rawUrl = "https://cdn.example.com/stream/480p.m3u8",
            requestHeaders = null,
            cookieHeader = null,
            pageUrl = "https://vidqueen.st/embed/movie/12345",
            serverName = "VidQueen",
            serverId = "vidqueen",
            userAgent = "Chrome-UA",
            failedDirectUrls = emptySet()
        )
        assertNull(rejectedLowRes)

        val failedUrl = "https://api.rousav.tech/main/master.m3u8?token=bad"
        assertNull(
            resolver.buildInterceptedDirectResolution(
                rawUrl = failedUrl,
                requestHeaders = null,
                cookieHeader = null,
                pageUrl = "https://vidly.pro/movie/12345",
                serverName = "Vidly Pro",
                serverId = "vidly",
                userAgent = "Chrome-UA",
                failedDirectUrls = setOf(failedUrl)
            )
        )

        val valid = resolver.buildInterceptedDirectResolution(
            rawUrl = "https://api.rousav.tech/main/master.m3u8?token=good",
            requestHeaders = mapOf(
                "Referer" to "https://vidly.pro/",
                "Origin" to "https://vidly.pro"
            ),
            cookieHeader = "cf=ok",
            pageUrl = "https://vidly.pro/movie/12345",
            serverName = "Vidly Pro",
            serverId = "vidly",
            userAgent = "Chrome-UA",
            failedDirectUrls = emptySet()
        )
        assertNotNull(valid)
        assertEquals("https://api.rousav.tech/main/master.m3u8?token=good", valid?.streamUrl)
        assertEquals("https://vidly.pro/", valid?.headers?.get("Referer"))
        assertEquals("https://vidly.pro", valid?.headers?.get("Origin"))
        assertEquals("cf=ok", valid?.headers?.get("Cookie"))
        assertEquals("application/x-mpegURL", valid?.mimeType)

        // Legitimate URLs with substrings like "vast" or "analytics" in tokens/paths must NOT be blocked
        assertFalse(resolver.isBlockedAdUrl("https://cdn.example.com/hls/master.m3u8?token=abc_vast_123"))
        assertFalse(resolver.isBlockedAdUrl("https://vidy.st/api/analytics_state?id=550"))
        assertTrue(resolver.isBlockedAdUrl("https://ads.example.com/vast/preroll.xml"))
        assertTrue(resolver.isBlockedAdUrl("https://sub.popads.net/ad.js"))

        // Tokenized URLs sharing the same base path as a failed URL must be rejected
        val failedBase = resolver.stripQueryParams(failedUrl)
        assertNull(
            resolver.buildInterceptedDirectResolution(
                rawUrl = "$failedBase?token=brand_new_token",
                requestHeaders = null,
                cookieHeader = null,
                pageUrl = "https://vidly.pro/movie/12345",
                serverName = "Vidly Pro",
                serverId = "vidly",
                userAgent = "Chrome-UA",
                failedDirectUrls = setOf(failedBase)
            )
        )

        // Once a server fails direct ExoPlayer playback, keep it in WebEmbed instead of looping
        assertNull(
            resolver.buildInterceptedDirectResolution(
                rawUrl = "https://cdn.example.com/vidy/master.m3u8?t=1",
                requestHeaders = null,
                cookieHeader = null,
                pageUrl = "https://vidy.st/movie/12345?autoplay=true",
                serverName = "Vidy Server",
                serverId = "vidy",
                userAgent = "Chrome-UA",
                failedDirectUrls = emptySet(),
                failedDirectServerIds = setOf("vidy")
            )
        )

        // Vidy Server uses official vidy.st embed URLs with autoplay=true
        val vidy = com.example.data.model.StreamServer.findById("vidy")
        assertEquals(
            "https://vidy.st/movie/12345?autoplay=true",
            vidy?.getStreamUrl(tmdbId = 12345, isTv = false)
        )
        assertEquals(
            "https://vidy.st/tv/94605/2/5?autoplay=true",
            vidy?.getStreamUrl(tmdbId = 94605, season = 2, episode = 5, isTv = true)
        )
    }

    @Test
    fun testIframeWrapperForVidlyAndVidy() {
        val resolver = com.example.data.extractor.ServerStreamResolver
        assertTrue(resolver.requiresIframeWrapper("vidly", "https://vidly.pro/movie/550"))
        assertTrue(resolver.requiresIframeWrapper("vidy", "https://vidy.st/movie/550?autoplay=true"))
        assertTrue(resolver.requiresIframeWrapper("custom", "https://vidly.pro/tv/1399/1/1"))
        assertFalse(resolver.requiresIframeWrapper("vidzee", "https://vidzee.site/embed/movie/550"))

        assertEquals("https://vidly.pro/", resolver.iframeWrapperBaseUrl("https://vidly.pro/movie/550"))
        assertEquals("https://vidy.st/", resolver.iframeWrapperBaseUrl("https://vidy.st/movie/550?autoplay=true"))

        val html = resolver.buildIframeWrapperHtml("https://vidly.pro/movie/550?a=1&b=2")
        assertTrue(html.contains("<iframe"))
        assertTrue(html.contains("src=\"https://vidly.pro/movie/550?a=1&amp;b=2\""))
        assertTrue(html.contains("width=\"100%\""))
        assertTrue(html.contains("height=\"100%\""))
        assertTrue(html.contains("frameborder=\"0\""))
        assertTrue(html.contains("allowfullscreen"))
        assertTrue(html.contains("allow=\"autoplay; encrypted-media; picture-in-picture\""))

        val vidly = com.example.data.model.StreamServer.findById("vidly")
        assertEquals(
            "https://vidly.pro/anime/mal/12345/2/sub",
            vidly?.getStreamUrl(tmdbId = 12345, season = 1, episode = 2, isTv = true, isAnime = true)
        )

        val unsafe = resolver.buildIframeWrapperHtml("javascript:alert(1)")
        assertEquals("", unsafe)
    }

    @Test
    fun testOnlineSubtitleUrlBuilding() {
        val service = com.example.data.subtitle.OnlineSubtitleService
        assertEquals(
            "https://opensubtitles-v3.strem.io/subtitles/movie/tt0137523.json",
            service.buildOpenSubtitlesUrl("tt0137523", isTv = false)
        )
        assertEquals(
            "https://opensubtitles-v3.strem.io/subtitles/series/tt0944947:2:5.json",
            service.buildOpenSubtitlesUrl("  tt0944947  ", isTv = true, season = 2, episode = 5)
        )
        assertEquals(
            "https://opensubtitles-v3.strem.io/subtitles/series/tt0944947:1:1.json",
            service.buildOpenSubtitlesUrl("tt0944947", isTv = true, season = 0, episode = -1)
        )
        assertNull(service.buildOpenSubtitlesUrl("12345", isTv = false))
        assertNull(service.buildOpenSubtitlesUrl("ttabc", isTv = false))
        assertNull(service.buildOpenSubtitlesUrl("", isTv = true))
    }

    @Test
    fun testOnlineSubtitleJsonParsingAndSorting() {
        val service = com.example.data.subtitle.OnlineSubtitleService
        val json = """
            {
              "subtitles": [
                {
                  "id": "fr1",
                  "url": "https://subs.example.com/fr.srt",
                  "lang": "fra",
                  "label": "French BluRay"
                },
                {
                  "id": "en1",
                  "url": "https://subs.example.com/en.srt",
                  "lang": "eng",
                  "label": "English HI"
                },
                {
                  "id": "ar1",
                  "url": "https://subs.example.com/ar1.srt",
                  "lang": "ara",
                  "label": "Arabic Sync"
                },
                {
                  "id": "ar_dup",
                  "url": "https://subs.example.com/ar1.srt",
                  "lang": "ar",
                  "label": "Duplicate URL"
                },
                {
                  "id": "unsafe",
                  "url": "javascript:alert(1)",
                  "lang": "ara"
                },
                {
                  "id": "ar2",
                  "url": "https://subs.example.com/ar2.srt",
                  "lang": "ar-SA"
                }
              ]
            }
        """.trimIndent()

        val tracks = service.parseOpenSubtitlesJson(json)
        assertEquals(4, tracks.size)
        assertTrue(tracks[0].isArabic)
        assertTrue(tracks[1].isArabic)
        assertEquals("العربية (1) • Arabic Sync", tracks[0].label)
        assertEquals("العربية (2) • OpenSubtitles", tracks[1].label)
        assertEquals("eng", tracks[2].language)
        assertEquals("fra", tracks[3].language)
    }

    @Test
    fun testSubtitleSrtAndVttParsingAndActiveCueLookup() {
        val service = com.example.data.subtitle.OnlineSubtitleService
        val srt = "\uFEFF" + """
            1
            00:00:01,500 --> 00:00:04,000
            <i>مرحبا</i> {\an8}بكم
            في &quot;السينما&quot;

            2
            00:00:05,000 --> 00:00:07,250
            السطر الثاني &amp; الأخير
        """.trimIndent()

        val srtCues = service.parseSubtitleContent(srt)
        assertEquals(2, srtCues.size)
        assertEquals(1500L, srtCues[0].startMs)
        assertEquals(4000L, srtCues[0].endMs)
        assertEquals("مرحبا بكم\nفي \"السينما\"", srtCues[0].text)
        assertEquals("السطر الثاني & الأخير", srtCues[1].text)

        val vtt = """
            WEBVTT

            NOTE header comment

            00:02.100 --> 00:04.500 align:start
            <b>First VTT line</b>
            Second line
        """.trimIndent()

        val vttCues = service.parseSubtitleContent(vtt)
        assertEquals(1, vttCues.size)
        assertEquals(2100L, vttCues[0].startMs)
        assertEquals(4500L, vttCues[0].endMs)
        assertEquals("First VTT line\nSecond line", vttCues[0].text)

        // Binary search lookup with gaps and sync offset
        assertEquals(srtCues[0], service.findActiveCue(srtCues, 2000L))
        assertNull(service.findActiveCue(srtCues, 4500L))
        assertEquals(srtCues[1], service.findActiveCue(srtCues, 6000L))
        // Offset +1000ms delays subtitle display (at 2000ms targetMs is 1000ms -> null; at 3000ms targetMs is 2000ms -> cue 0)
        assertNull(service.findActiveCue(srtCues, 2000L, offsetMs = 1000L))
        assertEquals(srtCues[0], service.findActiveCue(srtCues, 3000L, offsetMs = 1000L))
        // Offset -500ms advances subtitle display (at 4500ms targetMs is 5000ms -> cue 1)
        assertEquals(srtCues[1], service.findActiveCue(srtCues, 4500L, offsetMs = -500L))
    }

    @Test
    fun testArabicTrackDetectionAndSubtitleDefaults() {
        assertTrue(com.example.ui.screens.isArabicTrackMetadata("ar", null))
        assertTrue(com.example.ui.screens.isArabicTrackMetadata("ara", null))
        assertTrue(com.example.ui.screens.isArabicTrackMetadata("ar-SA", null))
        assertTrue(com.example.ui.screens.isArabicTrackMetadata("ar_EG", null))
        assertTrue(com.example.ui.screens.isArabicTrackMetadata(null, "Arabic (Dolby)"))
        assertTrue(com.example.ui.screens.isArabicTrackMetadata("und", "العربية"))
        assertTrue(com.example.ui.screens.isArabicTrackMetadata("und", "مدبلج عربي"))
        assertTrue(com.example.ui.screens.isArabicTrackMetadata(null, "Audio [AR]"))

        assertFalse(com.example.ui.screens.isArabicTrackMetadata("en", "English"))
        assertFalse(com.example.ui.screens.isArabicTrackMetadata("en-US", "Standard Audio"))
        assertFalse(com.example.ui.screens.isArabicTrackMetadata("ja", "Japanese"))
        assertFalse(com.example.ui.screens.isArabicTrackMetadata(null, "Paranormal Audio"))

        assertEquals(36, com.example.data.subtitle.SubtitleStylePrefs.DEFAULT_FONT_SIZE_SP)
        assertEquals(0.0f, com.example.data.subtitle.SubtitleStylePrefs.DEFAULT_BG_OPACITY, 0.001f)
    }

    @Test
    fun testSeekbarThumbOffsetClampingAndDirection() {
        val trackWidth = 1000f
        val thumbSize = 40f

        val start = com.example.ui.screens.computeSeekbarThumbOffsetPx(0f, trackWidth, thumbSize)
        val quarter = com.example.ui.screens.computeSeekbarThumbOffsetPx(0.25f, trackWidth, thumbSize)
        val middle = com.example.ui.screens.computeSeekbarThumbOffsetPx(0.5f, trackWidth, thumbSize)
        val end = com.example.ui.screens.computeSeekbarThumbOffsetPx(1f, trackWidth, thumbSize)

        assertEquals(0, start)
        assertEquals(240, quarter)
        assertEquals(480, middle)
        assertEquals(960, end)
        assertTrue(start < quarter && quarter < middle && middle < end)

        // Out-of-bounds progress stays clamped inside the visible track line
        assertEquals(0, com.example.ui.screens.computeSeekbarThumbOffsetPx(-0.5f, trackWidth, thumbSize))
        assertEquals(960, com.example.ui.screens.computeSeekbarThumbOffsetPx(1.5f, trackWidth, thumbSize))

        // Tiny track never produces negative offset
        assertEquals(0, com.example.ui.screens.computeSeekbarThumbOffsetPx(0.8f, 10f, 40f))
    }

    @Test
    fun testServerAutoSwitchTimeoutAndRotation() {
        assertEquals(35_000L, com.example.ui.screens.SERVER_LOAD_TIMEOUT_MS)

        // Advances sequentially from current server and wraps around
        assertEquals(1, com.example.ui.screens.resolveNextServerIndex(0, 4, setOf(0)))
        assertEquals(2, com.example.ui.screens.resolveNextServerIndex(1, 4, setOf(0, 1)))
        assertEquals(0, com.example.ui.screens.resolveNextServerIndex(3, 4, setOf(3)))
        assertEquals(1, com.example.ui.screens.resolveNextServerIndex(0, 4, setOf(3, 0)))

        // Stops once all servers have been tried
        assertNull(com.example.ui.screens.resolveNextServerIndex(2, 4, setOf(0, 1, 2, 3)))
        assertNull(com.example.ui.screens.resolveNextServerIndex(0, 1, setOf(0)))
        assertNull(com.example.ui.screens.resolveNextServerIndex(0, 0, emptySet()))
    }

    @Test
    fun testVideoQualityLabelFormatting() {
        assertEquals("4K (2160p)", com.example.ui.screens.formatVideoQualityLabel(2160))
        assertEquals("2K (1440p)", com.example.ui.screens.formatVideoQualityLabel(1440))
        assertEquals("1080p", com.example.ui.screens.formatVideoQualityLabel(1080))
        assertEquals("720p", com.example.ui.screens.formatVideoQualityLabel(720))
        assertEquals("480p", com.example.ui.screens.formatVideoQualityLabel(480))
    }

    @Test
    fun testSubtitleTimingMatchScoring() {
        val service = com.example.data.subtitle.OnlineSubtitleService
        val movieDurationMs = 90L * 60_000L // 90 minutes

        val syncedCues = (0 until 400).map { i ->
            val start = 30_000L + i * 13_000L
            com.example.data.subtitle.SubtitleCue(start, start + 2_500L, "سطر $i")
        } // ends around ~87m12s (fits 90m movie perfectly)

        val overshootCues = (0 until 400).map { i ->
            val start = 60_000L + i * 15_000L
            com.example.data.subtitle.SubtitleCue(start, start + 2_500L, "سطر $i")
        } // ends around ~101m (mismatched cut/FPS)

        val forcedCues = listOf(
            com.example.data.subtitle.SubtitleCue(120_000L, 123_000L, "بعد يومين"),
            com.example.data.subtitle.SubtitleCue(3_600_000L, 3_603_000L, "لندن")
        )

        val syncedScore = service.scoreTimingMatch(syncedCues, movieDurationMs)
        val overshootScore = service.scoreTimingMatch(overshootCues, movieDurationMs)
        val forcedScore = service.scoreTimingMatch(forcedCues, movieDurationMs)

        assertTrue(syncedScore > overshootScore)
        assertTrue(syncedScore > forcedScore)
    }

    @Test
    fun testAllServersExtractionAndFallback() {
        val rawJson = """
            {
              "sources": [
                {"file": "https:\/\/cdn.example.com\/subtitles\/ar.vtt"},
                {"file": "https:\/\/cdn.example.com\/audio\/en\/index.m3u8"},
                {"file": "https:\/\/cdn.example.com\/video\/1080p.m3u8?token=xyz"},
                {"file": "https:\/\/api.rousav.tech\/main\/master.m3u8?token=best"}
              ]
            }
        """.trimIndent()
        val extracted = NativeStreamSniffer.extractMediaUrlsFromText(rawJson)
        assertEquals(
            listOf(
                "https://api.rousav.tech/main/master.m3u8?token=best",
                "https://cdn.example.com/video/1080p.m3u8?token=xyz"
            ),
            extracted
        )

        assertTrue(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/stream?type=hls&id=5"))
        assertTrue(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/stream?mime_type=video/mp4"))
        assertEquals(
            "application/x-mpegURL",
            NativeStreamSniffer.detectMimeType("https://cdn.example.com/stream?type=hls&id=5")
        )

        val resolver = com.example.data.extractor.ServerStreamResolver
        val nonMasterUrl = "https://cdn.example.com/hls/playlist.m3u8?token=123"
        assertNull(
            resolver.buildInterceptedDirectResolution(
                rawUrl = nonMasterUrl,
                requestHeaders = mapOf("Referer" to "https://vidly.pro/"),
                cookieHeader = null,
                pageUrl = "https://vidly.pro/movie/550",
                serverName = "Vidly Pro",
                serverId = "vidly",
                userAgent = "Chrome-UA",
                failedDirectUrls = emptySet(),
                allowFallbackForVidly = false
            )
        )
        val fallbackDirect = resolver.buildInterceptedDirectResolution(
            rawUrl = nonMasterUrl,
            requestHeaders = mapOf("Referer" to "https://vidly.pro/"),
            cookieHeader = null,
            pageUrl = "https://vidly.pro/movie/550",
            serverName = "Vidly Pro",
            serverId = "vidly",
            userAgent = "Chrome-UA",
            failedDirectUrls = emptySet(),
            allowFallbackForVidly = true
        )
        assertNotNull(fallbackDirect)
        assertEquals(nonMasterUrl, fallbackDirect?.streamUrl)

        assertTrue(
            com.example.ui.screens.shouldRetryDirectStreamHeaders(
                errorCode = androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                httpStatusCode = 403,
                currentLevel = 0,
                maxLevel = 4
            )
        )
        assertFalse(
            com.example.ui.screens.shouldRetryDirectStreamHeaders(
                errorCode = androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                httpStatusCode = 404,
                currentLevel = 0,
                maxLevel = 4
            )
        )
        assertFalse(
            com.example.ui.screens.shouldRetryDirectStreamHeaders(
                errorCode = androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                httpStatusCode = 403,
                currentLevel = 4,
                maxLevel = 4
            )
        )
    }

    @Test
    fun testCinezoAndVidzeeProxyAndMimeExtraction() {
        val encodedProxy = "https://proxy.example.com/m3u8-proxy?url=https%3A%2F%2Fcdn.cinezo.live%2Fvideo%2Fmaster%2Em3u8%3Ftoken%3Dabc_vast_123"
        assertTrue(NativeStreamSniffer.isDirectMediaUrl(encodedProxy))
        assertTrue(NativeStreamSniffer.shouldSniffRequest(encodedProxy, "GET", mapOf("Accept" to "application/json, */*")))
        assertEquals("application/x-mpegURL", NativeStreamSniffer.detectMimeType(encodedProxy))

        val tsProxy = "https://proxy.example.com/ts-proxy?url=https%3A%2F%2Fcdn.cinezo.live%2Fseg01.ts"
        assertFalse(NativeStreamSniffer.isDirectMediaUrl(tsProxy))

        val subProxy = "https://proxy.example.com/sub-proxy?url=https%3A%2F%2Fcdn.cinezo.live%2Far.vtt"
        assertFalse(NativeStreamSniffer.isDirectMediaUrl(subProxy))

        val wrappedTs = "https://proxy.example.com/m3u8-proxy?url=https%3A%2F%2Fcdn.cinezo.live%2Fseg01.ts"
        assertFalse(NativeStreamSniffer.isDirectMediaUrl(wrappedTs))

        val wrappedJson = """
            {"hls":"https:\u002F\u002Fproxy.example.com\u002Fhls-proxy?url=https%3A%2F%2Fcdn.example.com%2Fmaster.m3u8\u0026sig=1"}
        """.trimIndent()
        val extracted = NativeStreamSniffer.extractMediaUrlsFromText(wrappedJson)
        assertEquals(1, extracted.size)
        assertTrue(extracted[0].contains("/hls-proxy?url="))

        val resolver = com.example.data.extractor.ServerStreamResolver
        val extensionlessCinezo = "https://edge.cinezo.live/v1/stream/987654"
        assertNull(
            resolver.buildInterceptedDirectResolution(
                rawUrl = extensionlessCinezo,
                requestHeaders = mapOf("Referer" to "https://player.cinezo.live/"),
                cookieHeader = null,
                pageUrl = "https://player.cinezo.live/embed/movie/550",
                serverName = "Cinezo Server",
                serverId = "cinezo",
                userAgent = "Chrome-UA",
                failedDirectUrls = emptySet()
            )
        )
        val mimeVerifiedCinezo = resolver.buildInterceptedDirectResolution(
            rawUrl = extensionlessCinezo,
            requestHeaders = mapOf("Referer" to "https://player.cinezo.live/"),
            cookieHeader = "sid=1",
            pageUrl = "https://player.cinezo.live/embed/movie/550",
            serverName = "Cinezo Server",
            serverId = "cinezo",
            userAgent = "Chrome-UA",
            failedDirectUrls = emptySet(),
            mimeTypeOverride = "application/x-mpegURL"
        )
        assertNotNull(mimeVerifiedCinezo)
        assertEquals("application/x-mpegURL", mimeVerifiedCinezo?.mimeType)
        assertEquals("https://player.cinezo.live/", mimeVerifiedCinezo?.headers?.get("Referer"))
        assertEquals("sid=1", mimeVerifiedCinezo?.headers?.get("Cookie"))

        val vidzeeRelativeProxyJson = """{"playlist":[{"proxyUrl":"/m3u8-proxy?url=https%3A%2F%2Fcdn1.1shows.app%2Fmaster.m3u8"}]}"""
        val vidzeeParsed = com.example.data.extractor.VidzeeApiExtractor.parseStreamsJson(
            rawJson = vidzeeRelativeProxyJson,
            userAgent = "Chrome-UA"
        )
        assertEquals(1, vidzeeParsed.size)
        assertEquals(
            "https://core.vidzee.wtf/m3u8-proxy?url=https%3A%2F%2Fcdn1.1shows.app%2Fmaster.m3u8",
            vidzeeParsed[0].streamUrl
        )
        assertEquals("application/x-mpegURL", vidzeeParsed[0].mimeType)
    }

    @Test
    fun testVidQueenStreamExtractionAndClientHints() {
        assertTrue(NativeStreamSniffer.isDirectMediaUrl("https://cdn.vidqueen.st/v1/manifest.txt?t=99"))
        assertTrue(NativeStreamSniffer.isDirectMediaUrl("https://cdn.vidqueen.st/v1/stream.txt"))
        assertTrue(NativeStreamSniffer.isDirectMediaUrl("https://cdn.vidqueen.st/v1/video.txt"))
        assertEquals("application/x-mpegURL", NativeStreamSniffer.detectMimeType("https://cdn.vidqueen.st/v1/manifest.txt"))
        assertFalse(NativeStreamSniffer.isDirectMediaUrl("https://vidqueen.st/robots.txt"))

        val sameOriginStream = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://vidqueen.st/hls/main.txt?sig=1",
            pageUrl = "https://vidqueen.st/embed/movie/550?autoplay=true",
            requestHeaders = mapOf(
                "Referer" to "https://vidqueen.st/embed/movie/550?autoplay=true",
                "Origin" to "https://vidqueen.st"
            ),
            userAgent = "Chrome-UA"
        )
        val lvl0 = NativeStreamSniffer.buildRequestHeaders(sameOriginStream, 0, "cf=1", "Chrome-UA")
        val lvl1 = NativeStreamSniffer.buildRequestHeaders(sameOriginStream, 1, "cf=1", "Chrome-UA")
        val lvl2 = NativeStreamSniffer.buildRequestHeaders(sameOriginStream, 2, "cf=1", "Chrome-UA")

        assertEquals("same-origin", lvl0["Sec-Fetch-Site"])
        assertEquals("cors", lvl0["Sec-Fetch-Mode"])
        assertEquals("empty", lvl0["Sec-Fetch-Dest"])
        assertNotNull(lvl0["Sec-Ch-Ua"])
        assertEquals("?0", lvl0["Sec-Ch-Ua-Mobile"])
        assertEquals("\"Windows\"", lvl0["Sec-Ch-Ua-Platform"])

        assertNull(lvl1["Sec-Ch-Ua"])
        assertNull(lvl1["Origin"])

        assertEquals("same-origin", lvl2["Sec-Fetch-Site"])
        assertNotNull(lvl2["Sec-Ch-Ua"])

        val crossOriginStream = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://edge.cdn-host.xyz/stream/video.txt",
            pageUrl = "https://vidqueen.st/embed/movie/550?autoplay=true",
            requestHeaders = null,
            userAgent = "Chrome-UA"
        )
        val crossLvl0 = NativeStreamSniffer.buildRequestHeaders(crossOriginStream, 0, null, "Chrome-UA")
        assertEquals("cross-site", crossLvl0["Sec-Fetch-Site"])
        assertEquals("https://vidqueen.st/", crossLvl0["Referer"])

        val inlineScript = """window.__SRC__ = "https://edge.cdn-host.xyz/hls/manifest.txt?k=abc";"""
        assertEquals(
            listOf("https://edge.cdn-host.xyz/hls/manifest.txt?k=abc"),
            NativeStreamSniffer.extractMediaUrlsFromText(inlineScript)
        )
    }

    @Test
    fun testTvSeriesStreamExtractionAndFallback() {
        // Subbed TV/anime master video playlists must NOT be mistaken for subtitle playlists
        assertFalse(NativeStreamSniffer.isSubtitlePlaylistUrl("https://cdn.example.com/tv/1399/1/2/sub/master.m3u8"))
        assertTrue(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/tv/1399/1/2/sub/master.m3u8"))
        assertTrue(NativeStreamSniffer.isSubtitlePlaylistUrl("https://cdn.example.com/tv/1399/main/subs/er-cc-1/index.m3u8"))
        assertTrue(NativeStreamSniffer.isSubtitlePlaylistUrl("https://cdn.example.com/tv/1399/subs/ar.m3u8"))

        // Protocol-relative, hex-escaped, and relative proxy URLs resolve against baseUrl
        val tvPayload = """
            {
              "a": "//cdn.example.com/tv/1399/2/3/master.m3u8",
              "b": "/m3u8-proxy?url=https%3A%2F%2Fcdn2.example.com%2Fep3.m3u8",
              "c": "https:\x2F\x2Fcdn3.example.com\x2Ftv\x2Fep3.mp4"
            }
        """.trimIndent()
        val extracted = NativeStreamSniffer.extractMediaUrlsFromText(
            rawText = tvPayload,
            baseUrl = "https://player.cinezo.live/embed/tv/1399/2/3"
        )
        assertTrue(extracted.contains("https://cdn.example.com/tv/1399/2/3/master.m3u8"))
        assertTrue(extracted.contains("https://player.cinezo.live/m3u8-proxy?url=https%3A%2F%2Fcdn2.example.com%2Fep3.m3u8"))
        assertTrue(extracted.contains("https://cdn3.example.com/tv/ep3.mp4"))

        // Multi-episode TV JSON matches only the requested season & episode
        val episodesJson = """
            {
              "episodes": [
                {"season": 1, "episode": 1, "url": "https://cdn.example.com/tv/s1e1/master.m3u8"},
                {"season": 2, "episode": 5, "url": "https://cdn.example.com/tv/s2e5/master.m3u8"}
              ]
            }
        """.trimIndent()
        val epParsed = com.example.data.extractor.VidzeeApiExtractor.parseStreamsJson(
            rawJson = episodesJson,
            userAgent = "Chrome-UA",
            targetSeason = 2,
            targetEpisode = 5
        )
        assertEquals(1, epParsed.size)
        assertEquals("https://cdn.example.com/tv/s2e5/master.m3u8", epParsed[0].streamUrl)

        // Chunklist playlists wait during initial window, then work as fallback if no master arrived
        val resolver = com.example.data.extractor.ServerStreamResolver
        val chunklistUrl = "https://cdn.example.com/tv/1399/2/5/chunklist_b2000000.m3u8"
        assertNull(
            resolver.buildInterceptedDirectResolution(
                rawUrl = chunklistUrl,
                requestHeaders = mapOf("Referer" to "https://vidqueen.st/"),
                cookieHeader = null,
                pageUrl = "https://vidqueen.st/embed/tv/1399/2/5?autoplay=true",
                serverName = "VidQueen Server",
                serverId = "vidqueen",
                userAgent = "Chrome-UA",
                failedDirectUrls = emptySet(),
                allowChunklistFallback = false
            )
        )
        val chunkFallback = resolver.buildInterceptedDirectResolution(
            rawUrl = chunklistUrl,
            requestHeaders = mapOf("Referer" to "https://vidqueen.st/"),
            cookieHeader = null,
            pageUrl = "https://vidqueen.st/embed/tv/1399/2/5?autoplay=true",
            serverName = "VidQueen Server",
            serverId = "vidqueen",
            userAgent = "Chrome-UA",
            failedDirectUrls = emptySet(),
            allowChunklistFallback = true
        )
        assertNotNull(chunkFallback)
        assertEquals(chunklistUrl, chunkFallback?.streamUrl)
    }

    @Test
    fun testAllServersUnifiedExtractionAndReferers() {
        val servers = com.example.data.model.StreamServer.ALL_SERVERS
        assertEquals(11, servers.size)

        for (srv in servers) {
            val movieUrl = srv.getStreamUrl(tmdbId = 550, isTv = false)
            assertTrue("Server ${srv.id} URL must start with https://", movieUrl.startsWith("https://"))
            val sniffed = NativeStreamSniffer.buildSniffedStream(
                streamUrl = "https://cdn.example.com/${srv.id}/master.m3u8",
                pageUrl = movieUrl,
                requestHeaders = null,
                userAgent = "Chrome-UA"
            )
            assertTrue("Server ${srv.id} referer must be safe HTTP", NativeStreamSniffer.extractOrigin(sniffed.referer) != null)

            // Test intercepted resolution
            val intercepted = com.example.data.extractor.ServerStreamResolver.buildInterceptedDirectResolution(
                rawUrl = "https://cdn.example.com/${srv.id}/master.m3u8",
                requestHeaders = mapOf("Referer" to sniffed.referer),
                cookieHeader = null,
                pageUrl = movieUrl,
                serverName = srv.name,
                serverId = srv.id,
                userAgent = "Chrome-UA",
                failedDirectUrls = emptySet()
            )
            assertNotNull("Server ${srv.id} must intercept direct master.m3u8 cleanly", intercepted)
            assertEquals(srv.id, intercepted?.serverId)
            assertEquals("https://cdn.example.com/${srv.id}/master.m3u8", intercepted?.streamUrl)
        }
    }

}

