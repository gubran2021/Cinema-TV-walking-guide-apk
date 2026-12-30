package com.example

import androidx.media3.common.MimeTypes
import com.example.data.extractor.NativeStreamSniffer
import com.example.data.extractor.StreamExtractor
import com.example.data.subtitles.AudioCueMatch
import com.example.data.subtitles.RemoteSubtitleTrack
import com.example.data.subtitles.SpokenAnchor
import com.example.data.subtitles.SubtitleCue
import com.example.data.subtitles.SubtitleManager
import com.example.data.subtitles.SubtitleParser
import com.example.player.StreamAudioCaptureProcessor
import com.example.ui.video.HdrColorPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.zip.GZIPOutputStream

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
        assertEquals("cinezo", links[1].serverId)
        assertEquals("vidup", links[2].serverId)
        assertEquals("vidqueen", links[9].serverId)

        val vidfast = links.find { it.serverName.contains("VidFast", ignoreCase = true) }
        assertTrue(vidfast != null)
        assertEquals("https://player.vidfast.vc/movie/$tmdbId", vidfast?.embedUrl)

        val vidzee = links.find { it.serverId == "vidzee" }
        assertTrue(vidzee != null)
        assertEquals("https://player.vidzee.wtf/embed/movie/$tmdbId", vidzee?.embedUrl)

        val cinezo = links.find { it.serverId == "cinezo" }
        assertTrue(cinezo != null)
        assertTrue(cinezo?.embedUrl?.startsWith("https://player.cinezo.live/embed/movie/$tmdbId") == true)
        assertTrue(cinezo?.embedUrl?.contains("autoplay=true") == true)
        assertFalse(cinezo?.embedUrl?.contains("autoplay=false") == true)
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
        assertEquals("https://player.vidzee.wtf/embed/tv/$tmdbId/$season/$episode", vidzee?.embedUrl)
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
    fun testSubtitleParserAndSerialization() {
        val sampleSrt = """
            1
            00:00:01,500 --> 00:00:04,000
            <i>مرحباً بكم في سينما تي في</i>

            2
            00:00:05,200 --> 00:00:08,500
            الترجمة العربية الإجبارية مفعلة
        """.trimIndent()

        val cues = SubtitleParser.parseSrtOrVtt(sampleSrt)
        assertEquals(2, cues.size)
        assertEquals("مرحباً بكم في سينما تي في", cues[0].text)
        assertEquals(1500L, cues[0].startMs)
        assertEquals(4000L, cues[0].endMs)

        val activeAt2s = SubtitleParser.findActiveCue(cues, 2500L)
        assertNotNull(activeAt2s)
        assertEquals(1, activeAt2s?.index)

        val activeAt4500ms = SubtitleParser.findActiveCue(cues, 4500L)
        assertNull(activeAt4500ms)

        val roundTrip = SubtitleParser.serializeToSrt(cues)
        val reparsed = SubtitleParser.parseSrtOrVtt(roundTrip)
        assertEquals(2, reparsed.size)
        assertEquals(cues[1].text, reparsed[1].text)
    }

    @Test
    fun testHdrColorPresetCycling() {
        var current = HdrColorPreset.HDR_VIVID
        assertTrue(current.saturation > 1.3f)
        assertTrue(current.contrast > 1.15f)
        HdrColorPreset.entries.forEach { preset ->
            assertTrue("Preset ${preset.name} must not crush blacks", preset.brightnessOffset >= 0f)
        }
        current = current.next()
        assertEquals(HdrColorPreset.DOLBY_BRIGHT, current)
        // Cycle back to HDR_VIVID
        repeat(HdrColorPreset.entries.size - 1) {
            current = current.next()
        }
        assertEquals(HdrColorPreset.HDR_VIVID, current)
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
            MimeTypes.APPLICATION_M3U8,
            NativeStreamSniffer.detectMimeType("https://cdn.example.com/master.m3u8")
        )
        assertEquals(
            MimeTypes.VIDEO_MP4,
            NativeStreamSniffer.detectMimeType("https://cdn.example.com/film.mp4")
        )
        assertEquals(
            MimeTypes.APPLICATION_MPD,
            NativeStreamSniffer.detectMimeType("https://cdn.example.com/manifest.mpd")
        )
    }

    @Test
    fun testArabicSubtitleDecoding() {
        val arabicSample = "1\n00:00:01,000 --> 00:00:04,000\nمرحبا بكم في الفيلم"
        val cp1256Bytes = arabicSample.toByteArray(Charset.forName("windows-1256"))
        val gzipped = ByteArrayOutputStream().use { baos ->
            GZIPOutputStream(baos).use { gz -> gz.write(cp1256Bytes) }
            baos.toByteArray()
        }

        val decodedGzipCp1256 = SubtitleManager.decodeSubtitleBytes(gzipped, "CP1256")
        assertTrue(decodedGzipCp1256.contains("مرحبا بكم في الفيلم"))

        val autoDecodedCp1256 = SubtitleManager.decodeSubtitleBytes(gzipped, null)
        assertTrue(autoDecodedCp1256.contains("مرحبا بكم في الفيلم"))

        val utf8Bytes = arabicSample.toByteArray(Charsets.UTF_8)
        val decodedUtf8 = SubtitleManager.decodeSubtitleBytes(utf8Bytes, "UTF-8")
        assertEquals(arabicSample, decodedUtf8)
    }

    @Test
    fun testFormatQualityHeightBadge() {
        assertEquals("720p", com.example.ui.screens.formatQualityHeightBadge(720))
        assertEquals("1080p", com.example.ui.screens.formatQualityHeightBadge(1080))
        assertEquals("4K", com.example.ui.screens.formatQualityHeightBadge(2160))
        assertEquals("480p", com.example.ui.screens.formatQualityHeightBadge(480))
        assertEquals("360p", com.example.ui.screens.formatQualityHeightBadge(360))
        assertNull(com.example.ui.screens.formatQualityHeightBadge(0))
    }

    @Test
    fun testAiErrorFormattingAndLineCleaning() {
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

        assertEquals("", SubtitleManager.cleanSpokenLine("[MUSIC PLAYING]"))
        assertEquals("Hello world", SubtitleManager.cleanSpokenLine("♪ [sighs] Hello world ♪"))
    }

    @Test
    fun testMultiLineSmartSyncConsensus() {
        val anchors = listOf(
            SpokenAnchor(10_000L, "We need to leave right now"),
            SpokenAnchor(14_000L, "Are you sure about this plan?"),
            SpokenAnchor(18_500L, "I don't know.")
        )
        val cues = listOf(
            SubtitleCue(1, 52_000L, 54_000L, "علينا المغادرة فوراً"),
            SubtitleCue(2, 56_100L, 58_000L, "هل أنت متأكد من هذه الخطة؟"),
            SubtitleCue(3, 15_000L, 16_500L, "لا أعلم.")
        )

        // 2 lines agree around +42s shift while 1 ambiguous phrase is an outlier (-3.5s)
        val medianWithOutlier = SubtitleManager.computeConsensusOffsetMs(
            anchors = anchors,
            matchedPairs = listOf(0 to 1, 1 to 2, 2 to 3),
            cues = cues,
            confidence = 0.85
        )
        assertEquals(42_050L, medianWithOutlier)

        // Low confidence rejects multi-line matches
        val lowConfidence = SubtitleManager.computeConsensusOffsetMs(
            anchors = anchors,
            matchedPairs = listOf(0 to 1, 1 to 2),
            cues = cues,
            confidence = 0.70
        )
        assertNull(lowConfidence)

        // Inconsistent 2-line matches (> 3.5s apart) return null
        val inconsistent = SubtitleManager.computeConsensusOffsetMs(
            anchors = anchors.take(2),
            matchedPairs = listOf(0 to 1, 1 to 3),
            cues = cues,
            confidence = 0.95
        )
        assertNull(inconsistent)

        // Single long line with high confidence (>= 0.90) and length >= 16 is accepted
        val singleAccepted = SubtitleManager.computeConsensusOffsetMs(
            anchors = listOf(SpokenAnchor(10_000L, "We need to leave right now")),
            matchedPairs = listOf(0 to 1),
            cues = cues,
            confidence = 0.92
        )
        assertEquals(42_000L, singleAccepted)

        // Single short line or borderline confidence is rejected
        val singleShortRejected = SubtitleManager.computeConsensusOffsetMs(
            anchors = listOf(SpokenAnchor(18_500L, "I don't know.")),
            matchedPairs = listOf(0 to 3),
            cues = cues,
            confidence = 0.95
        )
        assertNull(singleShortRejected)

        val singleLowConfRejected = SubtitleManager.computeConsensusOffsetMs(
            anchors = listOf(SpokenAnchor(10_000L, "We need to leave right now")),
            matchedPairs = listOf(0 to 1),
            cues = cues,
            confidence = 0.88
        )
        assertNull(singleLowConfRejected)
    }

    @Test
    fun testAiBestMatchSubtitleScoringAndParsing() {
        val goodWebDl = RemoteSubtitleTrack(
            id = "1",
            url = "https://example.com/1.srt",
            lang = "ara",
            fileName = "Movie.2025.1080p.WEB-DL.ar.srt",
            encoding = "UTF-8",
            releaseName = "Movie.2025.1080p.WEB-DL",
            downloadsCount = 15_000,
            rating = 9.0,
            fps = 23.976,
            badCount = 0,
            cdCount = 1
        )
        val badSplitCd = RemoteSubtitleTrack(
            id = "2",
            url = "https://example.com/2.srt",
            lang = "ara",
            fileName = "Movie.2025.Extended.CD1.srt",
            encoding = "CP1256",
            downloadsCount = 100,
            rating = 3.0,
            badCount = 2,
            cdCount = 2
        )

        val goodScore = SubtitleManager.computeTrackMetadataScore(
            track = goodWebDl,
            videoHeight = 1080,
            streamUrlHint = "https://cdn.example.com/movie-1080p-web-dl/master.m3u8"
        )
        val badScore = SubtitleManager.computeTrackMetadataScore(
            track = badSplitCd,
            videoHeight = 1080,
            streamUrlHint = "https://cdn.example.com/movie-1080p-web-dl/master.m3u8"
        )
        assertTrue(goodScore > badScore + 40)

        // Timing ratio scoring against 120-minute movie
        val twoHoursMs = 7_200_000L
        val exactMatch = SubtitleManager.computeFinalistTimingScore(6_900_000L, 1200, twoHoursMs)
        val wrongExtendedCut = SubtitleManager.computeFinalistTimingScore(7_900_000L, 1400, twoHoursMs)
        val truncatedCd1 = SubtitleManager.computeFinalistTimingScore(3_600_000L, 600, twoHoursMs)
        assertTrue(exactMatch > wrongExtendedCut + 30)
        assertTrue(exactMatch > truncatedCd1 + 40)

        // AI pick selection validation
        val valid = SubtitleManager.validateBestMatchSelection(
            bestIndex = 1,
            confidence = 0.91,
            reasonAr = "تطابق المدة وإصدار WEB-DL",
            finalistCount = 3
        )
        assertNotNull(valid)
        assertEquals(1, valid?.first)
        assertEquals(0.91, valid?.second ?: 0.0, 0.001)
        assertEquals("تطابق المدة وإصدار WEB-DL", valid?.third)

        assertNull(
            SubtitleManager.validateBestMatchSelection(
                bestIndex = 5,
                confidence = 0.9,
                reasonAr = "خارج النطاق",
                finalistCount = 3
            )
        )
        assertNull(
            SubtitleManager.validateBestMatchSelection(
                bestIndex = -1,
                confidence = 0.9,
                reasonAr = "غير صالح",
                finalistCount = 3
            )
        )
    }

    @Test
    fun testAudioCaptureWavAndAudioSyncConsensus() {
        val silence = ShortArray(1600) { 0 }
        assertEquals(0.0, StreamAudioCaptureProcessor.computeRms(silence), 0.001)

        val speechLike = ShortArray(1600) { idx -> if (idx % 2 == 0) 2000 else -2000 }
        assertEquals(2000.0, StreamAudioCaptureProcessor.computeRms(speechLike), 0.1)

        val wav = StreamAudioCaptureProcessor.encodePcm16MonoWav(speechLike, 16_000)
        assertEquals(44 + speechLike.size * 2, wav.size)
        assertEquals('R'.code.toByte(), wav[0])
        assertEquals('I'.code.toByte(), wav[1])
        assertEquals('F'.code.toByte(), wav[2])
        assertEquals('F'.code.toByte(), wav[3])
        assertEquals('W'.code.toByte(), wav[8])
        assertEquals('A'.code.toByte(), wav[9])
        assertEquals('V'.code.toByte(), wav[10])
        assertEquals('E'.code.toByte(), wav[11])

        // Clip covers 100.0s .. 112.0s in the movie timeline
        val cues = listOf(
            SubtitleCue(1, 107_200L, 109_000L, "مرحباً بك في المنزل"),
            SubtitleCue(2, 111_500L, 113_000L, "أين كنت طوال الليل؟"),
            SubtitleCue(3, 145_000L, 147_000L, "جملة غير متطابقة")
        )
        // Heard line 1 at 2.2s into clip (102.2s) -> cue at 107.2s (+5000ms offset)
        // Heard line 2 at 6.3s into clip (106.3s) -> cue at 111.5s (+5200ms offset)
        // Outlier line 3 at 9.0s -> ignored
        val consensus = SubtitleManager.computeAudioSyncConsensusOffsetMs(
            clipStartPosMs = 100_000L,
            clipDurationMs = 12_000L,
            matches = listOf(
                AudioCueMatch(2.2, 1),
                AudioCueMatch(6.3, 2),
                AudioCueMatch(9.0, 3)
            ),
            cues = cues,
            confidence = 0.82
        )
        assertEquals(5_100L, consensus)

        // Single confident match works (>= 0.85)
        val singleMatch = SubtitleManager.computeAudioSyncConsensusOffsetMs(
            clipStartPosMs = 100_000L,
            clipDurationMs = 12_000L,
            matches = listOf(AudioCueMatch(2.2, 1)),
            cues = cues,
            confidence = 0.90
        )
        assertEquals(5_000L, singleMatch)

        // Out-of-clip timestamp rejected
        val invalidOffset = SubtitleManager.computeAudioSyncConsensusOffsetMs(
            clipStartPosMs = 100_000L,
            clipDurationMs = 12_000L,
            matches = listOf(AudioCueMatch(20.0, 1)),
            cues = cues,
            confidence = 0.95
        )
        assertNull(invalidOffset)
    }

    @Test
    fun testOnlineSubtitleNormalizationArchiveDecodingAndAssParsing() {
        // URL normalization and mirror candidates
        assertEquals(
            "https://dl.opensubtitles.org/en/download/src-api/filead/1956456432.gz",
            SubtitleManager.normalizeSubtitleUrl("http://dl.opensubtitles.org/en/download/src-api/filead/1956456432.gz")
        )
        assertEquals(
            "https://subs5.strem.io/en/download/subencoding-stremio-utf8/src-api/file/1234567",
            SubtitleManager.normalizeSubtitleUrl("//subs5.strem.io/en/download/subencoding-stremio-utf8/src-api/file/1234567")
        )
        val candidates = SubtitleManager.buildDownloadCandidateUrls(
            rawUrl = "http://dl.opensubtitles.org/en/download/src-api/vrf-abc/filead/1956456432.gz",
            trackId = "1956456432"
        )
        assertTrue(candidates.any { it.startsWith("https://dl.opensubtitles.org/") })
        assertTrue(candidates.any { it.contains("subs5.strem.io") && it.endsWith("/1956456432") })

        // HTML error detection vs valid subtitle
        assertTrue(SubtitleManager.isLikelyHtmlError("<!DOCTYPE html><html><title>403 Forbidden</title></html>"))
        assertFalse(SubtitleManager.isLikelyHtmlError("1\n00:00:01,000 --> 00:00:03,000\nمرحباً"))

        // ZIP archive containing UTF-16 LE Arabic SRT
        val srtText = "1\n0:01:02,5 --> 0:01:04,25\nمرحباً بكم في الفيلم\n\n"
        val utf16LeWithBom = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + srtText.toByteArray(Charsets.UTF_16LE)
        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("movie.nfo"))
            zos.write("ignored info".toByteArray(Charsets.UTF_8))
            zos.closeEntry()
            zos.putNextEntry(java.util.zip.ZipEntry("arabic.srt"))
            zos.write(utf16LeWithBom)
            zos.closeEntry()
        }
        val decoded = SubtitleManager.decodeSubtitleBytes(baos.toByteArray(), encodingHint = "CP1256")
        val srtCues = SubtitleParser.parseSrtOrVtt(decoded)
        assertEquals(1, srtCues.size)
        assertEquals(62_500L, srtCues[0].startMs)
        assertEquals(64_250L, srtCues[0].endMs)
        assertEquals("مرحباً بكم في الفيلم", srtCues[0].text)

        // ASS/SSA fallback parsing with commas and override tags
        val assContent = """
            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:05.50,0:00:08.25,Default,,0,0,0,,{\i1}مرحباً، كيف حالك؟\Nبخير والحمد لله
        """.trimIndent()
        val assCues = SubtitleParser.parseSrtOrVtt(assContent)
        assertEquals(1, assCues.size)
        assertEquals(5_500L, assCues[0].startMs)
        assertEquals(8_250L, assCues[0].endMs)
        assertEquals("مرحباً، كيف حالك؟\nبخير والحمد لله", assCues[0].text)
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
    fun test1440x1080And2kSmoothPlaybackSupport() {
        val qhdMode = com.example.ui.screens.VideoQualityMode.QHD_1440
        assertEquals("2K", qhdMode.badge)
        assertEquals(2560, qhdMode.maxWidth)
        assertEquals(1440, qhdMode.maxHeight)

        // 1440x1080 fits cleanly inside both HD_1080 and QHD_1440
        val fhdMode = com.example.ui.screens.VideoQualityMode.HD_1080
        assertTrue(1440 <= fhdMode.maxWidth && 1080 <= fhdMode.maxHeight)
        assertTrue(1440 <= qhdMode.maxWidth && 1080 <= qhdMode.maxHeight)
        assertEquals("1080p", com.example.ui.screens.formatQualityBadge(1440, 1080))
        assertEquals("2K", com.example.ui.screens.formatQualityBadge(2560, 1440))
        assertEquals("2K", com.example.ui.screens.formatQualityBadge(2560, 1080))

        val scoreMaster = NativeStreamSniffer.streamQualityScore("https://cdn.example.com/hls/master.m3u8")
        val score2kHls = NativeStreamSniffer.streamQualityScore("https://cdn.example.com/hls/1440p.m3u8")
        val score1080MuxedHls = NativeStreamSniffer.streamQualityScore("https://cdn.example.com/hls/s1080p-v1-a1.m3u8")
        val score1080MuxedMp4 = NativeStreamSniffer.streamQualityScore("https://cdn.example.com/video/s1080p-v1-a1.mp4")
        assertTrue(scoreMaster > score2kHls)
        assertTrue(score2kHls > score1080MuxedHls)
        assertTrue(score1080MuxedHls > score1080MuxedMp4)
        assertTrue(NativeStreamSniffer.is2kUrl("https://cdn.example.com/hls/qhd/index.m3u8"))
        assertFalse(NativeStreamSniffer.is2kUrl("https://cdn.example.com/hls/720p.m3u8?token=abc2k9def"))

        val processor = StreamAudioCaptureProcessor()
        processor.configure(
            androidx.media3.common.audio.AudioProcessor.AudioFormat(
                48_000,
                2,
                androidx.media3.common.C.ENCODING_PCM_16BIT
            )
        )
        processor.captureEnabled = false
        val pcm1 = java.nio.ByteBuffer.allocateDirect(64).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        repeat(32) { pcm1.putShort(1000) }
        pcm1.flip()
        processor.queueInput(pcm1)
        val out1 = processor.getOutput()
        val pcm2 = java.nio.ByteBuffer.allocateDirect(64).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        repeat(32) { pcm2.putShort(2000) }
        pcm2.flip()
        processor.queueInput(pcm2)
        val out2 = processor.getOutput()
        assertTrue("Expected reusable direct ByteBuffer instance", out1 === out2)
        assertNull(processor.snapshotClip(maxDurationSec = 1, minDurationMs = 1))
    }

    @Test
    fun testStreamRecoveryHeaderLadderAndMasterTxtMime() {
        // /master.txt must resolve to HLS MIME while generic /playlist/id remains null
        assertEquals(
            MimeTypes.APPLICATION_M3U8,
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
    fun testExactServerDocumentUrlMatching() {
        val tvEpisodeUrl = "https://vidly.pro/tv/94605/2/5"
        assertTrue(com.example.ui.screens.isExactServerDocumentUrl("https://vidly.pro/tv/94605/2/5", tvEpisodeUrl))
        assertTrue(com.example.ui.screens.isExactServerDocumentUrl("https://vidly.pro/tv/94605/2/5/", tvEpisodeUrl))
        assertTrue(com.example.ui.screens.isExactServerDocumentUrl("https://vidly.pro/tv/94605/2/5?autoplay=true", tvEpisodeUrl))

        // Sub-paths under a TV episode URL must NOT trigger document-level fatal errors
        assertFalse(com.example.ui.screens.isExactServerDocumentUrl("https://vidly.pro/tv/94605/2/5/subtitles", tvEpisodeUrl))
        assertFalse(com.example.ui.screens.isExactServerDocumentUrl("https://vidly.pro/tv/94605/2/5/next", tvEpisodeUrl))
        assertFalse(com.example.ui.screens.isExactServerDocumentUrl("https://vidly.pro/tv/94605/2/6", tvEpisodeUrl))
        assertFalse(com.example.ui.screens.isExactServerDocumentUrl("https://player.cinezo.live/embed/tv/94605/2/5", tvEpisodeUrl))
    }

    @Test
    fun testStrict35SecondAutoSwitchGate() {
        assertEquals(35_000L, com.example.ui.screens.MIN_AUTO_SWITCH_WAIT_MS)
        assertFalse(com.example.ui.screens.canAutoSwitchServer(0L))
        assertFalse(com.example.ui.screens.canAutoSwitchServer(10_000L))
        assertFalse(com.example.ui.screens.canAutoSwitchServer(34_999L))
        assertTrue(com.example.ui.screens.canAutoSwitchServer(35_000L))
        assertTrue(com.example.ui.screens.canAutoSwitchServer(42_000L))

        assertEquals(35L, com.example.ui.screens.remainingAutoSwitchSeconds(0L))
        assertEquals(25L, com.example.ui.screens.remainingAutoSwitchSeconds(10_000L))
        assertEquals(1L, com.example.ui.screens.remainingAutoSwitchSeconds(34_999L))
        assertEquals(0L, com.example.ui.screens.remainingAutoSwitchSeconds(35_000L))
    }

    @Test
    fun testMainMasterM3u8TopPriority() {
        val mainMaster = "https://cdn.example.com/main/master.m3u8?token=abc"
        val otherMaster = "https://cdn.example.com/hls/master.m3u8?token=abc"
        val uhdStream = "https://cdn.example.com/hls/2160p.m3u8"
        val fhdMuxed = "https://cdn.example.com/hls/s1080p-v1-a1.m3u8"

        assertTrue(NativeStreamSniffer.isMainMasterM3u8(mainMaster))
        assertTrue(NativeStreamSniffer.isMainMasterM3u8("main/master.m3u8"))
        assertTrue(NativeStreamSniffer.isMasterM3u8(mainMaster))
        assertFalse(NativeStreamSniffer.isMainMasterM3u8(otherMaster))
        assertFalse(NativeStreamSniffer.isMainMasterM3u8(uhdStream))

        val mainScore = NativeStreamSniffer.streamQualityScore(mainMaster)
        assertTrue(mainScore > NativeStreamSniffer.streamQualityScore(otherMaster))
        assertTrue(mainScore > NativeStreamSniffer.streamQualityScore(uhdStream))
        assertTrue(mainScore > NativeStreamSniffer.streamQualityScore(fhdMuxed))

        val queryTrap = "https://cdn.example.com/hls/720p.m3u8?next=main/master.m3u8"
        assertFalse(NativeStreamSniffer.isMainMasterM3u8(queryTrap))
    }

    @Test
    fun testEmbeddedAudioAndSubtitlesFixes() {
        // Standalone subtitle playlists must never be sniffed as video streams
        assertTrue(NativeStreamSniffer.isSubtitlePlaylistUrl("https://cdn.example.com/main/subs/er-cc-1/index.m3u8"))
        assertFalse(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/main/subs/er-cc-1/index.m3u8"))
        assertFalse(NativeStreamSniffer.isSubtitlePlaylistUrl("https://cdn.example.com/main/master.m3u8"))
        assertTrue(NativeStreamSniffer.isDirectMediaUrl("https://cdn.example.com/main/master.m3u8"))

        // Embedded subtitle badge inspects codecs when Media3 reports application/x-media3-cues
        val vttSub = com.example.ui.components.EmbeddedSubtitleTrack(
            id = com.example.ui.components.buildEmbeddedSubtitleTrackId(
                groupIndex = 2,
                trackIndex = 0,
                languageCode = "en",
                label = "English",
                codecs = "text/vtt",
                mimeType = "application/x-media3-cues"
            ),
            groupIndex = 2,
            trackIndex = 0,
            label = "English",
            languageCode = "en",
            mimeType = "application/x-media3-cues",
            isSelected = true,
            isSupported = true,
            codecs = "text/vtt"
        )
        assertEquals("VTT", vttSub.formatBadge)

        // Stable audio track IDs stay unchanged across bitrate fluctuations
        val aud1 = com.example.ui.components.buildEmbeddedAudioTrackId(1, 0, "ar", "Arabic", "mp4a.40.2", 2)
        val aud2 = com.example.ui.components.buildEmbeddedAudioTrackId(1, 0, "AR", "Arabic", "mp4a.40.2", 2)
        assertEquals(aud1, aud2)

        // Selected non-Arabic embedded subtitle must display instead of being dropped or replaced by online Arabic
        val selectedEnglishShown = com.example.ui.components.resolveSubtitleOverlayText(
            subtitlesEnabled = true,
            isExplicitOnlineTrack = false,
            embeddedSubtitlesEnabled = true,
            selectedEmbeddedSubtitleTrackId = vttSub.id,
            isLiveAiTrackSelected = false,
            hasEmbeddedSubtitles = true,
            embeddedDisplayText = "Hello world!",
            embeddedContainsArabic = false,
            activeOnlineText = "ترجمة أونلاين",
            aiSmartSubtitlesEnabled = true,
            hasNoOnlineCues = false,
            liveAiArabicText = null
        )
        assertEquals("Hello world!", selectedEnglishShown)

        // Silent gap during an explicitly selected embedded subtitle should not flash online Arabic text
        val selectedGapReturnsNull = com.example.ui.components.resolveSubtitleOverlayText(
            subtitlesEnabled = true,
            isExplicitOnlineTrack = false,
            embeddedSubtitlesEnabled = true,
            selectedEmbeddedSubtitleTrackId = vttSub.id,
            isLiveAiTrackSelected = false,
            hasEmbeddedSubtitles = true,
            embeddedDisplayText = null,
            embeddedContainsArabic = false,
            activeOnlineText = "ترجمة أونلاين",
            aiSmartSubtitlesEnabled = true,
            hasNoOnlineCues = false,
            liveAiArabicText = null
        )
        assertNull(selectedGapReturnsNull)

        // Default mode still displays online Arabic SRT when no embedded track is active
        val defaultOnlineShown = com.example.ui.components.resolveSubtitleOverlayText(
            subtitlesEnabled = true,
            isExplicitOnlineTrack = false,
            embeddedSubtitlesEnabled = false,
            selectedEmbeddedSubtitleTrackId = null,
            isLiveAiTrackSelected = false,
            hasEmbeddedSubtitles = false,
            embeddedDisplayText = null,
            embeddedContainsArabic = false,
            activeOnlineText = "ترجمة عربية",
            aiSmartSubtitlesEnabled = true,
            hasNoOnlineCues = false,
            liveAiArabicText = null
        )
        assertEquals("ترجمة عربية", defaultOnlineShown)
    }

    @Test
    fun testArabicFirstAudioAndSubtitleSuppressionRules() {
        val frenchAudio = com.example.ui.components.EmbeddedAudioTrack(
            id = "aud_0_0_fr", groupIndex = 0, trackIndex = 0, label = "French",
            languageCode = "fr", channelCount = 2, sampleRate = 48000, bitrateBps = 128000,
            codecs = "mp4a.40.2", mimeType = "audio/mp4a-latm", isSelected = true, isSupported = true
        )
        val englishAudio = com.example.ui.components.EmbeddedAudioTrack(
            id = "aud_0_1_en", groupIndex = 0, trackIndex = 1, label = "EN Stereo",
            languageCode = null, channelCount = 2, sampleRate = 48000, bitrateBps = 128000,
            codecs = "mp4a.40.2", mimeType = "audio/mp4a-latm", isSelected = false, isSupported = true
        )
        val arabicAudio = com.example.ui.components.EmbeddedAudioTrack(
            id = "aud_0_2_ar", groupIndex = 0, trackIndex = 2, label = "AR Dolby",
            languageCode = null, channelCount = 6, sampleRate = 48000, bitrateBps = 384000,
            codecs = "ec-3", mimeType = "audio/eac3", isSelected = false, isSupported = true
        )
        val falsePositiveArt = com.example.ui.components.EmbeddedAudioTrack(
            id = "aud_0_3_art", groupIndex = 0, trackIndex = 3, label = "Art Commentary",
            languageCode = "und", channelCount = 2, sampleRate = 48000, bitrateBps = 128000,
            codecs = "mp4a.40.2", mimeType = "audio/mp4a-latm", isSelected = false, isSupported = true
        )

        // Token detection avoids false positives
        assertTrue(englishAudio.isEnglishTrack)
        assertTrue(arabicAudio.isArabicTrack)
        assertFalse(falsePositiveArt.isArabicTrack)
        assertFalse(falsePositiveArt.isEnglishTrack)

        // Fallback to English when Arabic is absent
        val pickWithoutAr = com.example.ui.components.selectPreferredAutoAudioTrack(listOf(frenchAudio, englishAudio))
        assertEquals(englishAudio.id, pickWithoutAr?.id)
        assertTrue(com.example.ui.components.shouldAutoSwitchAudioTrack(frenchAudio, pickWithoutAr))

        // Prefer Arabic first whenever available, even upgrading from active English
        val activeEnglish = englishAudio.copy(isSelected = true)
        val pickWithAr = com.example.ui.components.selectPreferredAutoAudioTrack(listOf(frenchAudio, activeEnglish, arabicAudio))
        assertEquals(arabicAudio.id, pickWithAr?.id)
        assertTrue(com.example.ui.components.shouldAutoSwitchAudioTrack(activeEnglish, pickWithAr))

        // Do not loop when Arabic is already active
        val activeArabic = arabicAudio.copy(isSelected = true)
        assertFalse(com.example.ui.components.shouldAutoSwitchAudioTrack(activeArabic, activeArabic))

        // ALL automatic subtitles (embedded, online, AI) must be suppressed when audio is Arabic
        assertNull(
            com.example.ui.components.resolveSubtitleOverlayText(
                subtitlesEnabled = true,
                isExplicitOnlineTrack = false,
                embeddedSubtitlesEnabled = true,
                selectedEmbeddedSubtitleTrackId = "sub_ar",
                isLiveAiTrackSelected = false,
                hasEmbeddedSubtitles = true,
                embeddedDisplayText = "مرحبا",
                embeddedContainsArabic = true,
                activeOnlineText = "ترجمة أونلاين",
                aiSmartSubtitlesEnabled = true,
                hasNoOnlineCues = false,
                liveAiArabicText = "ترجمة ذكية",
                activeAudioIsArabic = true,
                userManuallyEnabledSubs = false
            )
        )

        // Manual subtitle override still works if the user explicitly turns it on
        assertEquals(
            "مرحبا",
            com.example.ui.components.resolveSubtitleOverlayText(
                subtitlesEnabled = true,
                isExplicitOnlineTrack = false,
                embeddedSubtitlesEnabled = true,
                selectedEmbeddedSubtitleTrackId = "sub_ar",
                isLiveAiTrackSelected = false,
                hasEmbeddedSubtitles = true,
                embeddedDisplayText = "مرحبا",
                embeddedContainsArabic = true,
                activeOnlineText = "ترجمة أونلاين",
                aiSmartSubtitlesEnabled = true,
                hasNoOnlineCues = false,
                liveAiArabicText = null,
                activeAudioIsArabic = true,
                userManuallyEnabledSubs = true
            )
        )
    }

    @Test
    fun testVidlyProShowsOnlyMainMasterM3u8() {
        val mainMaster = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://api.rousav.tech/hls/abc/main/master.m3u8?token=1",
            pageUrl = "https://vidly.pro/movie/123",
            requestHeaders = null,
            userAgent = "UA"
        )
        val secondaryApiStream = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://api.rousav.tech/hls/abc/1080p/index.m3u8?token=2",
            pageUrl = "https://vidly.pro/movie/123",
            requestHeaders = null,
            userAgent = "UA"
        )
        val plainMaster = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://api.rousav.tech/hls/abc/master.m3u8?token=3",
            pageUrl = "https://vidly.pro/movie/123",
            requestHeaders = null,
            userAgent = "UA"
        )
        val subtitlePlaylist = NativeStreamSniffer.buildSniffedStream(
            streamUrl = "https://api.rousav.tech/hls/abc/main/subs/er-cc-1/index.m3u8",
            pageUrl = "https://vidly.pro/movie/123",
            requestHeaders = null,
            userAgent = "UA"
        )

        val input = listOf(secondaryApiStream, plainMaster, subtitlePlaylist, mainMaster)

        val vidlyFiltered = NativeStreamSniffer.filterStreamsForServer(input, isVidlyPro = true)
        assertEquals(1, vidlyFiltered.size)
        assertEquals(mainMaster.streamUrl, vidlyFiltered[0].streamUrl)

        val otherServerFiltered = NativeStreamSniffer.filterStreamsForServer(input, isVidlyPro = false)
        assertEquals(3, otherServerFiltered.size)
        assertTrue(otherServerFiltered.none { it.streamUrl == subtitlePlaylist.streamUrl })
    }

    @Test
    fun testShouldSniffRequestAcceptsExplicitMediaWithJsonAcceptHeader() {
        assertTrue(
            NativeStreamSniffer.shouldSniffRequest(
                url = "https://api.rousav.tech/hls/tv/main/master.m3u8?token=abc",
                method = "GET",
                requestHeaders = mapOf("Accept" to "application/json, text/plain, */*")
            )
        )
        assertFalse(
            NativeStreamSniffer.shouldSniffRequest(
                url = "https://cdn.example.com/playlist/tv123",
                method = "GET",
                requestHeaders = mapOf("Accept" to "application/json")
            )
        )
    }

    @Test
    fun testVidzeeAlternateMirrorResolution() {
        assertEquals(
            "https://vidzee.site/embed/movie/1515392",
            com.example.ui.screens.resolveVidzeeAlternateUrl("https://player.vidzee.wtf/embed/movie/1515392")
        )
        assertEquals(
            "https://vidzee.site/embed/tv/94605/2/5",
            com.example.ui.screens.resolveVidzeeAlternateUrl("https://player.vidzee.wtf/embed/tv/94605/2/5")
        )
        assertEquals(
            "https://player.vidzee.wtf/embed/movie/1515392",
            com.example.ui.screens.resolveVidzeeAlternateUrl("https://vidzee.site/embed/movie/1515392?autoplay=true")
        )
        assertEquals(
            "https://player.vidzee.wtf/embed/tv/94605/2/5?sub=ar",
            com.example.ui.screens.resolveVidzeeAlternateUrl("https://vidzee.site/embed/tv/94605/2/5?autoplay=true&sub=ar")
        )
        assertNull(com.example.ui.screens.resolveVidzeeAlternateUrl("https://vidly.pro/movie/1515392"))
    }
}

