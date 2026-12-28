package com.example.data.subtitles

import android.content.Context
import android.util.Log
import com.example.data.repository.TmdbRepository
import com.example.util.NetworkErrorFormatter
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import kotlin.math.abs

data class SubtitleCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class SpokenAnchor(
    val positionMs: Long,
    val text: String
)

sealed interface SubtitleLoadState {
    data object Loading : SubtitleLoadState
    data class Translating(
        val translatedCount: Int,
        val totalCount: Int,
        val partialCues: List<SubtitleCue>,
        val statusNote: String? = null
    ) : SubtitleLoadState

    data class Ready(
        val cues: List<SubtitleCue>,
        val sourceLabel: String,
        val isCached: Boolean,
        val isAiTranslated: Boolean = false
    ) : SubtitleLoadState

    data class Unavailable(val reason: String) : SubtitleLoadState
}

data class RemoteSubtitleTrack(
    val id: String,
    val url: String,
    val lang: String,
    val fileName: String,
    val encoding: String? = null,
    val sourceName: String = "",
    val requiresAiTranslation: Boolean = false,
    val isEmbeddedStream: Boolean = false
)

class SubtitleManager(
    private val context: Context,
    private val tmdbRepository: TmdbRepository = TmdbRepository()
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val cacheDir: File by lazy {
        File(context.filesDir, "subtitles").apply {
            if (!exists()) mkdirs()
        }
    }

    // Fast in-memory cache for real-time AI dialogue translation (key: normalized spoken line)
    private val liveTranslationCache = ConcurrentHashMap<String, String>()

    private val translationSchema = Schema.obj(
        properties = mapOf(
            "translations" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "index" to Schema.integer(description = "Original cue index"),
                        "arabic" to Schema.string(description = "Natural Arabic subtitle translation")
                    )
                ),
                description = "Translated subtitle lines preserving cue order and indices"
            )
        )
    )

    private val syncMatchSchema = Schema.obj(
        properties = mapOf(
            "matches" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "spokenIndex" to Schema.integer(
                            description = "0-based index from the spokenLines array"
                        ),
                        "cueIndex" to Schema.integer(
                            description = "Exact cue index from candidateArabicCues matching that spoken line"
                        )
                    )
                ),
                description = "Chronologically ordered pairs of spoken lines matched to Arabic subtitle cues; empty if no clear sequence matches"
            ),
            "confidence" to Schema.double(
                description = "Overall sequence alignment confidence score from 0.0 to 1.0"
            )
        )
    )

    private val systemPrompt = content {
        text(
            "You are an expert Arabic cinema and TV subtitle translator. " +
                "Translate movie and series dialogue lines into natural, expressive, concise Modern Standard Arabic " +
                "suited for TV subtitles. Preserve emotional tone, idioms, speaker intent, and exact cue indices in JSON."
        )
    }

    private val liveDialogueSystemPrompt = content {
        text(
            "You are a real-time Arabic subtitle translator for movies and TV shows. " +
                "Translate ONLY the current spoken line into concise, accurate, natural Modern Standard Arabic " +
                "suitable for TV subtitles, using any provided previous line strictly for context (do not translate the previous line). " +
                "Return ONLY the Arabic translation text with no quotes, explanations, or commentary."
        )
    }

    private val syncSystemPrompt = content {
        text(
            "You align movie/TV Arabic subtitles to spoken English dialogue timestamps. " +
                "You receive a chronological list of spoken English lines (with spokenIndex and startSec) " +
                "and a chronological list of candidate Arabic subtitle cues (with index and startSec). " +
                "Match each spoken English line to the exact Arabic cue with the same meaning AND " +
                "consistent relative timing (cue.startSec - spoken.startSec must be nearly constant across matched lines, within ~3.5 seconds). " +
                "Never match generic filler phrases unless neighboring lines confirm the same time offset. " +
                "Return an empty matches array and low confidence if no reliable sequence match exists."
        )
    }

    private fun translationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = translationSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun syncConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = syncMatchSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = translationConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = translationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    // Ultra-low-latency model strictly for real-time spoken dialogue lines from the active video stream
    private val liveDialogueModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 512
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = liveDialogueSystemPrompt
        )
    }

    // Failover model for live spoken dialogue translation on transient 429/503/timeout failures
    private val liveDialogueFallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = liveDialogueSystemPrompt
        )
    }

    private val primarySyncModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = syncConfig(ThinkingLevel.LOW),
            systemInstruction = syncSystemPrompt
        )
    }

    private val fallbackSyncModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = syncConfig(ThinkingLevel.MINIMAL),
            systemInstruction = syncSystemPrompt
        )
    }

    fun getCacheFile(tmdbId: Int, isTv: Boolean, season: Int, episode: Int): File {
        val name = if (isTv) {
            "tv_${tmdbId}_s${season}_e${episode}_ar.srt"
        } else {
            "movie_${tmdbId}_ar.srt"
        }
        return File(cacheDir, name)
    }

    fun containsArabicLetters(text: String): Boolean {
        return text.any { it in '\u0600'..'\u06FF' || it in '\u0750'..'\u077F' }
    }

    private fun hasArabicCues(cues: List<SubtitleCue>): Boolean {
        return cues.any { containsArabicLetters(it.text) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.ROOT)
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryModel,
        fallback: GenerativeModel = fallbackModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        fallbackTimeoutMs: Long = FALLBACK_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary Gemini model hit transient error; falling back", e)
        }
        return withTimeout(fallbackTimeoutMs) { block(fallback) }
    }

    fun getCachedLiveTranslation(rawLine: String): String? {
        val cleaned = cleanSpokenLine(rawLine)
        if (cleaned.isBlank()) return null
        if (containsArabicLetters(cleaned)) return cleaned
        return liveTranslationCache[cleaned.lowercase(Locale.ROOT).trim()]
    }

    /**
     * Real-time spoken dialogue translation (for embedded video stream cues like WebVTT/CEA-608/TTML).
     * Optionally uses the previous spoken line strictly for pronoun/gender/tone context.
     */
    suspend fun translateLiveLineToArabic(
        rawLine: String,
        previousLine: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleaned = cleanSpokenLine(rawLine)
        if (cleaned.isBlank()) return@withContext Result.success("")
        if (containsArabicLetters(cleaned)) return@withContext Result.success(cleaned)

        val cacheKey = cleaned.lowercase(Locale.ROOT).trim()
        liveTranslationCache[cacheKey]?.let { cached ->
            return@withContext Result.success(cached)
        }

        val cleanedPrev = previousLine?.let { cleanSpokenLine(it) }?.takeIf { it.isNotBlank() && it != cleaned }
        val prompt = if (cleanedPrev != null) {
            "Previous line (context only, DO NOT translate):\n\"$cleanedPrev\"\n\nTranslate this current line to Arabic:\n$cleaned"
        } else {
            cleaned
        }

        try {
            val translated = runWithFallback(
                primary = liveDialogueModel,
                fallback = liveDialogueFallbackModel,
                primaryTimeoutMs = LIVE_LINE_TIMEOUT_MS,
                fallbackTimeoutMs = LIVE_LINE_FALLBACK_TIMEOUT_MS
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString().trim()
            }
            if (translated.isNotBlank() && containsArabicLetters(translated)) {
                if (liveTranslationCache.size > 600) {
                    liveTranslationCache.clear()
                }
                liveTranslationCache[cacheKey] = translated
                Result.success(translated)
            } else {
                Result.failure(IllegalStateException("لم يُرجع الذكاء الاصطناعي نص ترجمة عربية صالح"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Live AI subtitle translation failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Multi-line Smart AI Auto-Sync: aligns a rolling sequence of timestamped spoken English lines
     * against chronological Arabic SRT cues and returns a consensus offset delta (ms).
     */
    suspend fun computeMultiLineSmartSyncOffsetMs(
        spokenAnchors: List<SpokenAnchor>,
        cues: List<SubtitleCue>,
        currentOffsetMs: Long = 0L,
        searchWindowMs: Long = 90_000L
    ): Long? = withContext(Dispatchers.IO) {
        if (cues.isEmpty() || spokenAnchors.isEmpty()) return@withContext null

        val normalizedAnchors = spokenAnchors
            .mapNotNull { anchor ->
                val cleaned = cleanSpokenLine(anchor.text)
                if (cleaned.length < 4) null else SpokenAnchor(anchor.positionMs.coerceAtLeast(0L), cleaned)
            }
            .takeLast(5)
        if (normalizedAnchors.isEmpty()) return@withContext null

        val latestAnchor = normalizedAnchors.last()
        val estimatedCuePosMs = (latestAnchor.positionMs + currentOffsetMs).coerceAtLeast(0L)
        val candidates = cues
            .filter { abs(it.startMs - estimatedCuePosMs) <= searchWindowMs }
            .sortedBy { abs(it.startMs - estimatedCuePosMs) }
            .take(60)
            .sortedBy { it.startMs }
        if (candidates.isEmpty()) return@withContext null

        try {
            val spokenArray = JSONArray()
            normalizedAnchors.forEachIndexed { idx, anchor ->
                spokenArray.put(
                    JSONObject().apply {
                        put("spokenIndex", idx)
                        put("startSec", formatSecondsOneDecimal(anchor.positionMs))
                        put("text", anchor.text.replace("\n", " "))
                    }
                )
            }

            val candidateArray = JSONArray()
            candidates.forEach { cue ->
                candidateArray.put(
                    JSONObject().apply {
                        put("index", cue.index)
                        put("startSec", formatSecondsOneDecimal(cue.startMs))
                        put("text", cue.text.replace("\n", " "))
                    }
                )
            }

            val prompt = "spokenLines:\n$spokenArray\n\ncandidateArabicCues:\n$candidateArray"
            val jsonResponse = runWithFallback(
                primary = primarySyncModel,
                fallback = fallbackSyncModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonResponse.isBlank()) return@withContext null

            val parsed = JSONObject(jsonResponse)
            val confidence = parsed.optDouble("confidence", 0.0)
            val matchesArray = parsed.optJSONArray("matches") ?: return@withContext null
            val matchedPairs = buildList {
                for (i in 0 until matchesArray.length()) {
                    val item = matchesArray.optJSONObject(i) ?: continue
                    val spokenIdx = item.optInt("spokenIndex", -1)
                    val cueIdx = item.optInt("cueIndex", -1)
                    if (spokenIdx >= 0 && cueIdx >= 0) {
                        add(spokenIdx to cueIdx)
                    }
                }
            }

            computeConsensusOffsetMs(
                anchors = normalizedAnchors,
                matchedPairs = matchedPairs,
                cues = candidates,
                confidence = confidence
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Multi-line smart AI subtitle sync failed: ${e.message}", e)
            null
        }
    }

    /**
     * Backward-compatible single-line wrapper delegating to multi-line sequence alignment.
     */
    suspend fun computeSmartSyncOffsetMs(
        spokenLine: String,
        spokenPositionMs: Long,
        cues: List<SubtitleCue>,
        currentOffsetMs: Long = 0L,
        searchWindowMs: Long = 90_000L
    ): Long? {
        val cleaned = cleanSpokenLine(spokenLine)
        if (cleaned.length < 16) return null
        return computeMultiLineSmartSyncOffsetMs(
            spokenAnchors = listOf(SpokenAnchor(spokenPositionMs, cleaned)),
            cues = cues,
            currentOffsetMs = currentOffsetMs,
            searchWindowMs = searchWindowMs
        )
    }

    /**
     * Online Arabic Subtitles Pipeline with Playback-Position-Priority AI Translation:
     * 1. Check valid local Arabic cache first.
     * 2. Resolve IMDb ID via TMDB external_ids.
     * 3. Query OpenSubtitles REST API and Stremio OpenSubtitles v3 addon for Arabic tracks.
     * 4. If no native Arabic track exists (or when AI mode is selected) -> download best clean English
     *    track and translate via Firebase AI Logic (Gemini), starting from the user's current
     *    playback second first so spoken dialogue matches immediately!
     */
    fun loadMandatoryArabicSubtitles(
        tmdbId: Int,
        isTv: Boolean,
        season: Int = 1,
        episode: Int = 1,
        forceRefresh: Boolean = false,
        preferAiTranslation: Boolean = false,
        priorityPositionProvider: () -> Long = { 0L }
    ): Flow<SubtitleLoadState> = flow {
        emit(SubtitleLoadState.Loading)

        val cacheFile = getCacheFile(tmdbId, isTv, season, episode)

        // 1. Check valid Arabic local cache
        if (!forceRefresh && !preferAiTranslation && cacheFile.exists() && cacheFile.length() > 20) {
            val cachedText = runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrNull()
            if (!cachedText.isNullOrBlank()) {
                val cues = SubtitleParser.parseSrtOrVtt(cachedText)
                if (cues.isNotEmpty() && hasArabicCues(cues)) {
                    emit(
                        SubtitleLoadState.Ready(
                            cues = cues,
                            sourceLabel = "ترجمة عربية أونلاين (محفوظة)",
                            isCached = true
                        )
                    )
                    return@flow
                }
            }
        }

        // 2. Resolve IMDb ID
        val imdbId = if (tmdbId > 0) tmdbRepository.getImdbId(tmdbId, isTv) else null
        if (imdbId.isNullOrBlank()) {
            emit(SubtitleLoadState.Unavailable("لم يتم العثور على معرف الترجمة لهذا العمل"))
            return@flow
        }

        // 3. Fetch direct online Arabic tracks from OpenSubtitles REST API first (unless user requested AI mode)
        if (!preferAiTranslation) {
            val directArabicTracks = fetchOpenSubtitlesRestArabicTracks(imdbId, isTv, season, episode)
            for (track in directArabicTracks.take(4)) {
                val rawText = downloadSubtitleText(track.url, track.encoding)
                if (!rawText.isNullOrBlank()) {
                    val cues = SubtitleParser.parseSrtOrVtt(rawText)
                    if (cues.isNotEmpty() && hasArabicCues(cues)) {
                        saveCuesToCache(cacheFile, cues)
                        emit(
                            SubtitleLoadState.Ready(
                                cues = cues,
                                sourceLabel = "ترجمة عربية أونلاين (Arabic)",
                                isCached = false
                            )
                        )
                        return@flow
                    }
                }
            }
        }

        // 4. Query Stremio OpenSubtitles v3 addon (Arabic + English source tracks for Gemini AI)
        val stremioTracks = fetchStremioTracks(imdbId, isTv, season, episode)
        if (!preferAiTranslation) {
            val stremioArabic = stremioTracks
                .filter { track ->
                    val l = track.lang.lowercase(Locale.ROOT)
                    (l == "ara" || l == "ar" || l.contains("arab")) &&
                        !track.fileName.lowercase(Locale.ROOT).endsWith(".sub")
                }
                .sortedByDescending { rankReleaseQuality(it.fileName) }
                .firstOrNull()

            if (stremioArabic != null) {
                val rawText = downloadSubtitleText(stremioArabic.url, stremioArabic.encoding)
                if (!rawText.isNullOrBlank()) {
                    val cues = SubtitleParser.parseSrtOrVtt(rawText)
                    if (cues.isNotEmpty() && hasArabicCues(cues)) {
                        saveCuesToCache(cacheFile, cues)
                        emit(
                            SubtitleLoadState.Ready(
                                cues = cues,
                                sourceLabel = "ترجمة عربية أونلاين (Arabic)",
                                isCached = false
                            )
                        )
                        return@flow
                    }
                }
            }
        }

        // 5. Fallback: pick cleanest FULL English dialogue track & translate via Firebase AI Logic
        // (never feed arbitrary foreign-language or forced/signs tracks into AI translation)
        val stremioEnglish = stremioTracks
            .filter { track ->
                val l = track.lang.lowercase(Locale.ROOT)
                (l == "eng" || l == "en" || l.contains("english")) &&
                    !track.fileName.lowercase(Locale.ROOT).endsWith(".sub")
            }
            .sortedByDescending { rankReleaseQuality(it.fileName) }

        val restEnglish = fetchOpenSubtitlesRestTracksByLang(imdbId, isTv, season, episode, "eng")
            .sortedByDescending { rankReleaseQuality(it.fileName) }

        val candidateSourceTracks = (stremioEnglish + restEnglish)
            .distinctBy { it.url }
            .take(5)

        if (candidateSourceTracks.isEmpty()) {
            emit(SubtitleLoadState.Unavailable("لا تتوفر ترجمة إنجليزية مصدرية للترجمة الذكية حالياً"))
            return@flow
        }

        var sourceCues: List<SubtitleCue> = emptyList()
        for (candidate in candidateSourceTracks) {
            val rawText = downloadSubtitleText(candidate.url, candidate.encoding)
            if (!rawText.isNullOrBlank()) {
                val parsed = SubtitleParser.parseSrtOrVtt(rawText)
                if (parsed.size >= 15 || (sourceCues.isEmpty() && parsed.isNotEmpty())) {
                    sourceCues = parsed
                    if (parsed.size >= 15) break
                }
            }
        }

        if (sourceCues.isEmpty()) {
            emit(SubtitleLoadState.Unavailable("تعذر تحميل ملف الترجمة أونلاين لبدء الترجمة الذكية"))
            return@flow
        }

        try {
            val outcome = translateCuesWithGeminiPriority(
                sourceCues = sourceCues,
                priorityPositionProvider = priorityPositionProvider
            ) { done, total, partial, note ->
                emit(SubtitleLoadState.Translating(done, total, partial, note))
            }

            if (outcome.cues.isNotEmpty() && outcome.translatedCount > 0) {
                if (outcome.lastError == null &&
                    hasArabicCues(outcome.cues) &&
                    outcome.translatedCount >= (sourceCues.size * 0.85f).toInt()
                ) {
                    saveCuesToCache(cacheFile, outcome.cues)
                }
                val label = if (outcome.lastError != null) {
                    "ترجمة ذكية AI (جزئية ${outcome.translatedCount}/${sourceCues.size})"
                } else {
                    "ترجمة عربية ذكية (Gemini AI)"
                }
                emit(
                    SubtitleLoadState.Ready(
                        cues = outcome.cues,
                        sourceLabel = label,
                        isCached = false,
                        isAiTranslated = true
                    )
                )
            } else {
            val reason = NetworkErrorFormatter.sanitizeMessage(
                outcome.lastError,
                "تعذر إتمام الترجمة الفورية بالذكاء الاصطناعي"
            )
            emit(SubtitleLoadState.Unavailable(reason))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini subtitle translation timed out", e)
            emit(SubtitleLoadState.Unavailable("انتهت مهلة الترجمة الفورية بالذكاء الاصطناعي"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini subtitle translation failed", e)
            emit(SubtitleLoadState.Unavailable(NetworkErrorFormatter.format(e, "تعذر إتمام الترجمة الفورية")))
        }
    }.flowOn(Dispatchers.IO)

    suspend fun getAvailableSubtitleTracks(
        tmdbId: Int,
        isTv: Boolean,
        season: Int = 1,
        episode: Int = 1,
        hasEmbeddedStreamSubtitles: Boolean = false,
        embeddedStreamLang: String? = null
    ): List<RemoteSubtitleTrack> = withContext(Dispatchers.IO) {
        val smartAiOption = if (hasEmbeddedStreamSubtitles) {
            val normalizedLang = embeddedStreamLang?.trim()?.lowercase(Locale.ROOT).orEmpty()
            val isEmbeddedArabic = normalizedLang == "ar" || normalizedLang == "ara" ||
                normalizedLang == "arb" || normalizedLang.startsWith("ar-") || normalizedLang.startsWith("ar_")
            if (isEmbeddedArabic) {
                listOf(
                    RemoteSubtitleTrack(
                        id = EMBEDDED_AI_TRACK_ID,
                        url = EMBEDDED_AI_TRACK_ID,
                        lang = embeddedStreamLang ?: "ar",
                        fileName = "ترجمة عربية مدمجة مع الفيديو (الأولوية عن الأونلاين)",
                        sourceName = "مدمجة داخل البث • تزامن 100%",
                        requiresAiTranslation = false,
                        isEmbeddedStream = true
                    )
                )
            } else {
                val langText = embeddedStreamLang?.uppercase(Locale.ROOT)?.takeIf { it.isNotBlank() } ?: "STREAM"
                listOf(
                    RemoteSubtitleTrack(
                        id = EMBEDDED_AI_TRACK_ID,
                        url = EMBEDDED_AI_TRACK_ID,
                        lang = embeddedStreamLang ?: "en",
                        fileName = "ترجمة ذكية متزامنة مع الصوت ($langText → عربي AI)",
                        sourceName = "دقة تزامن 100% مع الكلام الفعلي",
                        requiresAiTranslation = true,
                        isEmbeddedStream = true
                    )
                )
            }
        } else {
            listOf(
                RemoteSubtitleTrack(
                    id = AI_SMART_UNIVERSAL_ID,
                    url = AI_SMART_UNIVERSAL_ID,
                    lang = "ar",
                    fileName = "ترجمة ذكية AI لجميع السيرفرات (Gemini)",
                    sourceName = "ذكاء اصطناعي فائق التزامن مع المشهد الحالي",
                    requiresAiTranslation = true,
                    isEmbeddedStream = false
                )
            )
        }

        if (tmdbId <= 0) return@withContext smartAiOption
        val imdbId = tmdbRepository.getImdbId(tmdbId, isTv) ?: return@withContext smartAiOption

        val restArabic = fetchOpenSubtitlesRestArabicTracks(imdbId, isTv, season, episode)
            .sortedByDescending { rankReleaseQuality(it.fileName) }
            .map {
                it.copy(sourceName = "OpenSubtitles Arabic", requiresAiTranslation = false)
            }
        val stremioTracks = fetchStremioTracks(imdbId, isTv, season, episode)
        val stremioArabic = stremioTracks.filter { track ->
            val l = track.lang.lowercase(Locale.ROOT)
            (l == "ara" || l == "ar" || l.contains("arab")) &&
                !track.fileName.lowercase(Locale.ROOT).endsWith(".sub")
        }
            .sortedByDescending { rankReleaseQuality(it.fileName) }
            .map { it.copy(sourceName = "Stremio Arabic", requiresAiTranslation = false) }

        val englishForAi = stremioTracks.filter { track ->
            val l = track.lang.lowercase(Locale.ROOT)
            (l == "eng" || l == "en" || l.contains("english")) &&
                !track.fileName.lowercase(Locale.ROOT).endsWith(".sub")
        }
            .ifEmpty { fetchOpenSubtitlesRestTracksByLang(imdbId, isTv, season, episode, "eng") }
            .sortedByDescending { rankReleaseQuality(it.fileName) }
            .take(4)
            .map {
                it.copy(sourceName = "ترجمة عربية ذكية (Gemini AI)", requiresAiTranslation = true)
            }

        (smartAiOption + restArabic + stremioArabic + englishForAi)
            .distinctBy { it.id.ifBlank { it.url } }
    }

    fun loadSpecificSubtitleTrack(
        tmdbId: Int,
        isTv: Boolean,
        season: Int = 1,
        episode: Int = 1,
        track: RemoteSubtitleTrack,
        priorityPositionProvider: () -> Long = { 0L }
    ): Flow<SubtitleLoadState> = flow {
        if (track.isEmbeddedStream) {
            emit(
                SubtitleLoadState.Ready(
                    cues = emptyList(),
                    sourceLabel = "ترجمة ذكية AI متزامنة مع الصوت",
                    isCached = false,
                    isAiTranslated = true
                )
            )
            return@flow
        }

        if (track.id == AI_SMART_UNIVERSAL_ID || track.url == AI_SMART_UNIVERSAL_ID) {
            emitAll(
                loadMandatoryArabicSubtitles(
                    tmdbId = tmdbId,
                    isTv = isTv,
                    season = season,
                    episode = episode,
                    forceRefresh = false,
                    preferAiTranslation = true,
                    priorityPositionProvider = priorityPositionProvider
                )
            )
            return@flow
        }

        emit(SubtitleLoadState.Loading)
        val cacheFile = getCacheFile(tmdbId, isTv, season, episode)

        val rawText = downloadSubtitleText(track.url, track.encoding)
        if (rawText.isNullOrBlank()) {
            emit(SubtitleLoadState.Unavailable("تعذر تحميل ملف الترجمة المختار"))
            return@flow
        }

        val parsedCues = SubtitleParser.parseSrtOrVtt(rawText)
        if (parsedCues.isEmpty()) {
            emit(SubtitleLoadState.Unavailable("ملف الترجمة المختار فارغ"))
            return@flow
        }

        if (!track.requiresAiTranslation && hasArabicCues(parsedCues)) {
            saveCuesToCache(cacheFile, parsedCues)
            emit(
                SubtitleLoadState.Ready(
                    cues = parsedCues,
                    sourceLabel = "ترجمة: ${track.fileName.ifBlank { "عربي أونلاين" }}",
                    isCached = false
                )
            )
            return@flow
        }

        try {
            val outcome = translateCuesWithGeminiPriority(
                sourceCues = parsedCues,
                priorityPositionProvider = priorityPositionProvider
            ) { done, total, partial, note ->
                emit(SubtitleLoadState.Translating(done, total, partial, note))
            }
            if (outcome.cues.isNotEmpty() && outcome.translatedCount > 0) {
                if (outcome.lastError == null &&
                    hasArabicCues(outcome.cues) &&
                    outcome.translatedCount >= (parsedCues.size * 0.85f).toInt()
                ) {
                    saveCuesToCache(cacheFile, outcome.cues)
                }
                emit(
                    SubtitleLoadState.Ready(
                        cues = outcome.cues,
                        sourceLabel = "ترجمة ذكية AI: ${track.fileName.ifBlank { "Gemini" }}",
                        isCached = false,
                        isAiTranslated = true
                    )
                )
            } else {
                emit(
                    SubtitleLoadState.Unavailable(
                        NetworkErrorFormatter.sanitizeMessage(outcome.lastError, "تعذر ترجمة الملف المختار")
                    )
                )
            }
        } catch (e: TimeoutCancellationException) {
            emit(SubtitleLoadState.Unavailable("انتهت مهلة الترجمة الفورية"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(SubtitleLoadState.Unavailable(NetworkErrorFormatter.format(e, "تعذر إتمام الترجمة")))
        }
    }.flowOn(Dispatchers.IO)

    private data class TranslationOutcome(
        val cues: List<SubtitleCue>,
        val translatedCount: Int,
        val lastError: String?
    )

    /**
     * Translates cues starting from the user's current playback timestamp outward,
     * emitting ONLY translated Arabic cues so untranslated English never leaks to screen.
     */
    private suspend fun translateCuesWithGeminiPriority(
        sourceCues: List<SubtitleCue>,
        priorityPositionProvider: () -> Long,
        onProgress: suspend (done: Int, total: Int, partialCues: List<SubtitleCue>, note: String?) -> Unit
    ): TranslationOutcome {
        val translatableCues = sourceCues.filter { cleanSpokenLine(it.text).isNotBlank() }
        if (translatableCues.isEmpty()) {
            return TranslationOutcome(emptyList(), 0, "ملف الحوارات لا يحتوي على نصوص قابلة للترجمة")
        }

        val total = translatableCues.size
        val translatedByPos = arrayOfNulls<SubtitleCue>(total)
        val batchSize = 15
        val batchRanges = mutableListOf<IntRange>()
        for (start in 0 until total step batchSize) {
            batchRanges.add(start until minOf(start + batchSize, total))
        }

        val completedBatches = mutableSetOf<Int>()
        val batchAttempts = IntArray(batchRanges.size)
        var translatedCuesCount = 0
        var consecutiveFailures = 0
        var lastError: String? = null

        while (completedBatches.size < batchRanges.size) {
            currentCoroutineContext().ensureActive()

            val currentPos = priorityPositionProvider().coerceAtLeast(0L)
            val targetBatchIdx = pickNextPriorityBatch(
                batchRanges = batchRanges,
                completedBatches = completedBatches,
                sourceCues = translatableCues,
                playbackPosMs = currentPos
            ) ?: break

            batchAttempts[targetBatchIdx]++
            val range = batchRanges[targetBatchIdx]
            val batch = translatableCues.subList(range.first, range.last + 1)

            val batchResult = translateSingleBatch(batch)
            if (batchResult.isSuccess) {
                val translatedMap = batchResult.getOrDefault(emptyMap())
                var matchedInBatch = 0
                for (i in range) {
                    val orig = translatableCues[i]
                    val ar = translatedMap[orig.index]
                    if (!ar.isNullOrBlank() && containsArabicLetters(ar)) {
                        if (translatedByPos[i] == null) {
                            translatedCuesCount++
                        }
                        translatedByPos[i] = orig.copy(text = ar)
                        matchedInBatch++
                    }
                }
                if (matchedInBatch > 0) {
                    completedBatches.add(targetBatchIdx)
                    consecutiveFailures = 0
                    val arabicOnlyCues = translatedByPos.filterNotNull()
                    onProgress(
                        translatedCuesCount,
                        total,
                        arabicOnlyCues,
                        null
                    )
                } else {
                    consecutiveFailures++
                    lastError = "لم تتطابق أرقام سطور الترجمة الذكية مع الدفعة"
                    if (batchAttempts[targetBatchIdx] >= 2) {
                        completedBatches.add(targetBatchIdx)
                    } else {
                        delay(800L)
                    }
                    if (consecutiveFailures >= 3) break
                }
            } else {
                val err = batchResult.exceptionOrNull()
                if (err is CancellationException) throw err
                val errMsg = NetworkErrorFormatter.format(err, "تعذرت ترجمة دفعة من الحوارات")
                lastError = errMsg
                consecutiveFailures++
                Log.e(TAG, "Batch $targetBatchIdx attempt ${batchAttempts[targetBatchIdx]} failed: $errMsg", err)

                // Immediately abort on fatal App Check / HTTP 403 / 401 / 400 errors so error surfaces clearly
                val rawLower = (err?.message ?: err?.localizedMessage).orEmpty().lowercase(Locale.ROOT)
                if ("app check" in rawLower || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(rawLower)) {
                    break
                }
                if (batchAttempts[targetBatchIdx] >= 2) {
                    completedBatches.add(targetBatchIdx)
                } else {
                    delay(1_200L)
                }
                // Stop retrying blindly after 3 consecutive failures
                if (consecutiveFailures >= 3) {
                    break
                }
            }
        }

        return TranslationOutcome(
            cues = translatedByPos.filterNotNull(),
            translatedCount = translatedCuesCount,
            lastError = lastError
        )
    }

    private fun pickNextPriorityBatch(
        batchRanges: List<IntRange>,
        completedBatches: Set<Int>,
        sourceCues: List<SubtitleCue>,
        playbackPosMs: Long
    ): Int? {
        val pending = batchRanges.indices.filter { it !in completedBatches }
        if (pending.isEmpty()) return null

        val activeCueIdx = sourceCues.indexOfFirst { it.endMs >= playbackPosMs }.coerceAtLeast(0)
        val desiredBatchIdx = batchRanges.indexOfFirst { activeCueIdx in it }.coerceAtLeast(0)

        // Prioritize the batch at playbackPosMs, then ahead (+1, +2...), then just before (-1, -2...)
        return pending.minByOrNull { idx ->
            val diff = idx - desiredBatchIdx
            if (diff >= 0) diff * 2 else (-diff) * 2 + 1
        }
    }

    private suspend fun translateSingleBatch(
        batch: List<SubtitleCue>
    ): Result<Map<Int, String>> {
        val inputJsonArray = JSONArray()
        batch.forEach { cue ->
            val cleaned = cleanSpokenLine(cue.text)
            if (cleaned.isNotBlank()) {
                inputJsonArray.put(
                    JSONObject().apply {
                        put("index", cue.index)
                        put("text", cleaned)
                    }
                )
            }
        }
        if (inputJsonArray.length() == 0) {
            return Result.failure(IllegalStateException("لا توجد حوارات نصية في هذه الدفعة"))
        }
        val prompt = "Translate these subtitle cues into natural Arabic matching the spoken dialogue:\n$inputJsonArray"

        return try {
            val jsonResponse = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonResponse.isBlank()) {
                return Result.failure(IllegalStateException("نموذج الذكاء الاصطناعي أرجع استجابة فارغة"))
            }

            val parsed = JSONObject(jsonResponse)
            val translationsArray = parsed.optJSONArray("translations")
                ?: return Result.failure(IllegalStateException("استجابة الترجمة لا تحتوي على عناصر صالحة"))

            val translatedMap = mutableMapOf<Int, String>()
            for (i in 0 until translationsArray.length()) {
                val item = translationsArray.optJSONObject(i) ?: continue
                val idx = item.optInt("index", item.optString("index").toIntOrNull() ?: -1)
                val arText = item.optString("arabic").trim()
                if (idx >= 0 && arText.isNotBlank() && containsArabicLetters(arText)) {
                    translatedMap[idx] = arText
                }
            }
            if (translatedMap.isEmpty()) {
                return Result.failure(IllegalStateException("لم يُرجع الذكاء الاصطناعي ترجمة عربية صالحة"))
            }
            Result.success(translatedMap)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun fetchOpenSubtitlesRestArabicTracks(
        imdbId: String,
        isTv: Boolean,
        season: Int,
        episode: Int
    ): List<RemoteSubtitleTrack> = fetchOpenSubtitlesRestTracksByLang(imdbId, isTv, season, episode, "ara")

    private suspend fun fetchOpenSubtitlesRestTracksByLang(
        imdbId: String,
        isTv: Boolean,
        season: Int,
        episode: Int,
        subLang: String
    ): List<RemoteSubtitleTrack> = withContext(Dispatchers.IO) {
        val numericId = imdbId.removePrefix("tt").trim()
        if (numericId.isBlank()) return@withContext emptyList()

        val url = if (isTv) {
            "https://rest.opensubtitles.org/search/episode-$episode/imdbid-$numericId/season-$season/sublanguageid-$subLang"
        } else {
            "https://rest.opensubtitles.org/search/imdbid-$numericId/sublanguageid-$subLang"
        }

        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "TemporaryUserAgent")
                .header("X-User-Agent", "TemporaryUserAgent")
                .build()

            val body = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                resp.body?.string()
            } ?: return@runCatching emptyList()

            val arr = JSONArray(body)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val downloadUrl = obj.optString("SubDownloadLink")
                    val format = obj.optString("SubFormat").lowercase(Locale.ROOT)
                    if (downloadUrl.isBlank()) continue
                    if (format.isNotBlank() && format != "srt" && format != "vtt") continue
                    add(
                        RemoteSubtitleTrack(
                            id = obj.optString("IDSubtitleFile"),
                            url = downloadUrl,
                            lang = subLang,
                            fileName = obj.optString("SubFileName"),
                            encoding = obj.optString("SubEncoding").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }.sortedByDescending { track ->
                val enc = track.encoding.orEmpty().lowercase(Locale.ROOT)
                val utfBonus = if (enc.contains("utf")) 10 else 0
                utfBonus + rankReleaseQuality(track.fileName)
            }
        }.getOrElse {
            Log.w(TAG, "Failed fetching OpenSubtitles REST ($subLang): ${it.message}")
            emptyList()
        }
    }

    private suspend fun fetchStremioTracks(
        imdbId: String,
        isTv: Boolean,
        season: Int,
        episode: Int
    ): List<RemoteSubtitleTrack> = withContext(Dispatchers.IO) {
        val url = if (isTv) {
            "https://opensubtitles-v3.strem.io/subtitles/series/$imdbId:$season:$episode.json"
        } else {
            "https://opensubtitles-v3.strem.io/subtitles/movie/$imdbId.json"
        }

        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "Mozilla/5.0")
                .build()
            val body = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                resp.body?.string()
            } ?: return@runCatching emptyList()

            val json = JSONObject(body)
            val arr = json.optJSONArray("subtitles") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val subUrl = obj.optString("url")
                    if (subUrl.isBlank()) continue
                    add(
                        RemoteSubtitleTrack(
                            id = obj.optString("id"),
                            url = subUrl,
                            lang = obj.optString("lang"),
                            fileName = obj.optString("subtitleFileName"),
                            encoding = obj.optString("SubEncoding").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        }.getOrElse {
            Log.w(TAG, "Failed fetching Stremio subtitles list: ${it.message}")
            emptyList()
        }
    }

    private suspend fun downloadSubtitleText(
        url: String,
        encodingHint: String? = null
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "TemporaryUserAgent")
                .build()
            val rawBytes = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                resp.body?.bytes()
            } ?: return@runCatching null

            decodeSubtitleBytes(rawBytes, encodingHint)
        }.getOrNull()
    }

    private fun saveCuesToCache(file: File, cues: List<SubtitleCue>) {
        runCatching {
            val srtContent = SubtitleParser.serializeToSrt(cues)
            file.writeText(srtContent, Charsets.UTF_8)
        }.onFailure {
            Log.w(TAG, "Could not save subtitle cache: ${it.message}")
        }
    }

    companion object {
        const val EMBEDDED_AI_TRACK_ID = "embedded_ai_live"
        const val AI_SMART_UNIVERSAL_ID = "ai_smart_universal"

        private const val TAG = "SubtitleManager"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val LIVE_LINE_TIMEOUT_MS = 8_000L
        private const val LIVE_LINE_FALLBACK_TIMEOUT_MS = 15_000L
        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val SDH_BRACKETS_REGEX = Regex("""\[[^\]]*]|\([^)]*\)""")
        private val MUSIC_NOTES_REGEX = Regex("""[♪♫#]+""")
        private val MULTI_SPACE_REGEX = Regex("""\s+""")

        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )

        private const val MAX_SYNC_OFFSET_MS = 120_000L
        private const val SYNC_CLUSTER_TOLERANCE_MS = 3_500L
        private const val MIN_MULTI_LINE_CONFIDENCE = 0.78
        private const val MIN_SINGLE_LINE_CONFIDENCE = 0.90
        private const val MIN_SINGLE_LINE_LENGTH = 16

        private fun formatSecondsOneDecimal(ms: Long): String {
            return String.format(Locale.US, "%.1f", ms.coerceAtLeast(0L) / 1000.0)
        }

        /**
         * Verifies matched (spokenIndex, cueIndex) pairs agree on a consistent time offset
         * within ±3.5s and returns the median offset delta (ms), or null if ambiguous/inconsistent.
         */
        fun computeConsensusOffsetMs(
            anchors: List<SpokenAnchor>,
            matchedPairs: List<Pair<Int, Int>>,
            cues: List<SubtitleCue>,
            confidence: Double
        ): Long? {
            if (anchors.isEmpty() || matchedPairs.isEmpty() || cues.isEmpty()) return null
            val cueByIndex = cues.associateBy { it.index }
            val seenSpokenIndices = mutableSetOf<Int>()

            val validMatches = matchedPairs.mapNotNull { (spokenIdx, cueIdx) ->
                if (spokenIdx !in anchors.indices || !seenSpokenIndices.add(spokenIdx)) return@mapNotNull null
                val anchor = anchors[spokenIdx]
                val cue = cueByIndex[cueIdx] ?: return@mapNotNull null
                val deltaMs = cue.startMs - anchor.positionMs
                if (abs(deltaMs) > MAX_SYNC_OFFSET_MS) return@mapNotNull null
                anchor to deltaMs
            }

            if (validMatches.isEmpty()) return null

            if (validMatches.size == 1) {
                val (anchor, deltaMs) = validMatches.first()
                return if (confidence >= MIN_SINGLE_LINE_CONFIDENCE && anchor.text.length >= MIN_SINGLE_LINE_LENGTH) {
                    deltaMs
                } else {
                    null
                }
            }

            if (confidence < MIN_MULTI_LINE_CONFIDENCE) return null

            val deltas = validMatches.map { it.second }
            val bestCluster = deltas
                .map { center -> deltas.filter { abs(it - center) <= SYNC_CLUSTER_TOLERANCE_MS } }
                .maxByOrNull { it.size }
                .orEmpty()

            if (bestCluster.size < 2) return null

            val sorted = bestCluster.sorted()
            val mid = sorted.size / 2
            return if (sorted.size % 2 == 0) {
                (sorted[mid - 1] + sorted[mid]) / 2L
            } else {
                sorted[mid]
            }
        }

        fun cleanSpokenLine(raw: String): String {
            return raw
                .replace("\u200E", "")
                .replace("\u200F", "")
                .let { SDH_BRACKETS_REGEX.replace(it, " ") }
                .let { MUSIC_NOTES_REGEX.replace(it, " ") }
                .lines()
                .map { MULTI_SPACE_REGEX.replace(it, " ").trim() }
                .filter { it.isNotBlank() }
                .joinToString("\n")
                .trim()
        }

        private fun rankReleaseQuality(fileName: String): Int {
            val lower = fileName.lowercase(Locale.ROOT)
            var score = 0
            if (lower.contains("web-dl") || lower.contains("webdl") || lower.contains("webrip") || lower.contains("web.")) score += 5
            if (lower.contains("bluray") || lower.contains("brrip") || lower.contains("bdrip")) score += 4
            if (lower.contains("1080p") || lower.contains("2160p") || lower.contains("4k")) score += 2
            if (lower.contains("sdh") || lower.contains(".hi.")) score -= 2
            if (lower.contains("forced") || lower.contains("signs") || lower.contains("songs") ||
                lower.contains("commentary") || lower.contains("trailer")
            ) score -= 12
            if (lower.contains("cam") || lower.contains("ts.") || lower.contains("hdcam")) score -= 6
            return score
        }

        fun decodeSubtitleBytes(rawBytes: ByteArray, encodingHint: String? = null): String {
            val bytes = if (rawBytes.size >= 2 &&
                rawBytes[0] == 0x1F.toByte() &&
                rawBytes[1] == 0x8B.toByte()
            ) {
                GZIPInputStream(ByteArrayInputStream(rawBytes)).use { it.readBytes() }
            } else {
                rawBytes
            }

            val hint = encodingHint.orEmpty().lowercase(Locale.ROOT)
            if (hint.contains("1256")) {
                return String(bytes, Charset.forName("windows-1256"))
            }

            val strictUtf8 = runCatching {
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString()
            }.getOrNull()

            if (strictUtf8 != null) {
                return strictUtf8
            }

            return String(bytes, Charset.forName("windows-1256"))
        }
    }
}

object SubtitleParser {
    private val TIME_REGEX = Regex(
        """(\d{1,2}:)?(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{1,2}:)?(\d{2}):(\d{2})[,.](\d{3})"""
    )
    private val TAG_REGEX = Regex("""<[^>]+>|\{[^}]+\}""")

    fun parseSrtOrVtt(rawContent: String): List<SubtitleCue> {
        val cleaned = rawContent
            .replace("\uFEFF", "")
            .replace("\r\n", "\n")
            .replace("\r", "\n")

        val blocks = cleaned.split(Regex("\n\\s*\n"))
        val cues = mutableListOf<SubtitleCue>()
        var autoIndex = 1

        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            if (lines[0].startsWith("WEBVTT", ignoreCase = true) ||
                lines[0].startsWith("NOTE", ignoreCase = true) ||
                lines[0].startsWith("STYLE", ignoreCase = true)
            ) {
                continue
            }

            val timeLineIndex = lines.indexOfFirst { TIME_REGEX.containsMatchIn(it) }
            if (timeLineIndex < 0) continue

            val match = TIME_REGEX.find(lines[timeLineIndex]) ?: continue
            val startMs = parseTimeMs(
                hours = match.groupValues[1].trimEnd(':'),
                minutes = match.groupValues[2],
                seconds = match.groupValues[3],
                millis = match.groupValues[4]
            )
            val endMs = parseTimeMs(
                hours = match.groupValues[5].trimEnd(':'),
                minutes = match.groupValues[6],
                seconds = match.groupValues[7],
                millis = match.groupValues[8]
            )

            val textLines = lines.drop(timeLineIndex + 1)
                .joinToString("\n") { line ->
                    decodeHtmlEntities(TAG_REGEX.replace(line, "")).trim()
                }
                .trim()

            if (textLines.isNotBlank() && endMs > startMs) {
                cues.add(
                    SubtitleCue(
                        index = autoIndex++,
                        startMs = startMs,
                        endMs = endMs,
                        text = textLines
                    )
                )
            }
        }
        return cues.sortedBy { it.startMs }
    }

    fun findActiveCue(cues: List<SubtitleCue>, positionMs: Long): SubtitleCue? {
        if (cues.isEmpty()) return null
        var low = 0
        var high = cues.lastIndex
        var candidateIdx = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val cue = cues[mid]
            if (cue.startMs <= positionMs) {
                candidateIdx = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        if (candidateIdx < 0) return null

        // Check candidate and a few predecessors in case cues overlap slightly
        val startCheck = (candidateIdx - 3).coerceAtLeast(0)
        for (i in candidateIdx downTo startCheck) {
            val c = cues[i]
            if (positionMs in c.startMs..c.endMs) {
                return c
            }
        }
        return null
    }

    fun serializeToSrt(cues: List<SubtitleCue>): String {
        return buildString {
            cues.forEachIndexed { idx, cue ->
                append(idx + 1).append('\n')
                append(formatSrtTime(cue.startMs))
                    .append(" --> ")
                    .append(formatSrtTime(cue.endMs))
                    .append('\n')
                append(cue.text).append("\n\n")
            }
        }
    }

    private fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
    }

    private fun parseTimeMs(hours: String, minutes: String, seconds: String, millis: String): Long {
        val h = hours.toLongOrNull() ?: 0L
        val m = minutes.toLongOrNull() ?: 0L
        val s = seconds.toLongOrNull() ?: 0L
        val ms = millis.toLongOrNull() ?: 0L
        return ((h * 3600L) + (m * 60L) + s) * 1000L + ms
    }

    private fun formatSrtTime(ms: Long): String {
        val totalSeconds = ms / 1000L
        val h = totalSeconds / 3600L
        val m = (totalSeconds % 3600L) / 60L
        val s = totalSeconds % 60L
        val rem = ms % 1000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", h, m, s, rem)
    }
}
