package com.example.data.subtitles

import android.content.Context
import android.util.Log
import com.example.data.repository.TmdbRepository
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
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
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
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

data class SubtitleCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String
)

sealed interface SubtitleLoadState {
    data object Loading : SubtitleLoadState
    data class Translating(
        val translatedCount: Int,
        val totalCount: Int,
        val partialCues: List<SubtitleCue>
    ) : SubtitleLoadState

    data class Ready(
        val cues: List<SubtitleCue>,
        val sourceLabel: String,
        val isCached: Boolean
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
    val requiresAiTranslation: Boolean = false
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

    private val systemPrompt = content {
        text(
            "You are an expert Arabic cinema and TV subtitle translator. " +
                "Translate movie and series dialogue lines into natural, expressive, concise Modern Standard Arabic " +
                "suited for TV subtitles. Preserve emotional tone, idioms, and speaker intent. " +
                "Keep line breaks minimal and return exact cue indices in JSON."
        )
    }

    private fun translationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = translationSchema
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

    fun getCacheFile(tmdbId: Int, isTv: Boolean, season: Int, episode: Int): File {
        val name = if (isTv) {
            "tv_${tmdbId}_s${season}_e${episode}_ar.srt"
        } else {
            "movie_${tmdbId}_ar.srt"
        }
        return File(cacheDir, name)
    }

    private fun containsArabicLetters(text: String): Boolean {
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
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary Gemini model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    /**
     * Online Arabic Subtitles Pipeline:
     * 1. Check valid local Arabic cache first.
     * 2. Resolve IMDb ID via TMDB external_ids.
     * 3. Query OpenSubtitles REST API specifically for online Arabic (.srt/.vtt) tracks (UTF-8 / CP1256 / GZIP).
     * 4. Also check Stremio OpenSubtitles v3 addon for Arabic tracks.
     * 5. If no native Arabic track exists -> download English track and translate live to Arabic
     *    via Firebase AI Logic (Gemini) and cache locally.
     */
    fun loadMandatoryArabicSubtitles(
        tmdbId: Int,
        isTv: Boolean,
        season: Int = 1,
        episode: Int = 1,
        forceRefresh: Boolean = false
    ): Flow<SubtitleLoadState> = flow {
        emit(SubtitleLoadState.Loading)

        val cacheFile = getCacheFile(tmdbId, isTv, season, episode)

        // 1. Check valid Arabic local cache
        if (!forceRefresh && cacheFile.exists() && cacheFile.length() > 20) {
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

        // 3. Fetch direct online Arabic tracks from OpenSubtitles REST API first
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

        // 4. Query Stremio OpenSubtitles v3 addon (both Arabic and English fallback)
        val stremioTracks = fetchStremioTracks(imdbId, isTv, season, episode)
        val stremioArabic = stremioTracks.firstOrNull { track ->
            val l = track.lang.lowercase(Locale.ROOT)
            (l == "ara" || l == "ar" || l.contains("arab")) &&
                !track.fileName.lowercase(Locale.ROOT).endsWith(".sub")
        }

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

        // 5. Fallback: pick English track (Stremio or OpenSubtitles REST) & translate live via Firebase AI Logic
        val englishTrack = stremioTracks.firstOrNull { track ->
            val l = track.lang.lowercase(Locale.ROOT)
            (l == "eng" || l == "en" || l.contains("english")) &&
                !track.fileName.lowercase(Locale.ROOT).endsWith(".sub")
        } ?: stremioTracks.firstOrNull { !it.fileName.lowercase(Locale.ROOT).endsWith(".sub") }
            ?: fetchOpenSubtitlesRestTracksByLang(imdbId, isTv, season, episode, "eng").firstOrNull()

        if (englishTrack == null) {
            emit(SubtitleLoadState.Unavailable("لا تتوفر ترجمة أونلاين لهذا العمل حالياً"))
            return@flow
        }

        val englishText = downloadSubtitleText(englishTrack.url, englishTrack.encoding)
        if (englishText.isNullOrBlank()) {
            emit(SubtitleLoadState.Unavailable("تعذر تحميل ملف الترجمة أونلاين"))
            return@flow
        }

        val sourceCues = SubtitleParser.parseSrtOrVtt(englishText)
        if (sourceCues.isEmpty()) {
            emit(SubtitleLoadState.Unavailable("ملف الحوارات فارغ"))
            return@flow
        }

        try {
            val translatedCues = translateCuesWithGemini(sourceCues) { done, total, partial ->
                emit(SubtitleLoadState.Translating(done, total, partial))
            }

            if (translatedCues.isNotEmpty()) {
                if (hasArabicCues(translatedCues)) {
                    saveCuesToCache(cacheFile, translatedCues)
                }
                emit(
                    SubtitleLoadState.Ready(
                        cues = translatedCues,
                        sourceLabel = "ترجمة عربية فورية أونلاين",
                        isCached = false
                    )
                )
            } else {
                emit(SubtitleLoadState.Unavailable("تعذر استخراج الترجمة العربية"))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini subtitle translation timed out", e)
            emit(SubtitleLoadState.Unavailable("انتهت مهلة الترجمة الفورية"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini subtitle translation failed", e)
            emit(
                SubtitleLoadState.Unavailable(
                    e.localizedMessage ?: "تعذر إتمام الترجمة الفورية"
                )
            )
        }
    }.flowOn(Dispatchers.IO)

    suspend fun getAvailableSubtitleTracks(
        tmdbId: Int,
        isTv: Boolean,
        season: Int = 1,
        episode: Int = 1
    ): List<RemoteSubtitleTrack> = withContext(Dispatchers.IO) {
        if (tmdbId <= 0) return@withContext emptyList()
        val imdbId = tmdbRepository.getImdbId(tmdbId, isTv) ?: return@withContext emptyList()

        val restArabic = fetchOpenSubtitlesRestArabicTracks(imdbId, isTv, season, episode).map {
            it.copy(sourceName = "OpenSubtitles Arabic", requiresAiTranslation = false)
        }
        val stremioTracks = fetchStremioTracks(imdbId, isTv, season, episode)
        val stremioArabic = stremioTracks.filter { track ->
            val l = track.lang.lowercase(Locale.ROOT)
            (l == "ara" || l == "ar" || l.contains("arab")) &&
                !track.fileName.lowercase(Locale.ROOT).endsWith(".sub")
        }.map { it.copy(sourceName = "Stremio Arabic", requiresAiTranslation = false) }

        val englishForAi = stremioTracks.filter { track ->
            val l = track.lang.lowercase(Locale.ROOT)
            (l == "eng" || l == "en" || l.contains("english")) &&
                !track.fileName.lowercase(Locale.ROOT).endsWith(".sub")
        }.ifEmpty {
            fetchOpenSubtitlesRestTracksByLang(imdbId, isTv, season, episode, "eng")
        }.take(3).map {
            it.copy(sourceName = "ترجمة عربية فورية (AI)", requiresAiTranslation = true)
        }

        (restArabic + stremioArabic + englishForAi)
            .distinctBy { it.id.ifBlank { it.url } }
    }

    fun loadSpecificSubtitleTrack(
        tmdbId: Int,
        isTv: Boolean,
        season: Int = 1,
        episode: Int = 1,
        track: RemoteSubtitleTrack
    ): Flow<SubtitleLoadState> = flow {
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
            val translatedCues = translateCuesWithGemini(parsedCues) { done, total, partial ->
                emit(SubtitleLoadState.Translating(done, total, partial))
            }
            if (translatedCues.isNotEmpty()) {
                if (hasArabicCues(translatedCues)) {
                    saveCuesToCache(cacheFile, translatedCues)
                }
                emit(
                    SubtitleLoadState.Ready(
                        cues = translatedCues,
                        sourceLabel = "ترجمة عربية فورية: ${track.fileName.ifBlank { "AI" }}",
                        isCached = false
                    )
                )
            } else {
                emit(SubtitleLoadState.Unavailable("تعذر ترجمة الملف المختار"))
            }
        } catch (e: TimeoutCancellationException) {
            emit(SubtitleLoadState.Unavailable("انتهت مهلة الترجمة الفورية"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(SubtitleLoadState.Unavailable(e.localizedMessage ?: "تعذر إتمام الترجمة"))
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun translateCuesWithGemini(
        sourceCues: List<SubtitleCue>,
        onProgress: suspend (done: Int, total: Int, partialCues: List<SubtitleCue>) -> Unit
    ): List<SubtitleCue> {
        val result = MutableList(sourceCues.size) { sourceCues[it] }
        val total = sourceCues.size
        val batchSize = 25

        for (start in 0 until total step batchSize) {
            currentCoroutineContext().ensureActive()
            val end = minOf(start + batchSize, total)
            val batch = sourceCues.subList(start, end)

            val inputJsonArray = JSONArray()
            batch.forEach { cue ->
                inputJsonArray.put(
                    JSONObject().apply {
                        put("index", cue.index)
                        put("text", cue.text)
                    }
                )
            }

            val prompt = "Translate these subtitle cues into natural Arabic:\n$inputJsonArray"

            val jsonResponse = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonResponse.isNotBlank()) {
                val parsed = JSONObject(jsonResponse)
                val translationsArray = parsed.optJSONArray("translations")
                val translatedMap = mutableMapOf<Int, String>()
                if (translationsArray != null) {
                    for (i in 0 until translationsArray.length()) {
                        val item = translationsArray.optJSONObject(i) ?: continue
                        val idx = item.optInt("index", -1)
                        val arText = item.optString("arabic")
                        if (idx >= 0 && arText.isNotBlank()) {
                            translatedMap[idx] = arText
                        }
                    }
                }

                for (i in start until end) {
                    val orig = sourceCues[i]
                    val ar = translatedMap[orig.index]
                    if (!ar.isNullOrBlank()) {
                        result[i] = orig.copy(text = ar)
                    }
                }
            }

            onProgress(end, total, result.subList(0, end).toList())
        }

        return result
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
                if (enc.contains("utf")) 1 else 0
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
        private const val TAG = "SubtitleManager"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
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
                lines[0].startsWith("NOTE", ignoreCase = true)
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
                    TAG_REGEX.replace(line, "").trim()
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
        return cues
    }

    fun findActiveCue(cues: List<SubtitleCue>, positionMs: Long): SubtitleCue? {
        if (cues.isEmpty()) return null
        var low = 0
        var high = cues.lastIndex
        while (low <= high) {
            val mid = (low + high) ushr 1
            val cue = cues[mid]
            when {
                positionMs < cue.startMs -> high = mid - 1
                positionMs > cue.endMs -> low = mid + 1
                else -> return cue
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
