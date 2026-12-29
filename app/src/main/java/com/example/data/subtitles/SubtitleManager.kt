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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
import java.util.zip.ZipInputStream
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

data class AudioCueMatch(
    val audioOffsetSec: Double,
    val cueIndex: Int
)

data class AudioSyncResult(
    val offsetMs: Long?,
    val heardEnglish: String,
    val confidence: Double,
    val statusNoteAr: String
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
    val isEmbeddedStream: Boolean = false,
    val releaseName: String = "",
    val downloadsCount: Int = 0,
    val rating: Double = 0.0,
    val fps: Double = 0.0,
    val badCount: Int = 0,
    val cdCount: Int = 1,
    val isAiBestMatch: Boolean = false,
    val aiMatchReason: String? = null
)

data class AiSubtitleMatchResult(
    val track: RemoteSubtitleTrack,
    val cues: List<SubtitleCue>,
    val reasonAr: String,
    val confidence: Double,
    val usedAi: Boolean
)

class SubtitleManager(
    private val context: Context,
    private val tmdbRepository: TmdbRepository = TmdbRepository()
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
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

    private val bestMatchSchema = Schema.obj(
        properties = mapOf(
            "bestIndex" to Schema.integer(
                description = "0-based candidateIndex of the Arabic subtitle track that best matches the movie/episode release, duration, and spoken dialogue"
            ),
            "confidence" to Schema.double(
                description = "Confidence score from 0.0 to 1.0"
            ),
            "reasonAr" to Schema.string(
                description = "Very short Arabic explanation (max 10 words), e.g. تطابق المدة وإصدار WEB-DL"
            )
        )
    )

    private val bestMatchSystemPrompt = content {
        text(
            "You are an expert cinema subtitle selector. Given a movie or TV episode context " +
                "(title, season/episode, actual video duration, resolution/stream hints, and optional spoken English lines) " +
                "along with candidate Arabic subtitle files (release name, downloads, rating, FPS, cue count, first/last cue time, " +
                "duration ratio vs video, and sample Arabic lines), pick the single candidate that BEST matches this exact video cut. " +
                "Strongly prefer: matching cut/duration (lastCueSec close to 86%-99% of videoDurationSec, NEVER exceeding videoDurationSec+30s), " +
                "complete non-forced full dialogue (high cueCount, cdCount=1), matching release edition (WEB-DL/BluRay/Extended/Theatrical), " +
                "high downloads/rating with badCount=0, and semantic agreement with any provided spoken English lines. " +
                "Reply with JSON containing bestIndex, confidence, and a concise Arabic reasonAr."
        )
    }

    private val audioSyncSchema = Schema.obj(
        properties = mapOf(
            "heardEnglish" to Schema.string(
                description = "Concise transcript of spoken dialogue heard in the audio clip, or empty string if only music/silence"
            ),
            "matches" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "audioOffsetSec" to Schema.double(
                            description = "Exact second inside the audio clip (0.0 to clipDurationSec) when the matched dialogue line STARTS being spoken"
                        ),
                        "cueIndex" to Schema.integer(
                            description = "Exact cue index from candidateArabicCues matching that spoken line"
                        )
                    )
                ),
                description = "Spoken dialogue moments matched to Arabic subtitle cue indices; empty if no clear match"
            ),
            "confidence" to Schema.double(
                description = "Overall timing alignment confidence from 0.0 to 1.0"
            )
        )
    )

    private val audioSyncSystemPrompt = content {
        text(
            "You synchronize Arabic movie/TV subtitles to actual movie audio. " +
                "Listen carefully to the provided audio clip (duration = clipDurationSec seconds, starting at video timeline clipStartSec). " +
                "1) Ignore background music, explosions, and silence; transcribe the main spoken English (or foreign) dialogue you clearly hear in heardEnglish. " +
                "2) Find the matching Arabic subtitle cue(s) in candidateArabicCues by meaning. " +
                "3) For each match, report the EXACT audioOffsetSec (between 0.0 and clipDurationSec) when the speaker BEGINS saying that line inside the clip, " +
                "paired with the matching cueIndex. " +
                "4) Verify that (cue.startSec - (clipStartSec + audioOffsetSec)) is nearly constant across matches (within ~3.5s). " +
                "If there is no clear speech or no confident match in candidateArabicCues, return an empty matches array and low confidence."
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

    private fun audioSyncConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = audioSyncSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun bestMatchConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = bestMatchSchema
        maxOutputTokens = 1024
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

    private val primaryBestMatchModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = bestMatchConfig(ThinkingLevel.LOW),
            systemInstruction = bestMatchSystemPrompt
        )
    }

    private val fallbackBestMatchModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = bestMatchConfig(ThinkingLevel.MINIMAL),
            systemInstruction = bestMatchSystemPrompt
        )
    }

    private val primaryAudioSyncModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = audioSyncConfig(ThinkingLevel.LOW),
            systemInstruction = audioSyncSystemPrompt
        )
    }

    private val fallbackAudioSyncModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = audioSyncConfig(ThinkingLevel.MINIMAL),
            systemInstruction = audioSyncSystemPrompt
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
     * Direct Audio-to-Subtitle Timing Alignment:
     * Sends a real decoded ExoPlayer WAV audio clip directly to Gemini AI along with nearby
     * Arabic subtitle cues (±3 min), matching actual spoken voice timestamps to subtitle startMs.
     * Falls back automatically to a wider (±8 min) transcript search if needed.
     */
    suspend fun alignAudioClipToSubtitles(
        clip: com.example.player.CapturedAudioClip,
        cues: List<SubtitleCue>,
        currentOffsetMs: Long = 0L,
        searchWindowMs: Long = 180_000L
    ): AudioSyncResult = withContext(Dispatchers.IO) {
        if (cues.isEmpty() || clip.wavBytes.isEmpty()) {
            return@withContext AudioSyncResult(
                offsetMs = null,
                heardEnglish = "",
                confidence = 0.0,
                statusNoteAr = "لا توجد ترجمة محملة للمطابقة"
            )
        }

        val clipMidMs = clip.clipStartPosMs + (clip.durationMs / 2L)
        val estimatedCuePosMs = (clipMidMs + currentOffsetMs).coerceAtLeast(0L)
        val candidates = cues
            .filter { abs(it.startMs - estimatedCuePosMs) <= searchWindowMs }
            .sortedBy { abs(it.startMs - estimatedCuePosMs) }
            .take(100)
            .sortedBy { it.startMs }

        if (candidates.isEmpty()) {
            return@withContext AudioSyncResult(
                offsetMs = null,
                heardEnglish = "",
                confidence = 0.0,
                statusNoteAr = "لا توجد أسطر ترجمة قريبة من هذا المشهد"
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

        val clipStartSec = formatSecondsOneDecimal(clip.clipStartPosMs)
        val clipDurationSec = formatSecondsOneDecimal(clip.durationMs)
        val promptContent = content {
            inlineData(clip.wavBytes, "audio/wav")
            text(
                "clipStartSec: $clipStartSec\n" +
                    "clipDurationSec: $clipDurationSec\n\n" +
                    "candidateArabicCues:\n$candidateArray"
            )
        }

        try {
            val jsonResponse = runWithFallback(
                primary = primaryAudioSyncModel,
                fallback = fallbackAudioSyncModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonResponse.isBlank()) {
                return@withContext AudioSyncResult(
                    offsetMs = null,
                    heardEnglish = "",
                    confidence = 0.0,
                    statusNoteAr = "لم يرجع الذكاء الاصطناعي نتيجة — حاول مجدداً"
                )
            }

            val parsed = JSONObject(jsonResponse)
            val heardEnglish = parsed.optString("heardEnglish").trim()
            val confidence = parsed.optDouble("confidence", 0.0).coerceIn(0.0, 1.0)
            val matchesArray = parsed.optJSONArray("matches")

            val matches = buildList {
                if (matchesArray != null) {
                    for (i in 0 until matchesArray.length()) {
                        val item = matchesArray.optJSONObject(i) ?: continue
                        val audioOffsetSec = item.optDouble("audioOffsetSec", Double.NaN)
                        val cueIdx = item.optInt("cueIndex", item.optString("cueIndex").toIntOrNull() ?: -1)
                        if (!audioOffsetSec.isNaN() && cueIdx >= 0) {
                            add(AudioCueMatch(audioOffsetSec = audioOffsetSec, cueIndex = cueIdx))
                        }
                    }
                }
            }

            val alignedOffset = computeAudioSyncConsensusOffsetMs(
                clipStartPosMs = clip.clipStartPosMs,
                clipDurationMs = clip.durationMs,
                matches = matches,
                cues = candidates,
                confidence = confidence
            )

            if (alignedOffset != null) {
                return@withContext AudioSyncResult(
                    offsetMs = alignedOffset,
                    heardEnglish = heardEnglish,
                    confidence = confidence,
                    statusNoteAr = "تمت مطابقة الصوت مع الترجمة بدقة"
                )
            }

            // Pass 2: if clear speech was heard but missed ±3 min window, widen search to ±8 min
            val cleanedHeard = cleanSpokenLine(heardEnglish)
            if (cleanedHeard.length >= 16) {
                val wideOffset = computeMultiLineSmartSyncOffsetMs(
                    spokenAnchors = listOf(SpokenAnchor(clipMidMs, cleanedHeard)),
                    cues = cues,
                    currentOffsetMs = currentOffsetMs,
                    searchWindowMs = 480_000L
                )
                if (wideOffset != null) {
                    return@withContext AudioSyncResult(
                        offsetMs = wideOffset,
                        heardEnglish = heardEnglish,
                        confidence = 0.85,
                        statusNoteAr = "تمت المطابقة بعد توسيع نطاق البحث"
                    )
                }
            }

            val note = if (cleanedHeard.length < 4) {
                "لم يُسمع حوار واضح في المقطع الحالي (موسيقى أو صمت)"
            } else {
                "سُمع الحوار لكنه لم يُطابق هذا الملف — جرّب الضغط أثناء جملة أطول أو اختيار ترجمة أخرى"
            }

            AudioSyncResult(
                offsetMs = null,
                heardEnglish = heardEnglish,
                confidence = confidence,
                statusNoteAr = note
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Direct audio subtitle sync failed: ${e.message}", e)
            AudioSyncResult(
                offsetMs = null,
                heardEnglish = "",
                confidence = 0.0,
                statusNoteAr = NetworkErrorFormatter.format(e, "تعذرت مطابقة الصوت بالذكاء الاصطناعي")
            )
        }
    }

    private data class SubtitleFinalist(
        val track: RemoteSubtitleTrack,
        val cues: List<SubtitleCue>,
        val totalScore: Int,
        val firstCueMs: Long,
        val lastCueMs: Long
    )

    /**
     * Evaluates up to 5 Arabic subtitle finalists concurrently by downloading them, verifying
     * Arabic cues, checking duration alignment against the actual video runtime, and asking
     * Gemini AI to choose the closest matching subtitle edition and dialogue.
     */
    private suspend fun selectBestMatchingArabicTrackWithAi(
        candidates: List<RemoteSubtitleTrack>,
        movieTitle: String,
        isTv: Boolean,
        season: Int,
        episode: Int,
        videoDurationMs: Long = 0L,
        videoHeight: Int = 0,
        streamUrlHint: String? = null,
        spokenAnchors: List<SpokenAnchor> = emptyList()
    ): AiSubtitleMatchResult? = withContext(Dispatchers.IO) {
        if (candidates.isEmpty()) return@withContext null

        val ranked = candidates
            .distinctBy { it.url }
            .filter {
                !it.fileName.lowercase(Locale.ROOT).endsWith(".sub") &&
                    it.cdCount <= 1
            }
            .ifEmpty { candidates.distinctBy { it.url } }
            .sortedByDescending { computeTrackMetadataScore(it, videoHeight, streamUrlHint) }
            .take(5)

        val downloadedFinalists = coroutineScope {
            ranked.map { track ->
                async {
                    val rawText = downloadSubtitleText(track.url, track.encoding, track.id) ?: return@async null
                    val cues = SubtitleParser.parseSrtOrVtt(rawText)
                    if (cues.isEmpty() || !hasArabicCues(cues)) return@async null
                    val firstCueMs = cues.first().startMs
                    val lastCueMs = cues.maxOf { it.endMs }
                    val score = computeTrackMetadataScore(track, videoHeight, streamUrlHint) +
                        computeFinalistTimingScore(lastCueMs, cues.size, videoDurationMs)
                    SubtitleFinalist(
                        track = track,
                        cues = cues,
                        totalScore = score,
                        firstCueMs = firstCueMs,
                        lastCueMs = lastCueMs
                    )
                }
            }.awaitAll().filterNotNull()
        }.sortedByDescending { it.totalScore }

        if (downloadedFinalists.isEmpty()) return@withContext null
        val fallbackWinner = downloadedFinalists.first()

        if (downloadedFinalists.size == 1) {
            val defaultReason = buildFallbackMatchReason(fallbackWinner.track, fallbackWinner.lastCueMs, videoDurationMs)
            val taggedTrack = fallbackWinner.track.copy(
                isAiBestMatch = true,
                aiMatchReason = defaultReason
            )
            return@withContext AiSubtitleMatchResult(
                track = taggedTrack,
                cues = fallbackWinner.cues,
                reasonAr = defaultReason,
                confidence = 0.80,
                usedAi = false
            )
        }

        val contextJson = JSONObject().apply {
            put("title", movieTitle.ifBlank { "Unknown" })
            put("type", if (isTv) "TV Series" else "Movie")
            if (isTv) {
                put("season", season)
                put("episode", episode)
            }
            if (videoDurationMs > 0L) {
                put("videoDurationSec", videoDurationMs / 1000L)
            }
            if (videoHeight > 0) {
                put("videoHeight", "${videoHeight}p")
            }
            if (!streamUrlHint.isNullOrBlank()) {
                put("streamHints", streamUrlHint.takeLast(140))
            }
            val cleanAnchors = spokenAnchors.takeLast(4).mapNotNull { anchor ->
                val cleaned = cleanSpokenLine(anchor.text)
                if (cleaned.length < 4) null else anchor.copy(text = cleaned)
            }
            if (cleanAnchors.isNotEmpty()) {
                val arr = JSONArray()
                cleanAnchors.forEach { anchor ->
                    arr.put(
                        JSONObject().apply {
                            put("sec", formatSecondsOneDecimal(anchor.positionMs))
                            put("text", anchor.text.replace("\n", " "))
                        }
                    )
                }
                put("spokenEnglishLines", arr)
            }
        }

        val candidatesJson = JSONArray()
        downloadedFinalists.forEachIndexed { idx, finalist ->
            val samples = extractSampleDialogueLines(finalist.cues, spokenAnchors)
            val sampleArray = JSONArray()
            samples.forEach { sampleArray.put(it) }
            candidatesJson.put(
                JSONObject().apply {
                    put("candidateIndex", idx)
                    put("fileName", finalist.track.fileName)
                    if (finalist.track.releaseName.isNotBlank()) {
                        put("releaseName", finalist.track.releaseName)
                    }
                    put("source", finalist.track.sourceName.ifBlank { "Online" })
                    put("downloads", finalist.track.downloadsCount)
                    put("rating", finalist.track.rating)
                    if (finalist.track.fps > 0.0) put("fps", finalist.track.fps)
                    put("badCount", finalist.track.badCount)
                    put("cdCount", finalist.track.cdCount)
                    put("cueCount", finalist.cues.size)
                    put("firstCueSec", finalist.firstCueMs / 1000L)
                    put("lastCueSec", finalist.lastCueMs / 1000L)
                    if (videoDurationMs > 0L) {
                        val ratio = finalist.lastCueMs.toDouble() / videoDurationMs.toDouble()
                        put("durationRatio", String.format(Locale.US, "%.2f", ratio))
                        put("diffFromEndSec", (videoDurationMs - finalist.lastCueMs) / 1000L)
                    }
                    put("heuristicScore", finalist.totalScore)
                    put("sampleLines", sampleArray)
                }
            )
        }

        val prompt = "videoContext:\n$contextJson\n\ncandidates:\n$candidatesJson"

        val aiPick = try {
            val jsonResponse = runWithFallback(
                primary = primaryBestMatchModel,
                fallback = fallbackBestMatchModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            parseBestMatchSelection(jsonResponse, downloadedFinalists.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "AI best-match subtitle ranking failed, using heuristic winner: ${e.message}")
            null
        }

        if (aiPick != null && aiPick.second >= 0.45) {
            val chosen = downloadedFinalists[aiPick.first]
            val reason = aiPick.third.ifBlank {
                buildFallbackMatchReason(chosen.track, chosen.lastCueMs, videoDurationMs)
            }
            return@withContext AiSubtitleMatchResult(
                track = chosen.track.copy(isAiBestMatch = true, aiMatchReason = reason),
                cues = chosen.cues,
                reasonAr = reason,
                confidence = aiPick.second,
                usedAi = true
            )
        }

        val fallbackReason = buildFallbackMatchReason(fallbackWinner.track, fallbackWinner.lastCueMs, videoDurationMs)
        return@withContext AiSubtitleMatchResult(
            track = fallbackWinner.track.copy(isAiBestMatch = true, aiMatchReason = fallbackReason),
            cues = fallbackWinner.cues,
            reasonAr = fallbackReason,
            confidence = 0.65,
            usedAi = false
        )
    }

    /**
     * Explicitly runs AI closest-match selection across all available online Arabic tracks
     * (bypassing old cache) and saves the winning track to cache.
     */
    suspend fun pickClosestSubtitleWithAi(
        tmdbId: Int,
        isTv: Boolean,
        season: Int = 1,
        episode: Int = 1,
        movieTitle: String = "",
        videoDurationMs: Long = 0L,
        videoHeight: Int = 0,
        streamUrlHint: String? = null,
        spokenAnchors: List<SpokenAnchor> = emptyList()
    ): AiSubtitleMatchResult? = withContext(Dispatchers.IO) {
        if (tmdbId <= 0) return@withContext null
        val imdbId = tmdbRepository.getImdbId(tmdbId, isTv) ?: return@withContext null

        val restArabicDeferred = async {
            fetchOpenSubtitlesRestArabicTracks(imdbId, isTv, season, episode)
                .map { it.copy(sourceName = "OpenSubtitles Arabic", requiresAiTranslation = false) }
        }
        val stremioDeferred = async { fetchStremioTracks(imdbId, isTv, season, episode) }

        val restArabic = restArabicDeferred.await()
        val stremioArabic = stremioDeferred.await()
            .filter { track ->
                val l = track.lang.lowercase(Locale.ROOT)
                (l == "ara" || l == "ar" || l.contains("arab")) &&
                    !track.fileName.lowercase(Locale.ROOT).endsWith(".sub")
            }
            .map { it.copy(sourceName = "Stremio Arabic", requiresAiTranslation = false) }

        val allArabic = (restArabic + stremioArabic).distinctBy { it.url }
        if (allArabic.isEmpty()) return@withContext null

        val bestMatch = selectBestMatchingArabicTrackWithAi(
            candidates = allArabic,
            movieTitle = movieTitle,
            isTv = isTv,
            season = season,
            episode = episode,
            videoDurationMs = videoDurationMs,
            videoHeight = videoHeight,
            streamUrlHint = streamUrlHint,
            spokenAnchors = spokenAnchors
        ) ?: return@withContext null

        saveCuesToCache(getCacheFile(tmdbId, isTv, season, episode), bestMatch.cues)
        bestMatch
    }

    /**
     * Online Arabic Subtitles Pipeline with AI Closest-Match Selection & Playback-Position-Priority AI Translation:
     * 1. Check valid local Arabic cache first.
     * 2. Resolve IMDb ID via TMDB external_ids.
     * 3. Query OpenSubtitles REST API and Stremio OpenSubtitles v3 addon for Arabic tracks,
     *    evaluating top finalists with Gemini AI + runtime/release matching to pick the closest match.
     * 4. If no native Arabic track exists (or when AI mode is selected) -> download best matching English
     *    track and translate via Firebase AI Logic (Gemini), starting from the user's current playback second.
     */
    fun loadMandatoryArabicSubtitles(
        tmdbId: Int,
        isTv: Boolean,
        season: Int = 1,
        episode: Int = 1,
        forceRefresh: Boolean = false,
        preferAiTranslation: Boolean = false,
        priorityPositionProvider: () -> Long = { 0L },
        movieTitle: String = "",
        videoDurationMs: Long = 0L,
        videoHeight: Int = 0,
        streamUrlHint: String? = null,
        spokenAnchors: List<SpokenAnchor> = emptyList()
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

        // 3. Query OpenSubtitles REST API + Stremio OpenSubtitles v3 addon in parallel
        val (restArabicTracks, stremioTracks) = coroutineScope {
            val restDeferred = if (!preferAiTranslation) {
                async {
                    fetchOpenSubtitlesRestArabicTracks(imdbId, isTv, season, episode)
                        .map { it.copy(sourceName = "OpenSubtitles Arabic", requiresAiTranslation = false) }
                }
            } else {
                async { emptyList() }
            }
            val stremioDeferred = async { fetchStremioTracks(imdbId, isTv, season, episode) }
            restDeferred.await() to stremioDeferred.await()
        }

        if (!preferAiTranslation) {
            val stremioArabic = stremioTracks
                .filter { track ->
                    val l = track.lang.lowercase(Locale.ROOT)
                    (l == "ara" || l == "ar" || l.contains("arab")) &&
                        !track.fileName.lowercase(Locale.ROOT).endsWith(".sub")
                }
                .map { it.copy(sourceName = "Stremio Arabic", requiresAiTranslation = false) }

            val allArabicCandidates = (restArabicTracks + stremioArabic).distinctBy { it.url }
            if (allArabicCandidates.isNotEmpty()) {
                val bestMatch = selectBestMatchingArabicTrackWithAi(
                    candidates = allArabicCandidates,
                    movieTitle = movieTitle,
                    isTv = isTv,
                    season = season,
                    episode = episode,
                    videoDurationMs = videoDurationMs,
                    videoHeight = videoHeight,
                    streamUrlHint = streamUrlHint,
                    spokenAnchors = spokenAnchors
                )
                if (bestMatch != null) {
                    saveCuesToCache(cacheFile, bestMatch.cues)
                    val label = if (bestMatch.usedAi) {
                        "ترجمة عربية الأقرب للفيلم (AI) • ${bestMatch.reasonAr}"
                    } else {
                        "ترجمة عربية مطابقة • ${bestMatch.reasonAr}"
                    }
                    emit(
                        SubtitleLoadState.Ready(
                            cues = bestMatch.cues,
                            sourceLabel = label,
                            isCached = false
                        )
                    )
                    return@flow
                }
            }
        }

        // 4. Fallback: pick closest matching FULL English dialogue track & translate via Firebase AI Logic
        // (never feed arbitrary foreign-language or forced/signs tracks into AI translation)
        val stremioEnglish = stremioTracks
            .filter { track ->
                val l = track.lang.lowercase(Locale.ROOT)
                (l == "eng" || l == "en" || l.contains("english")) &&
                    !track.fileName.lowercase(Locale.ROOT).endsWith(".sub")
            }

        val restEnglish = fetchOpenSubtitlesRestTracksByLang(imdbId, isTv, season, episode, "eng")

        val candidateSourceTracks = (stremioEnglish + restEnglish)
            .distinctBy { it.url }
            .sortedByDescending { computeTrackMetadataScore(it, videoHeight, streamUrlHint) }
            .take(5)

        if (candidateSourceTracks.isEmpty()) {
            emit(SubtitleLoadState.Unavailable("لا تتوفر ترجمة إنجليزية مصدرية للترجمة الذكية حالياً"))
            return@flow
        }

        var sourceCues: List<SubtitleCue> = emptyList()
        for (candidate in candidateSourceTracks) {
            val rawText = downloadSubtitleText(candidate.url, candidate.encoding, candidate.id)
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
        embeddedStreamLang: String? = null,
        videoHeight: Int = 0,
        streamUrlHint: String? = null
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
            .map {
                it.copy(sourceName = "OpenSubtitles Arabic", requiresAiTranslation = false)
            }
        val stremioTracks = fetchStremioTracks(imdbId, isTv, season, episode)
        val stremioArabic = stremioTracks.filter { track ->
            val l = track.lang.lowercase(Locale.ROOT)
            (l == "ara" || l == "ar" || l.contains("arab")) &&
                !track.fileName.lowercase(Locale.ROOT).endsWith(".sub")
        }
            .map { it.copy(sourceName = "Stremio Arabic", requiresAiTranslation = false) }

        val rankedArabic = (restArabic + stremioArabic)
            .distinctBy { it.url }
            .sortedByDescending { computeTrackMetadataScore(it, videoHeight, streamUrlHint) }

        val englishForAi = (stremioTracks.filter { track ->
            val l = track.lang.lowercase(Locale.ROOT)
            (l == "eng" || l == "en" || l.contains("english")) &&
                !track.fileName.lowercase(Locale.ROOT).endsWith(".sub")
        } + fetchOpenSubtitlesRestTracksByLang(imdbId, isTv, season, episode, "eng"))
            .distinctBy { it.url }
            .sortedByDescending { computeTrackMetadataScore(it, videoHeight, streamUrlHint) }
            .take(4)
            .map {
                it.copy(sourceName = "ترجمة عربية ذكية (Gemini AI)", requiresAiTranslation = true)
            }

        (smartAiOption + rankedArabic + englishForAi)
            .distinctBy { it.url }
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

        val rawText = downloadSubtitleText(track.url, track.encoding, track.id)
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
                    val downloadUrl = normalizeSubtitleUrl(obj.optString("SubDownloadLink"))
                    val format = obj.optString("SubFormat").lowercase(Locale.ROOT)
                    if (downloadUrl.isBlank()) continue
                    if (format.isNotBlank() && format != "srt" && format != "vtt" && format != "ass" && format != "ssa") continue
                    add(
                        RemoteSubtitleTrack(
                            id = obj.optString("IDSubtitleFile"),
                            url = downloadUrl,
                            lang = subLang,
                            fileName = obj.optString("SubFileName"),
                            encoding = obj.optString("SubEncoding").takeIf { it.isNotBlank() },
                            releaseName = obj.optString("MovieReleaseName").trim(),
                            downloadsCount = obj.optString("SubDownloadsCnt").toIntOrNull() ?: 0,
                            rating = obj.optString("SubRating").toDoubleOrNull() ?: 0.0,
                            fps = obj.optString("MovieFPS").toDoubleOrNull() ?: 0.0,
                            badCount = obj.optString("SubBad").toIntOrNull() ?: 0,
                            cdCount = (obj.optString("SubSumCD").toIntOrNull() ?: 1).coerceAtLeast(1)
                        )
                    )
                }
            }.sortedByDescending { track ->
                computeTrackMetadataScore(track)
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
                    val subUrl = normalizeSubtitleUrl(obj.optString("url"))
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
        encodingHint: String? = null,
        trackId: String = ""
    ): String? = withContext(Dispatchers.IO) {
        val candidateUrls = buildDownloadCandidateUrls(url, trackId)
        val userAgents = listOf(
            "TemporaryUserAgent",
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        )

        for (candidateUrl in candidateUrls) {
            for ((uaIndex, ua) in userAgents.withIndex()) {
                val attemptResult = runCatching {
                    val req = Request.Builder()
                        .url(candidateUrl)
                        .header("User-Agent", ua)
                        .header("X-User-Agent", "TemporaryUserAgent")
                        .header("Accept", "text/plain, text/vtt, application/x-subrip, application/gzip, application/zip, */*")
                        .build()

                    httpClient.newCall(req).execute().use { resp ->
                        val code = resp.code
                        if (!resp.isSuccessful) {
                            Log.w(TAG, "Subtitle download HTTP $code for $candidateUrl (ua#$uaIndex)")
                            return@use DownloadAttempt.Retry(code in setOf(403, 406, 429) || code >= 500)
                        }
                        val rawBytes = resp.body?.bytes()
                        if (rawBytes == null || rawBytes.isEmpty()) {
                            Log.w(TAG, "Subtitle download empty body for $candidateUrl (ua#$uaIndex)")
                            return@use DownloadAttempt.Retry(true)
                        }
                        val decoded = decodeSubtitleBytes(rawBytes, encodingHint)
                        if (decoded.isBlank() || isLikelyHtmlError(decoded)) {
                            Log.w(TAG, "Subtitle download returned invalid/HTML content for $candidateUrl (ua#$uaIndex)")
                            return@use DownloadAttempt.Retry(true)
                        }
                        val looksLikeSubtitle = decoded.contains("-->") ||
                            decoded.contains("Dialogue:", ignoreCase = true)
                        if (!looksLikeSubtitle) {
                            Log.w(TAG, "Subtitle download missing cue markers for $candidateUrl (ua#$uaIndex)")
                            return@use DownloadAttempt.Retry(false)
                        }
                        DownloadAttempt.Success(decoded)
                    }
                }.getOrElse { ex ->
                    Log.w(TAG, "Subtitle download failed for $candidateUrl (ua#$uaIndex): ${ex.message}")
                    DownloadAttempt.Retry(true)
                }

                when (attemptResult) {
                    is DownloadAttempt.Success -> return@withContext attemptResult.text
                    is DownloadAttempt.Retry -> if (!attemptResult.shouldRetryUa) break
                }
            }
        }
        null
    }

    private sealed interface DownloadAttempt {
        data class Success(val text: String) : DownloadAttempt
        data class Retry(val shouldRetryUa: Boolean) : DownloadAttempt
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

        private const val MAX_AUDIO_SYNC_OFFSET_MS = 300_000L
        private const val MIN_AUDIO_MULTI_CONFIDENCE = 0.70
        private const val MIN_AUDIO_SINGLE_CONFIDENCE = 0.85

        /**
         * Verifies direct audio-to-subtitle timing matches and returns the consensus offset (ms).
         * Formula: spokenMs = clipStartPosMs + audioOffsetSec * 1000; deltaMs = cue.startMs - spokenMs.
         */
        fun computeAudioSyncConsensusOffsetMs(
            clipStartPosMs: Long,
            clipDurationMs: Long,
            matches: List<AudioCueMatch>,
            cues: List<SubtitleCue>,
            confidence: Double
        ): Long? {
            if (matches.isEmpty() || cues.isEmpty() || clipDurationMs <= 0L) return null
            val cueByIndex = cues.associateBy { it.index }
            val maxOffsetSec = (clipDurationMs / 1000.0) + 0.5
            val seenCues = mutableSetOf<Int>()

            val validDeltas = matches.mapNotNull { match ->
                if (match.audioOffsetSec < -0.5 || match.audioOffsetSec > maxOffsetSec) return@mapNotNull null
                if (!seenCues.add(match.cueIndex)) return@mapNotNull null
                val cue = cueByIndex[match.cueIndex] ?: return@mapNotNull null
                val spokenMs = clipStartPosMs + (match.audioOffsetSec * 1000.0).toLong()
                val deltaMs = cue.startMs - spokenMs
                if (abs(deltaMs) > MAX_AUDIO_SYNC_OFFSET_MS) return@mapNotNull null
                deltaMs
            }

            if (validDeltas.isEmpty()) return null
            if (validDeltas.size == 1) {
                return if (confidence >= MIN_AUDIO_SINGLE_CONFIDENCE) validDeltas.first() else null
            }
            if (confidence < MIN_AUDIO_MULTI_CONFIDENCE) return null

            val bestCluster = validDeltas
                .map { center -> validDeltas.filter { abs(it - center) <= SYNC_CLUSTER_TOLERANCE_MS } }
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
                lower.contains("commentary") || lower.contains("trailer") || lower.contains("sample")
            ) score -= 15
            if (lower.contains("cam") || lower.contains("ts.") || lower.contains("hdcam")) score -= 8
            return score
        }

        fun computeTrackMetadataScore(
            track: RemoteSubtitleTrack,
            videoHeight: Int = 0,
            streamUrlHint: String? = null
        ): Int {
            val combined = "${track.fileName} ${track.releaseName}".lowercase(Locale.ROOT)
            val streamLower = streamUrlHint.orEmpty().lowercase(Locale.ROOT)
            var score = rankReleaseQuality(combined)

            if (track.encoding.orEmpty().lowercase(Locale.ROOT).contains("utf")) score += 8
            if (track.badCount > 0) score -= 25
            if (track.cdCount > 1) score -= 25

            if (track.rating >= 8.0) score += 5
            else if (track.rating >= 6.0) score += 2

            score += when {
                track.downloadsCount >= 10_000 -> 8
                track.downloadsCount >= 1_000 -> 5
                track.downloadsCount >= 200 -> 2
                else -> 0
            }

            if (track.fps in 23.9..24.1) score += 2

            if (streamLower.isNotBlank()) {
                val streamIsBluray = streamLower.contains("bluray") || streamLower.contains("bdrip") || streamLower.contains("brrip")
                val streamIsWeb = streamLower.contains("web-dl") || streamLower.contains("webdl") || streamLower.contains("webrip")
                val trackIsBluray = combined.contains("bluray") || combined.contains("bdrip") || combined.contains("brrip")
                val trackIsWeb = combined.contains("web-dl") || combined.contains("webdl") || combined.contains("webrip") || combined.contains("web.")
                if (streamIsBluray && trackIsBluray) score += 8
                if (streamIsWeb && trackIsWeb) score += 8

                val specialTags = listOf("extended", "unrated", "director")
                for (tag in specialTags) {
                    val inStream = streamLower.contains(tag)
                    val inTrack = combined.contains(tag)
                    if (inStream && inTrack) score += 12
                    else if (!inStream && inTrack) score -= 10
                }
            }

            if (videoHeight >= 1080 && (combined.contains("1080p") || combined.contains("2160p") || combined.contains("4k"))) {
                score += 2
            }

            return score
        }

        fun computeFinalistTimingScore(
            lastCueMs: Long,
            cueCount: Int,
            videoDurationMs: Long
        ): Int {
            var score = 0
            if (cueCount < 20) score -= 20
            else if (cueCount >= 150) score += 4

            if (videoDurationMs > 300_000L) {
                val ratio = lastCueMs.toDouble() / videoDurationMs.toDouble()
                score += when {
                    lastCueMs > videoDurationMs + 30_000L -> -35
                    ratio in 0.86..1.01 -> 18
                    ratio in 0.78..0.86 -> 6
                    ratio in 0.65..0.78 -> -12
                    else -> -40
                }
            }
            return score
        }

        private fun extractSampleDialogueLines(
            cues: List<SubtitleCue>,
            spokenAnchors: List<SpokenAnchor>
        ): List<String> {
            val latestAnchor = spokenAnchors.lastOrNull()
            if (latestAnchor != null && cues.isNotEmpty()) {
                val nearby = cues
                    .sortedBy { abs(it.startMs - latestAnchor.positionMs) }
                    .take(4)
                    .sortedBy { it.startMs }
                    .map { "[${it.startMs / 1000L}s] ${it.text.replace("\n", " ").take(90)}" }
                if (nearby.isNotEmpty()) return nearby
            }
            val dialogueCues = cues.filter { it.startMs >= 60_000L }.ifEmpty { cues }
            return dialogueCues
                .take(4)
                .map { "[${it.startMs / 1000L}s] ${it.text.replace("\n", " ").take(90)}" }
        }

        fun validateBestMatchSelection(
            bestIndex: Int,
            confidence: Double,
            reasonAr: String,
            finalistCount: Int
        ): Triple<Int, Double, String>? {
            if (finalistCount <= 0 || bestIndex !in 0 until finalistCount) return null
            val clampedConfidence = confidence.coerceIn(0.0, 1.0)
            val cleanReason = reasonAr.trim().take(60)
            return Triple(bestIndex, clampedConfidence, cleanReason)
        }

        fun parseBestMatchSelection(
            jsonResponse: String,
            finalistCount: Int
        ): Triple<Int, Double, String>? {
            if (jsonResponse.isBlank() || finalistCount <= 0) return null
            return runCatching {
                val parsed = JSONObject(jsonResponse)
                validateBestMatchSelection(
                    bestIndex = parsed.optInt("bestIndex", -1),
                    confidence = parsed.optDouble("confidence", 0.0),
                    reasonAr = parsed.optString("reasonAr"),
                    finalistCount = finalistCount
                )
            }.getOrNull()
        }

        private fun buildFallbackMatchReason(
            track: RemoteSubtitleTrack,
            lastCueMs: Long,
            videoDurationMs: Long
        ): String {
            val parts = mutableListOf<String>()
            if (videoDurationMs > 300_000L) {
                val ratio = lastCueMs.toDouble() / videoDurationMs.toDouble()
                if (ratio in 0.86..1.01) parts.add("تطابق المدة")
            }
            val lower = "${track.fileName} ${track.releaseName}".lowercase(Locale.ROOT)
            when {
                lower.contains("web-dl") || lower.contains("webdl") || lower.contains("webrip") -> parts.add("WEB-DL")
                lower.contains("bluray") || lower.contains("bdrip") || lower.contains("brrip") -> parts.add("BluRay")
            }
            if (parts.isEmpty() && track.downloadsCount >= 1_000) {
                parts.add("الأكثر موثوقية")
            }
            return if (parts.isEmpty()) "أقرب نسخة متاحة" else parts.joinToString(" • ")
        }

        fun normalizeSubtitleUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim()
            return when {
                trimmed.isEmpty() -> ""
                trimmed.startsWith("//") -> "https:$trimmed"
                trimmed.startsWith("http://", ignoreCase = true) ->
                    "https://" + trimmed.substring(7)
                else -> trimmed
            }
        }

        fun extractNumericSubtitleId(trackId: String, primaryUrl: String): String? {
            val cleanedId = trackId.trim()
            if (cleanedId.length >= 4 && cleanedId.all { it.isDigit() }) {
                return cleanedId
            }
            val patterns = listOf(
                Regex("""/filead/(\d+)"""),
                Regex("""/file/(\d+)"""),
                Regex("""subid-(\d+)"""),
                Regex("""/sub/(\d+)""")
            )
            for (pattern in patterns) {
                val match = pattern.find(primaryUrl)?.groupValues?.getOrNull(1)
                if (!match.isNullOrBlank()) return match
            }
            return null
        }

        fun buildDownloadCandidateUrls(rawUrl: String, trackId: String = ""): List<String> {
            val normalized = normalizeSubtitleUrl(rawUrl)
            val candidates = mutableListOf<String>()
            if (normalized.isNotBlank()) candidates.add(normalized)
            val numericId = extractNumericSubtitleId(trackId, normalized)
            if (numericId != null) {
                candidates.add("https://subs5.strem.io/en/download/subencoding-stremio-utf8/src-api/file/$numericId")
                candidates.add("https://dl.opensubtitles.org/en/download/file/$numericId")
            }
            return candidates.distinct()
        }

        fun isLikelyHtmlError(text: String): Boolean {
            if (text.contains("-->") || text.contains("Dialogue:", ignoreCase = true)) {
                return false
            }
            val head = text.trimStart().take(400).lowercase(Locale.ROOT)
            return head.startsWith("<!doctype html") ||
                head.startsWith("<html") ||
                head.startsWith("<head") ||
                head.startsWith("<body") ||
                head.contains("<title>403") ||
                head.contains("<title>404") ||
                head.contains("<title>50") ||
                head.contains("cloudflare") ||
                head.contains("access denied")
        }

        private fun extractArchiveBytes(rawBytes: ByteArray): ByteArray {
            if (rawBytes.size >= 2 &&
                rawBytes[0] == 0x1F.toByte() &&
                rawBytes[1] == 0x8B.toByte()
            ) {
                return runCatching {
                    GZIPInputStream(ByteArrayInputStream(rawBytes)).use { it.readBytes() }
                }.getOrElse { rawBytes }
            }
            if (rawBytes.size >= 4 &&
                rawBytes[0] == 0x50.toByte() &&
                rawBytes[1] == 0x4B.toByte()
            ) {
                return runCatching {
                    val preferredExts = listOf(".srt", ".vtt", ".ass", ".ssa")
                    var bestSubBytes: ByteArray? = null
                    var bestSubPriority = Int.MAX_VALUE
                    var largestBytes: ByteArray? = null
                    ZipInputStream(ByteArrayInputStream(rawBytes)).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory) {
                                val data = zis.readBytes()
                                if (data.isNotEmpty()) {
                                    val name = entry.name.lowercase(Locale.ROOT)
                                    val prio = preferredExts.indexOfFirst { name.endsWith(it) }
                                    if (prio >= 0 && (prio < bestSubPriority || (prio == bestSubPriority && data.size > (bestSubBytes?.size ?: 0)))) {
                                        bestSubPriority = prio
                                        bestSubBytes = data
                                    }
                                    if (data.size > (largestBytes?.size ?: 0)) {
                                        largestBytes = data
                                    }
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                    bestSubBytes ?: largestBytes ?: rawBytes
                }.getOrElse { rawBytes }
            }
            return rawBytes
        }

        fun decodeSubtitleBytes(rawBytes: ByteArray, encodingHint: String? = null): String {
            val bytes = extractArchiveBytes(rawBytes)
            if (bytes.isEmpty()) return ""

            // Handle explicit Unicode BOMs before applying encoding hints
            if (bytes.size >= 3 &&
                bytes[0] == 0xEF.toByte() &&
                bytes[1] == 0xBB.toByte() &&
                bytes[2] == 0xBF.toByte()
            ) {
                return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            }
            if (bytes.size >= 2 &&
                bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xFE.toByte()
            ) {
                return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            }
            if (bytes.size >= 2 &&
                bytes[0] == 0xFE.toByte() &&
                bytes[1] == 0xFF.toByte()
            ) {
                return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            }

            val strictUtf8 = runCatching {
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString()
            }.getOrNull()

            val hint = encodingHint.orEmpty().lowercase(Locale.ROOT)
            if (hint.contains("1256")) {
                // Stremio mirrors sometimes keep a stale CP1256 hint even after re-encoding to UTF-8.
                if (strictUtf8 != null && strictUtf8.any { it in '\u0600'..'\u06FF' }) {
                    return strictUtf8
                }
                return String(bytes, Charset.forName("windows-1256"))
            }

            if (strictUtf8 != null) {
                return strictUtf8
            }

            return String(bytes, Charset.forName("windows-1256"))
        }
    }
}

object SubtitleParser {
    private val TIME_REGEX = Regex(
        """(\d{1,2}:)?(\d{1,2}):(\d{1,2})[,.](\d{1,3})\s*-->\s*(\d{1,2}:)?(\d{1,2}):(\d{1,2})[,.](\d{1,3})"""
    )
    private val ASS_TIME_REGEX = Regex("""(\d{1,2}):(\d{1,2}):(\d{1,2})[.,](\d{1,3})""")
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
                millis = match.groupValues[4].padEnd(3, '0')
            )
            val endMs = parseTimeMs(
                hours = match.groupValues[5].trimEnd(':'),
                minutes = match.groupValues[6],
                seconds = match.groupValues[7],
                millis = match.groupValues[8].padEnd(3, '0')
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
        if (cues.isNotEmpty()) {
            return cues.sortedBy { it.startMs }
        }
        if (cleaned.contains("Dialogue:", ignoreCase = true)) {
            return parseAssOrSsa(cleaned)
        }
        return emptyList()
    }

    private fun parseAssOrSsa(cleaned: String): List<SubtitleCue> {
        var inEvents = !cleaned.contains("[Events]", ignoreCase = true)
        var startIdx = 1
        var endIdx = 2
        var textIdx = 9
        val cues = mutableListOf<SubtitleCue>()
        var autoIndex = 1

        for (rawLine in cleaned.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("[") && line.endsWith("]")) {
                inEvents = line.equals("[Events]", ignoreCase = true)
                continue
            }
            if (!inEvents) continue
            if (line.startsWith("Format:", ignoreCase = true)) {
                val fields = line.substringAfter(":").split(",").map { it.trim().lowercase(Locale.ROOT) }
                fields.indexOf("start").takeIf { it >= 0 }?.let { startIdx = it }
                fields.indexOf("end").takeIf { it >= 0 }?.let { endIdx = it }
                fields.indexOf("text").takeIf { it >= 0 }?.let { textIdx = it }
                continue
            }
            if (!line.startsWith("Dialogue:", ignoreCase = true)) continue
            val payload = line.substringAfter(":")
            val parts = payload.split(",", limit = textIdx + 1)
            if (parts.size <= textIdx || parts.size <= maxOf(startIdx, endIdx)) continue

            val startMs = parseAssTimeMs(parts[startIdx].trim()) ?: continue
            val endMs = parseAssTimeMs(parts[endIdx].trim()) ?: continue
            if (endMs <= startMs) continue

            val text = decodeHtmlEntities(
                TAG_REGEX.replace(
                    parts[textIdx]
                        .replace("\\N", "\n")
                        .replace("\\n", "\n")
                        .replace("\\h", " "),
                    ""
                )
            ).trim()

            if (text.isNotBlank()) {
                cues.add(
                    SubtitleCue(
                        index = autoIndex++,
                        startMs = startMs,
                        endMs = endMs,
                        text = text
                    )
                )
            }
        }
        return cues.sortedBy { it.startMs }
    }

    private fun parseAssTimeMs(raw: String): Long? {
        val m = ASS_TIME_REGEX.find(raw) ?: return null
        val frac = m.groupValues[4]
        val msStr = if (frac.length <= 2) frac.padEnd(2, '0') + "0" else frac.take(3)
        return parseTimeMs(
            hours = m.groupValues[1],
            minutes = m.groupValues[2],
            seconds = m.groupValues[3],
            millis = msStr
        )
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
