package com.example.data.subtitle

import com.example.data.extractor.ServerStreamResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import com.squareup.moshi.Moshi
import okhttp3.OkHttpClient
import okhttp3.Request
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit
import kotlin.math.abs

object OnlineSubtitleService {

    private const val OPENSUBTITLES_V3_BASE = "https://opensubtitles-v3.strem.io/subtitles"

    private val subtitleClient: OkHttpClient by lazy {
        ServerStreamResolver.httpClient.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private val moshi = Moshi.Builder().build()
    private val anyAdapter = moshi.adapter(Any::class.java)

    private val TIMESTAMP_LINE_REGEX = Regex(
        """(\d{1,2}:)?\d{2}:\d{2}[,.]\d{3}\s*-->\s*(\d{1,2}:)?\d{2}:\d{2}[,.]\d{3}"""
    )
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val ASS_TAG_REGEX = Regex("""\{\\[^}]*\}""")

    fun buildOpenSubtitlesUrl(
        imdbId: String,
        isTv: Boolean,
        season: Int = 1,
        episode: Int = 1
    ): String? {
        val cleaned = imdbId.trim()
        if (!cleaned.matches(Regex("""^tt\d+$"""))) return null
        return if (isTv) {
            val s = season.coerceAtLeast(1)
            val e = episode.coerceAtLeast(1)
            "$OPENSUBTITLES_V3_BASE/series/$cleaned:$s:$e.json"
        } else {
            "$OPENSUBTITLES_V3_BASE/movie/$cleaned.json"
        }
    }

    suspend fun fetchTracks(
        imdbId: String,
        isTv: Boolean,
        season: Int = 1,
        episode: Int = 1
    ): List<OnlineSubtitleTrack> = withContext(Dispatchers.IO) {
        val url = buildOpenSubtitlesUrl(imdbId, isTv, season, episode) ?: return@withContext emptyList()
        runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", ServerStreamResolver.USER_AGENT)
                .header("Accept", "application/json")
                .build()
            subtitleClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) emptyList() else parseOpenSubtitlesJson(body)
            }
        }.getOrDefault(emptyList())
    }

    fun parseOpenSubtitlesJson(rawJson: String): List<OnlineSubtitleTrack> {
        return runCatching {
            val root = anyAdapter.fromJson(rawJson.trim()) as? Map<*, *> ?: return@runCatching emptyList()
            val arr = root["subtitles"] as? List<*> ?: return@runCatching emptyList()
            val rawTracks = mutableListOf<OnlineSubtitleTrack>()
            val seenUrls = mutableSetOf<String>()

            var arCount = 0
            var enCount = 0
            for (item in arr) {
                val obj = item as? Map<*, *> ?: continue
                val trackUrl = (obj["url"] as? String)?.trim().orEmpty()
                if (!ServerStreamResolver.isSafeHttpUrl(trackUrl)) continue
                if (!seenUrls.add(trackUrl)) continue

                val lang = (obj["lang"] as? String)?.trim().orEmpty().ifBlank { "und" }
                val langLower = lang.lowercase()
                val isAr = langLower == "ara" || langLower == "ar" || langLower.startsWith("ar-")
                val isEn = langLower == "eng" || langLower == "en" || langLower.startsWith("en-")
                val rawLabel = (obj["label"] as? String)?.trim().orEmpty()

                val label = when {
                    isAr -> {
                        arCount++
                        if (rawLabel.isNotBlank()) "العربية ($arCount) • $rawLabel"
                        else "العربية ($arCount) • OpenSubtitles"
                    }
                    isEn -> {
                        enCount++
                        if (rawLabel.isNotBlank()) "English ($enCount) • $rawLabel"
                        else "English ($enCount) • OpenSubtitles"
                    }
                    else -> {
                        if (rawLabel.isNotBlank()) "${lang.uppercase()} • $rawLabel"
                        else "${lang.uppercase()} • OpenSubtitles"
                    }
                }

                val trackId = (obj["id"] as? String)?.takeIf { it.isNotBlank() }
                    ?: trackUrl.hashCode().toString()

                rawTracks.add(
                    OnlineSubtitleTrack(
                        id = trackId,
                        label = label,
                        language = langLower,
                        url = trackUrl,
                        source = "OpenSubtitles"
                    )
                )
            }

            rawTracks.sortedWith(
                compareByDescending<OnlineSubtitleTrack> { it.isArabic }
                    .thenByDescending {
                        it.language == "eng" || it.language == "en" || it.language.startsWith("en-")
                    }
            ).take(24)
        }.getOrDefault(emptyList())
    }

    suspend fun downloadAndParse(track: OnlineSubtitleTrack): List<SubtitleCue> = withContext(Dispatchers.IO) {
        if (!ServerStreamResolver.isSafeHttpUrl(track.url)) return@withContext emptyList()
        runCatching {
            val request = Request.Builder()
                .url(track.url)
                .header("User-Agent", ServerStreamResolver.USER_AGENT)
                .header("Accept", "*/*")
                .build()
            subtitleClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val bytes = response.body?.bytes() ?: return@use emptyList()
                val text = decodeSubtitleBytes(bytes, isArabic = track.isArabic)
                parseSubtitleContent(text)
            }
        }.getOrDefault(emptyList())
    }

    private fun decodeSubtitleBytes(bytes: ByteArray, isArabic: Boolean): String {
        if (bytes.isEmpty()) return ""
        // Handle UTF-8 BOM
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        val utf8 = String(bytes, Charsets.UTF_8)
        // If Arabic subtitle contains replacement chars, fallback to Windows-1256 (Arabic ANSI)
        if (isArabic && utf8.contains('\uFFFD')) {
            return runCatching {
                String(bytes, Charset.forName("windows-1256"))
            }.getOrDefault(utf8)
        }
        return utf8
    }

    fun parseSubtitleContent(rawContent: String): List<SubtitleCue> {
        val cleaned = rawContent
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        if (cleaned.isBlank()) return emptyList()

        val cues = mutableListOf<SubtitleCue>()
        val blocks = cleaned.split(Regex("""\n{2,}"""))

        for (rawBlock in blocks) {
            val lines = rawBlock.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            if (lines.first().startsWith("WEBVTT", ignoreCase = true) ||
                lines.first().startsWith("NOTE", ignoreCase = true) ||
                lines.first().startsWith("STYLE", ignoreCase = true)
            ) {
                continue
            }

            val timeLineIndex = lines.indexOfFirst { it.contains("-->") && TIMESTAMP_LINE_REGEX.containsMatchIn(it) }
            if (timeLineIndex < 0) continue

            val timeParts = lines[timeLineIndex].split("-->")
            if (timeParts.size < 2) continue

            val startMs = parseTimestampMs(timeParts[0].trim())
            val endRaw = timeParts[1].trim().substringBefore(' ').substringBefore('\t')
            val endMs = parseTimestampMs(endRaw)
            if (startMs == null || endMs == null || endMs <= startMs) continue

            val textLines = lines.drop(timeLineIndex + 1)
                .map { cleanCueLine(it) }
                .filter { it.isNotBlank() }
            if (textLines.isEmpty()) continue

            cues.add(
                SubtitleCue(
                    startMs = startMs,
                    endMs = endMs,
                    text = textLines.joinToString("\n")
                )
            )
        }

        return cues.sortedBy { it.startMs }
    }

    private fun parseTimestampMs(raw: String): Long? {
        val normalized = raw.trim().replace(',', '.')
        val parts = normalized.split(':')
        return runCatching {
            when (parts.size) {
                3 -> {
                    val h = parts[0].toLong()
                    val m = parts[1].toLong()
                    val secParts = parts[2].split('.')
                    val s = secParts[0].toLong()
                    val ms = secParts.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLong() ?: 0L
                    (((h * 60L) + m) * 60L + s) * 1000L + ms
                }
                2 -> {
                    val m = parts[0].toLong()
                    val secParts = parts[1].split('.')
                    val s = secParts[0].toLong()
                    val ms = secParts.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLong() ?: 0L
                    (m * 60L + s) * 1000L + ms
                }
                else -> null
            }
        }.getOrNull()
    }

    private fun cleanCueLine(line: String): String {
        return line
            .replace(ASS_TAG_REGEX, "")
            .replace(HTML_TAG_REGEX, "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    fun findActiveCue(
        cues: List<SubtitleCue>,
        positionMs: Long,
        offsetMs: Long = 0L
    ): SubtitleCue? {
        if (cues.isEmpty()) return null
        val targetMs = positionMs - offsetMs
        var low = 0
        var high = cues.lastIndex
        var candidateIdx = -1

        while (low <= high) {
            val mid = (low + high) ushr 1
            val cue = cues[mid]
            if (cue.startMs <= targetMs) {
                candidateIdx = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }

        if (candidateIdx >= 0) {
            val cue = cues[candidateIdx]
            if (targetMs in cue.startMs..cue.endMs) {
                return cue
            }
        }
        return null
    }

    /**
     * Scores how well a parsed subtitle's timeline fits a video's actual duration.
     * Higher scores indicate a closer match (avoiding wrong-FPS, extended-cut, or forced-only tracks).
     */
    fun scoreTimingMatch(cues: List<SubtitleCue>, videoDurationMs: Long): Int {
        if (cues.isEmpty()) return -10_000
        var score = 0

        // Prefer full dialogue tracks over tiny forced-only snippets
        score += when {
            cues.size >= 300 -> 150
            cues.size >= 120 -> 110
            cues.size >= 50 -> 60
            cues.size >= 15 -> 10
            else -> -200
        }

        val firstStartMs = cues.first().startMs
        val lastEndMs = cues.maxOf { it.endMs }

        // Reward tracks with valid dialogue starting reasonably early
        if (firstStartMs in 0L..900_000L) {
            score += 30
        }

        if (videoDurationMs > 60_000L) {
            val endDiffMs = lastEndMs - videoDurationMs
            when {
                // Ideal: last line ends within 0..10 minutes before credits end (or up to 30s after)
                endDiffMs in -600_000L..30_000L -> {
                    val idealTarget = videoDurationMs - 180_000L // ~3 min credits allowance
                    val distMinutes = (abs(lastEndMs - idealTarget) / 60_000L).toInt()
                    score += (400 - distMinutes * 25).coerceAtLeast(220)
                }
                // Slightly early end (10..20 min before end)
                endDiffMs in -1_200_000L..-600_001L -> score += 120
                // Slight overshoot (30s..2min past video end)
                endDiffMs in 30_001L..120_000L -> score += 60
                // Major overshoot (>2min past video end) -> likely wrong cut or FPS
                endDiffMs > 120_000L -> score -= 350
                // Ends far too early (<65% of video duration) -> incomplete or mismatched
                lastEndMs < (videoDurationMs * 0.65).toLong() -> score -= 350
                else -> score -= 120
            }

            // Reward realistic coverage ratio across the runtime
            val coverage = (lastEndMs - firstStartMs).toDouble() / videoDurationMs.toDouble()
            if (coverage in 0.72..1.01) {
                score += 100
            }
        }

        return score
    }

    suspend fun selectBestMatchingTrack(
        candidates: List<OnlineSubtitleTrack>,
        videoDurationMs: Long,
        maxCandidates: Int = 5
    ): Pair<OnlineSubtitleTrack, List<SubtitleCue>>? = coroutineScope {
        if (candidates.isEmpty()) return@coroutineScope null
        val arabicCandidates = candidates.filter { it.isArabic }
        val pool = (if (arabicCandidates.isNotEmpty()) arabicCandidates else candidates)
            .take(maxCandidates.coerceAtLeast(1))

        val evaluated = pool.map { track ->
            async(Dispatchers.IO) {
                val cues = downloadAndParse(track)
                if (cues.isEmpty()) null
                else Triple(track, cues, scoreTimingMatch(cues, videoDurationMs))
            }
        }.awaitAll().filterNotNull()

        val best = evaluated.maxByOrNull { it.third } ?: return@coroutineScope null
        best.first to best.second
    }
}
