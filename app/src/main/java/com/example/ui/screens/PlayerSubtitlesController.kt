package com.example.ui.screens

import android.content.Context
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import com.example.data.subtitles.RemoteSubtitleTrack
import com.example.data.subtitles.SpokenAnchor
import com.example.data.subtitles.SubtitleCue
import com.example.data.subtitles.SubtitleLoadState
import com.example.data.subtitles.SubtitleManager
import com.example.data.subtitles.SubtitleParser
import com.example.player.StreamAudioCaptureProcessor
import com.example.ui.components.SubtitlePickerModal
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.TextWhite
import com.example.util.NetworkErrorFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

@OptIn(UnstableApi::class)
data class SimpleTextTrack(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val language: String?,
    val label: String?,
    val isArabicTrack: Boolean,
    val isEnglishTrack: Boolean,
    val isSupported: Boolean
)

@Stable
@OptIn(UnstableApi::class)
class PlayerSubtitlesState(
    val subtitleManager: SubtitleManager,
    val audioCaptureProcessor: StreamAudioCaptureProcessor,
    private val scope: CoroutineScope,
    private val onBanner: (String) -> Unit
) {
    var availableSubtitleTracks by mutableStateOf<List<RemoteSubtitleTrack>>(emptyList())
    var selectedSubtitleTrack by mutableStateOf<RemoteSubtitleTrack?>(null)
    var subtitleState by mutableStateOf<SubtitleLoadState>(SubtitleLoadState.Loading)
    var subtitleCues by mutableStateOf<List<SubtitleCue>>(emptyList())
    var subtitleStatusLabel by mutableStateOf("جاري جلب الترجمة العربية...")
    var subtitleOffsetMs by mutableLongStateOf(0L)
    var subtitlesEnabled by mutableStateOf(true)
    var showSubtitlePicker by mutableStateOf(false)
    var isLoadingSubtitleList by mutableStateOf(false)
    var subtitleReloadTrigger by mutableIntStateOf(0)
    var skipNextTrackReloadKey by mutableStateOf<String?>(null)

    var aiSmartSubtitlesEnabled by mutableStateOf(true)
    var userForcedAiTranslation by mutableStateOf(false)
    var userSelectedOnlineSubtitle by mutableStateOf(false)
    var isAiPickingBestSubtitle by mutableStateOf(false)
    var isAiSyncing by mutableStateOf(false)
    var pendingSmartSync by mutableStateOf(false)
    var smartSyncStartedAtMs by mutableLongStateOf(0L)
    var isSmartSyncActive by mutableStateOf(false)

    var availableTextTracks by mutableStateOf<List<SimpleTextTrack>>(emptyList())
    var selectedEmbeddedTextTrackId by mutableStateOf<String?>(null)
    var embeddedSubtitlesEnabled by mutableStateOf(false)
    var hasEmbeddedSubtitles by mutableStateOf(false)
    var embeddedSubtitleLang by mutableStateOf<String?>(null)
    var embeddedCueRawText by mutableStateOf<String?>(null)
    var previousEmbeddedCueRawText by mutableStateOf<String?>(null)
    var recentEnglishAnchors by mutableStateOf<List<SpokenAnchor>>(emptyList())
    var liveAiArabicText by mutableStateOf<String?>(null)
    var liveAiError by mutableStateOf<String?>(null)
    var activeOnlineCueText by mutableStateOf<String?>(null)

    var onDisableExoTextTracks: () -> Unit = {}
    var onEnableExoTextTrack: (SimpleTextTrack?) -> Unit = {}

    fun resetForMediaChange() {
        availableSubtitleTracks = emptyList()
        selectedSubtitleTrack = null
        subtitleCues = emptyList()
        activeOnlineCueText = null
        subtitleOffsetMs = 0L
        subtitlesEnabled = true
        embeddedSubtitlesEnabled = false
        selectedEmbeddedTextTrackId = null
        hasEmbeddedSubtitles = false
        embeddedSubtitleLang = null
        availableTextTracks = emptyList()
        userSelectedOnlineSubtitle = false
        userForcedAiTranslation = false
        liveAiArabicText = null
        liveAiError = null
        embeddedCueRawText = null
        previousEmbeddedCueRawText = null
        recentEnglishAnchors = emptyList()
        audioCaptureProcessor.clear()
        audioCaptureProcessor.captureEnabled = false
        pendingSmartSync = false
        isSmartSyncActive = false
        isAiSyncing = false
        isAiPickingBestSubtitle = false
        skipNextTrackReloadKey = null
    }

    fun resetForStreamChange() {
        embeddedSubtitlesEnabled = false
        selectedEmbeddedTextTrackId = null
        hasEmbeddedSubtitles = false
        embeddedSubtitleLang = null
        availableTextTracks = emptyList()
        embeddedCueRawText = null
        previousEmbeddedCueRawText = null
        recentEnglishAnchors = emptyList()
        liveAiArabicText = null
        audioCaptureProcessor.clear()
        pendingSmartSync = false
        isAiSyncing = false
    }

    fun updateActiveCue(positionMs: Long) {
        val effectiveMs = (positionMs + subtitleOffsetMs).coerceAtLeast(0L)
        activeOnlineCueText = SubtitleParser.findActiveCue(subtitleCues, effectiveMs)?.text
    }

    fun adjustOffset(deltaMs: Long) {
        subtitleOffsetMs = (subtitleOffsetMs + deltaMs).coerceIn(-60_000L, 60_000L)
        onBanner("توقيت الترجمة: ${formatSubtitleOffsetSec(subtitleOffsetMs)}")
    }

    fun resetOffset() {
        subtitleOffsetMs = 0L
        onBanner("تمت إعادة ضبط توقيت الترجمة (0.0s)")
    }

    fun onTracksChanged(tracks: Tracks) {
        val parsed = mutableListOf<SimpleTextTrack>()
        var bestLang: String? = null
        tracks.groups.forEachIndexed { groupIdx, group ->
            if (group.type != C.TRACK_TYPE_TEXT) return@forEachIndexed
            for (trackIdx in 0 until group.length) {
                val format = group.getTrackFormat(trackIdx)
                val lang = format.language?.lowercase(Locale.US)?.trim()
                val label = format.label?.trim()
                val combined = "${lang.orEmpty()} ${label.orEmpty()}".lowercase(Locale.US)
                val isArabic = lang in setOf("ar", "ara", "arb") ||
                    combined.contains("arabic") || combined.contains("عرب")
                val isEnglish = lang in setOf("en", "eng") ||
                    combined.contains("english") || combined.contains("انجليز") || combined.contains("إنجليز")
                if (bestLang == null && !lang.isNullOrBlank()) bestLang = lang
                if (isArabic) bestLang = lang ?: "ar"
                parsed += SimpleTextTrack(
                    id = "${groupIdx}_$trackIdx",
                    groupIndex = groupIdx,
                    trackIndex = trackIdx,
                    language = lang,
                    label = label,
                    isArabicTrack = isArabic,
                    isEnglishTrack = isEnglish,
                    isSupported = group.isTrackSupported(trackIdx)
                )
            }
        }
        availableTextTracks = parsed
        hasEmbeddedSubtitles = parsed.any { it.isSupported }
        embeddedSubtitleLang = bestLang
    }

    fun onCues(cueGroup: CueGroup, currentPositionMs: Long) {
        val text = cueGroup.cues
            .mapNotNull { it.text?.toString()?.trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n")
        val nextRaw = SubtitleManager.cleanSpokenLine(text).ifBlank { null }
        if (nextRaw != embeddedCueRawText) {
            if (!embeddedCueRawText.isNullOrBlank()) {
                previousEmbeddedCueRawText = embeddedCueRawText
            }
            embeddedCueRawText = nextRaw
            if (nextRaw != null && nextRaw.length >= 4 && !subtitleManager.containsArabicLetters(nextRaw)) {
                val currentList = recentEnglishAnchors
                val last = currentList.lastOrNull()
                recentEnglishAnchors = when {
                    last != null && nextRaw.length > last.text.length &&
                        nextRaw.startsWith(last.text, ignoreCase = true) ->
                        currentList.dropLast(1) + SpokenAnchor(last.positionMs, nextRaw)
                    last != null && last.text.equals(nextRaw, ignoreCase = true) ->
                        currentList
                    else ->
                        (currentList + SpokenAnchor(currentPositionMs.coerceAtLeast(0L), nextRaw)).takeLast(6)
                }
            }
        }
    }

    fun selectEmbeddedArabicTrack(track: SimpleTextTrack) {
        subtitlesEnabled = true
        embeddedSubtitlesEnabled = true
        selectedEmbeddedTextTrackId = track.id
        selectedSubtitleTrack = null
        userSelectedOnlineSubtitle = false
        liveAiArabicText = null
        liveAiError = null
        isSmartSyncActive = true
        pendingSmartSync = false
        onEnableExoTextTrack(track)
        subtitleStatusLabel = "ترجمة مدمجة متزامنة مع الصوت (100%)"
        onBanner("ترجمة عربية مدمجة متزامنة مع الصوت")
    }

    fun triggerSmartAiSubtitleSync(isUsingNativePlayer: Boolean) {
        liveAiError = null
        subtitlesEnabled = true

        val activeEmbeddedArabic = embeddedSubtitlesEnabled &&
            selectedEmbeddedTextTrackId != null &&
            (availableTextTracks.firstOrNull { it.id == selectedEmbeddedTextTrackId }?.isArabicTrack == true ||
                (!embeddedCueRawText.isNullOrBlank() && subtitleManager.containsArabicLetters(embeddedCueRawText.orEmpty())))

        if (activeEmbeddedArabic) {
            pendingSmartSync = false
            isAiSyncing = false
            isSmartSyncActive = true
            onBanner("الترجمة العربية المدمجة متزامنة 100% مع الكلام")
            return
        }

        val syncableEmbeddedTrack = availableTextTracks.firstOrNull { it.isSupported && it.isEnglishTrack }
            ?: availableTextTracks.firstOrNull { it.isSupported && !it.isArabicTrack }

        if (isUsingNativePlayer && subtitleCues.isNotEmpty()) {
            if (pendingSmartSync || isAiSyncing) {
                pendingSmartSync = false
                isAiSyncing = false
                onBanner("تم إلغاء مطابقة التوقيت")
                return
            }
            if (syncableEmbeddedTrack != null) {
                onEnableExoTextTrack(syncableEmbeddedTrack)
            }
            embeddedSubtitlesEnabled = false
            selectedEmbeddedTextTrackId = null
            aiSmartSubtitlesEnabled = true
            isSmartSyncActive = false
            smartSyncStartedAtMs = SystemClock.elapsedRealtime()
            pendingSmartSync = true
            onBanner("جاري الاستماع للصوت لمطابقة توقيت الترجمة...")
            return
        }

        if (syncableEmbeddedTrack != null && subtitleCues.isEmpty()) {
            if (selectedSubtitleTrack?.isEmbeddedStream == true) {
                selectedSubtitleTrack = null
                liveAiArabicText = null
                pendingSmartSync = false
                isSmartSyncActive = false
                subtitleReloadTrigger++
                onBanner("تم التبديل إلى الترجمة العادية")
                return
            }
            onEnableExoTextTrack(syncableEmbeddedTrack)
            embeddedSubtitlesEnabled = false
            selectedEmbeddedTextTrackId = null
            userSelectedOnlineSubtitle = false
            userForcedAiTranslation = false
            aiSmartSubtitlesEnabled = true
            pendingSmartSync = false
            isSmartSyncActive = false
            selectedSubtitleTrack = RemoteSubtitleTrack(
                id = SubtitleManager.EMBEDDED_AI_TRACK_ID,
                url = "embedded://ai",
                lang = "ar",
                fileName = "ترجمة AI مباشرة من الكلام الإنجليزي",
                sourceName = "AI مباشر",
                requiresAiTranslation = true,
                isEmbeddedStream = true
            )
            onBanner("تم تفعيل الترجمة الذكية المباشرة من الكلام الإنجليزي")
            return
        }

        val isAiExplicitlyActive =
            userForcedAiTranslation || selectedSubtitleTrack?.id == SubtitleManager.AI_SMART_UNIVERSAL_ID

        if (!aiSmartSubtitlesEnabled || !isAiExplicitlyActive) {
            aiSmartSubtitlesEnabled = true
            embeddedSubtitlesEnabled = false
            selectedEmbeddedTextTrackId = null
            selectedSubtitleTrack = null
            userSelectedOnlineSubtitle = true
            userForcedAiTranslation = true
            pendingSmartSync = false
            isSmartSyncActive = false
            subtitleReloadTrigger++
            onBanner("جاري تشغيل الترجمة الذكية AI...")
        } else {
            aiSmartSubtitlesEnabled = false
            userForcedAiTranslation = false
            pendingSmartSync = false
            isSmartSyncActive = false
            liveAiArabicText = null
            subtitleReloadTrigger++
            onBanner("تم التبديل إلى الترجمة العادية")
        }
    }

    fun pickBestSubtitleWithAi(
        tmdbId: Int,
        isTv: Boolean,
        season: Int,
        episode: Int,
        movieTitle: String,
        videoDurationMs: Long,
        streamUrlHint: String?
    ) {
        if (tmdbId <= 0 || isAiPickingBestSubtitle) return
        isAiPickingBestSubtitle = true
        onBanner("جاري تحليل الترجمات لاختيار الأقرب للعمل...")
        scope.launch {
            val result = subtitleManager.pickClosestSubtitleWithAi(
                tmdbId = tmdbId,
                isTv = isTv,
                season = season,
                episode = episode,
                movieTitle = movieTitle,
                videoDurationMs = videoDurationMs,
                videoHeight = 0,
                streamUrlHint = streamUrlHint,
                spokenAnchors = recentEnglishAnchors
            )
            isAiPickingBestSubtitle = false
            if (result != null) {
                subtitleCues = result.cues
                subtitleOffsetMs = 0L
                userSelectedOnlineSubtitle = true
                subtitlesEnabled = true
                embeddedSubtitlesEnabled = false
                selectedEmbeddedTextTrackId = null
                embeddedCueRawText = null
                activeOnlineCueText = null
                liveAiArabicText = null
                liveAiError = null
                userForcedAiTranslation = false
                isSmartSyncActive = false
                pendingSmartSync = false
                onDisableExoTextTracks()
                skipNextTrackReloadKey = "${result.track.id}|${result.track.url}"
                selectedSubtitleTrack = result.track
                availableSubtitleTracks = availableSubtitleTracks.map { item ->
                    if (item.url == result.track.url) {
                        item.copy(isAiBestMatch = true, aiMatchReason = result.reasonAr)
                    } else {
                        item.copy(isAiBestMatch = false, aiMatchReason = null)
                    }
                }
                val status = if (result.usedAi) {
                    "ترجمة عربية الأقرب للعمل (AI) • ${result.reasonAr}"
                } else {
                    "ترجمة عربية مطابقة • ${result.reasonAr}"
                }
                subtitleStatusLabel = status
                showSubtitlePicker = false
                onBanner(status)
            } else {
                onBanner("لم تتوفر ترجمة عربية متاحة — جرّب الترجمة الذكية AI")
            }
        }
    }

    fun selectTrackFromPicker(track: RemoteSubtitleTrack) {
        if (track.isEmbeddedStream) {
            val embeddedArabic = availableTextTracks.firstOrNull { it.isSupported && it.isArabicTrack }
            if (embeddedArabic != null) {
                selectEmbeddedArabicTrack(embeddedArabic)
            } else {
                userSelectedOnlineSubtitle = false
                subtitlesEnabled = true
                aiSmartSubtitlesEnabled = true
                embeddedSubtitlesEnabled = false
                selectedEmbeddedTextTrackId = null
                selectedSubtitleTrack = track
                liveAiError = null
                val englishTrack = availableTextTracks.firstOrNull { it.isSupported && it.isEnglishTrack }
                onEnableExoTextTrack(englishTrack)
                onBanner("ترجمة عربية ذكية AI متزامنة مع الصوت")
            }
        } else {
            val isSameTrack = selectedSubtitleTrack?.url == track.url &&
                selectedSubtitleTrack?.id == track.id
            userSelectedOnlineSubtitle = true
            subtitlesEnabled = true
            embeddedSubtitlesEnabled = false
            selectedEmbeddedTextTrackId = null
            embeddedCueRawText = null
            activeOnlineCueText = null
            liveAiArabicText = null
            liveAiError = null
            subtitleOffsetMs = 0L
            pendingSmartSync = false
            isSmartSyncActive = false
            userForcedAiTranslation = false
            onDisableExoTextTracks()
            selectedSubtitleTrack = track
            if (isSameTrack) {
                subtitleReloadTrigger++
            }
            onBanner("جاري تحميل الترجمة: ${track.fileName.ifBlank { "عربي أونلاين" }}")
        }
    }

    fun disableSubtitles() {
        userSelectedOnlineSubtitle = false
        subtitlesEnabled = false
        embeddedSubtitlesEnabled = false
        selectedEmbeddedTextTrackId = null
        pendingSmartSync = false
        isAiSyncing = false
        onBanner("تم إيقاف الترجمة")
    }

    fun computeDisplayedText(): String? {
        if (!subtitlesEnabled) return null
        val rawEmbedded = embeddedCueRawText
        val currentTrack = selectedSubtitleTrack
        val isExplicitOnlineTrack = currentTrack != null && !currentTrack.isEmbeddedStream
        return when {
            isExplicitOnlineTrack ->
                activeOnlineCueText?.takeIf { it.isNotBlank() }
            embeddedSubtitlesEnabled && selectedEmbeddedTextTrackId != null ->
                rawEmbedded?.takeIf { it.isNotBlank() && subtitleManager.containsArabicLetters(it) }
                    ?: activeOnlineCueText?.takeIf { it.isNotBlank() }
            selectedSubtitleTrack?.isEmbeddedStream == true ->
                liveAiArabicText?.takeIf { it.isNotBlank() }
            hasEmbeddedSubtitles && !rawEmbedded.isNullOrBlank() && subtitleManager.containsArabicLetters(rawEmbedded) ->
                rawEmbedded
            !activeOnlineCueText.isNullOrBlank() ->
                activeOnlineCueText
            aiSmartSubtitlesEnabled && selectedSubtitleTrack == null && subtitleCues.isEmpty() && !liveAiArabicText.isNullOrBlank() ->
                liveAiArabicText
            else -> null
        }
    }
}

@Composable
fun rememberPlayerSubtitlesState(
    context: Context,
    tmdbId: Int,
    isTv: Boolean,
    season: Int,
    episode: Int,
    movieTitle: String,
    initialPositionMs: Long,
    currentPositionProvider: () -> Long,
    videoDurationMs: Long,
    streamUrlHint: String?,
    isUsingNativePlayer: Boolean,
    onBanner: (String) -> Unit
): PlayerSubtitlesState {
    val scope = rememberCoroutineScope()
    val subtitleManager = remember(context) { SubtitleManager(context) }
    val audioCaptureProcessor = remember { StreamAudioCaptureProcessor() }
    val latestOnBanner by rememberUpdatedState(onBanner)
    val latestPositionProvider by rememberUpdatedState(currentPositionProvider)
    val latestDurationMs by rememberUpdatedState(videoDurationMs)
    val latestStreamUrl by rememberUpdatedState(streamUrlHint)
    val latestUsingNative by rememberUpdatedState(isUsingNativePlayer)

    val state = remember(subtitleManager, audioCaptureProcessor) {
        PlayerSubtitlesState(
            subtitleManager = subtitleManager,
            audioCaptureProcessor = audioCaptureProcessor,
            scope = scope,
            onBanner = { latestOnBanner(it) }
        )
    }

    LaunchedEffect(tmdbId, isTv, season, episode) {
        state.resetForMediaChange()
    }

    // Automatic online Arabic subtitles + batch Gemini AI fallback
    LaunchedEffect(
        tmdbId,
        isTv,
        season,
        episode,
        state.subtitleReloadTrigger,
        state.selectedSubtitleTrack,
        state.userForcedAiTranslation
    ) {
        if (tmdbId <= 0) {
            state.subtitleState = SubtitleLoadState.Unavailable("بث مخصص بدون معرف ترجمة")
            state.subtitleStatusLabel = "بث مخصص بدون معرف ترجمة"
            return@LaunchedEffect
        }
        val currentSelected = state.selectedSubtitleTrack
        if (currentSelected != null) {
            val currentKey = "${currentSelected.id}|${currentSelected.url}"
            if (state.skipNextTrackReloadKey == currentKey) {
                state.skipNextTrackReloadKey = null
                return@LaunchedEffect
            }
        }
        if (currentSelected?.isEmbeddedStream != true) {
            state.subtitleCues = emptyList()
            state.activeOnlineCueText = null
        }
        val positionProvider = { latestPositionProvider().coerceAtLeast(initialPositionMs) }
        val flow = if (currentSelected != null) {
            state.subtitleManager.loadSpecificSubtitleTrack(
                tmdbId = tmdbId,
                isTv = isTv,
                season = season,
                episode = episode,
                track = currentSelected,
                priorityPositionProvider = positionProvider
            )
        } else {
            state.subtitleManager.loadMandatoryArabicSubtitles(
                tmdbId = tmdbId,
                isTv = isTv,
                season = season,
                episode = episode,
                forceRefresh = state.subtitleReloadTrigger > 0,
                preferAiTranslation = state.userForcedAiTranslation,
                priorityPositionProvider = positionProvider,
                movieTitle = movieTitle,
                videoDurationMs = latestDurationMs,
                videoHeight = 0,
                streamUrlHint = latestStreamUrl,
                spokenAnchors = state.recentEnglishAnchors
            )
        }
        flow.collect { loadState ->
            state.subtitleState = loadState
            val embeddedPriorityActive = state.embeddedSubtitlesEnabled &&
                state.selectedEmbeddedTextTrackId != null &&
                state.selectedSubtitleTrack == null
            when (loadState) {
                is SubtitleLoadState.Loading -> {
                    if (!embeddedPriorityActive) {
                        state.subtitleStatusLabel = "جاري جلب الترجمة العربية..."
                    }
                }
                is SubtitleLoadState.Translating -> {
                    state.subtitleCues = loadState.partialCues
                    if (!embeddedPriorityActive) {
                        state.subtitleStatusLabel = "ترجمة ذكية AI (${loadState.translatedCount}/${loadState.totalCount})..."
                    }
                }
                is SubtitleLoadState.Ready -> {
                    state.subtitleCues = loadState.cues
                    if (!embeddedPriorityActive) {
                        state.subtitleStatusLabel = loadState.sourceLabel
                    }
                }
                is SubtitleLoadState.Unavailable -> {
                    if (!embeddedPriorityActive) {
                        state.subtitleStatusLabel = loadState.reason
                        if (currentSelected != null && !currentSelected.isEmbeddedStream) {
                            latestOnBanner(loadState.reason)
                        }
                    }
                }
            }
        }
    }

    // Real-time AI spoken dialogue translation for embedded cues
    LaunchedEffect(
        state.embeddedCueRawText,
        state.aiSmartSubtitlesEnabled,
        state.subtitlesEnabled,
        state.selectedSubtitleTrack,
        state.embeddedSubtitlesEnabled,
        state.selectedEmbeddedTextTrackId,
        state.subtitleCues.isEmpty()
    ) {
        val raw = state.embeddedCueRawText
        if (!state.subtitlesEnabled || raw.isNullOrBlank()) {
            state.liveAiArabicText = null
            return@LaunchedEffect
        }
        if (state.embeddedSubtitlesEnabled && state.selectedEmbeddedTextTrackId != null) {
            state.liveAiArabicText = null
            state.subtitleStatusLabel = "ترجمة مدمجة متزامنة مع الصوت"
            return@LaunchedEffect
        }
        if (state.subtitleManager.containsArabicLetters(raw)) {
            state.liveAiArabicText = raw
            state.liveAiError = null
            state.subtitleStatusLabel = "ترجمة مدمجة متزامنة مع الصوت (100%)"
            return@LaunchedEffect
        }
        val isExplicitLiveAi = state.selectedSubtitleTrack?.isEmbeddedStream == true
        val useLiveAi = isExplicitLiveAi || (state.aiSmartSubtitlesEnabled && state.subtitleCues.isEmpty())
        if (!useLiveAi || (state.selectedSubtitleTrack != null && !isExplicitLiveAi)) {
            state.liveAiArabicText = null
            return@LaunchedEffect
        }
        val cached = state.subtitleManager.getCachedLiveTranslation(raw)
        if (!cached.isNullOrBlank()) {
            state.liveAiArabicText = cached
            state.liveAiError = null
            state.subtitleStatusLabel = "ترجمة ذكية AI متزامنة مع الصوت"
            return@LaunchedEffect
        }
        state.liveAiArabicText = null
        val result = state.subtitleManager.translateLiveLineToArabic(
            rawLine = raw,
            previousLine = state.previousEmbeddedCueRawText
        )
        if (result.isSuccess) {
            val translated = result.getOrNull()
            if (!translated.isNullOrBlank()) {
                state.liveAiArabicText = translated
                state.liveAiError = null
                state.subtitleStatusLabel = "ترجمة ذكية AI متزامنة مع الصوت"
            }
        } else {
            state.liveAiArabicText = null
            val formattedErr = NetworkErrorFormatter.format(
                result.exceptionOrNull(),
                "تعذرت الترجمة الفورية بالذكاء الاصطناعي"
            )
            state.liveAiError = formattedErr
            if (isExplicitLiveAi) {
                state.subtitleStatusLabel = formattedErr
            }
        }
    }

    // Fetch available online & embedded subtitle tracks when picker opens
    LaunchedEffect(
        state.showSubtitlePicker,
        tmdbId,
        isTv,
        season,
        episode,
        state.hasEmbeddedSubtitles,
        state.embeddedSubtitleLang
    ) {
        if (state.showSubtitlePicker) {
            state.isLoadingSubtitleList = true
            state.availableSubtitleTracks = state.subtitleManager.getAvailableSubtitleTracks(
                tmdbId = tmdbId,
                isTv = isTv,
                season = season,
                episode = episode,
                hasEmbeddedStreamSubtitles = state.hasEmbeddedSubtitles,
                embeddedStreamLang = state.embeddedSubtitleLang,
                videoHeight = 0,
                streamUrlHint = latestStreamUrl
            )
            state.isLoadingSubtitleList = false
        }
    }

    // Smart AI Sync (text anchor alignment + direct ExoPlayer PCM audio alignment)
    LaunchedEffect(state.pendingSmartSync, state.smartSyncStartedAtMs) {
        if (!state.pendingSmartSync) {
            state.audioCaptureProcessor.captureEnabled = false
            state.isAiSyncing = false
            return@LaunchedEffect
        }
        state.audioCaptureProcessor.clear()
        state.audioCaptureProcessor.captureEnabled = true
        try {
            val deadlineMs = state.smartSyncStartedAtMs + 45_000L
            var lastTextSignature = ""
            var lastAudioAttemptAtMs = 0L
            var lastAudioEndPosMs = -1L
            var attempts = 0
            var lastFailureNote = "لم يُلتقط حوار واضح للمطابقة — جرّب الضغط أثناء كلام واضح"

            while (state.pendingSmartSync && SystemClock.elapsedRealtime() < deadlineMs) {
                val cuesSnapshot = state.subtitleCues
                if (cuesSnapshot.isEmpty()) {
                    state.pendingSmartSync = false
                    state.isAiSyncing = false
                    return@LaunchedEffect
                }

                val strongTextAnchors = state.recentEnglishAnchors.filter { it.text.length >= 10 }
                if (strongTextAnchors.size >= 2) {
                    val textSlice = state.recentEnglishAnchors.takeLast(5)
                    val sig = textSlice.joinToString("|") { "${it.positionMs}:${it.text}" }
                    if (sig != lastTextSignature) {
                        lastTextSignature = sig
                        state.isAiSyncing = true
                        val textAligned = state.subtitleManager.computeMultiLineSmartSyncOffsetMs(
                            spokenAnchors = textSlice,
                            cues = cuesSnapshot,
                            currentOffsetMs = state.subtitleOffsetMs
                        )
                        state.isAiSyncing = false
                        if (!state.pendingSmartSync) return@LaunchedEffect
                        if (textAligned != null) {
                            state.subtitleOffsetMs = textAligned
                            state.pendingSmartSync = false
                            state.isSmartSyncActive = true
                            val label = formatSubtitleOffsetSec(textAligned)
                            state.subtitleStatusLabel = "ترجمة متزامنة مع الصوت ($label)"
                            latestOnBanner("تمت مطابقة الصوت مع الترجمة ($label)")
                            return@LaunchedEffect
                        }
                    }
                }

                val now = SystemClock.elapsedRealtime()
                val canTryAudio = latestUsingNative && (lastAudioAttemptAtMs == 0L || now - lastAudioAttemptAtMs >= 4_500L)
                if (canTryAudio) {
                    val clip = state.audioCaptureProcessor.snapshotClip(maxDurationSec = 12, minDurationMs = 5_000L)
                    if (clip != null) {
                        val clipEndPosMs = clip.clipStartPosMs + clip.durationMs
                        val isNewAudio = lastAudioEndPosMs < 0L || abs(clipEndPosMs - lastAudioEndPosMs) >= 3_500L
                        if (isNewAudio && clip.rmsEnergy >= 100.0) {
                            lastAudioAttemptAtMs = now
                            lastAudioEndPosMs = clipEndPosMs
                            attempts += 1
                            state.isAiSyncing = true
                            latestOnBanner("جاري مطابقة الصوت الفعلي مع توقيت الترجمة...")

                            val audioResult = state.subtitleManager.alignAudioClipToSubtitles(
                                clip = clip,
                                cues = cuesSnapshot,
                                currentOffsetMs = state.subtitleOffsetMs
                            )
                            state.isAiSyncing = false
                            if (!state.pendingSmartSync) return@LaunchedEffect

                            if (audioResult.offsetMs != null) {
                                state.subtitleOffsetMs = audioResult.offsetMs
                                state.pendingSmartSync = false
                                state.isSmartSyncActive = true
                                val label = formatSubtitleOffsetSec(audioResult.offsetMs)
                                state.subtitleStatusLabel = "ترجمة متزامنة مع الصوت ($label)"
                                latestOnBanner("تمت مطابقة الصوت مع الترجمة ($label)")
                                return@LaunchedEffect
                            }

                            lastFailureNote = audioResult.statusNoteAr
                            if (attempts >= 3) {
                                state.pendingSmartSync = false
                                latestOnBanner(lastFailureNote)
                                return@LaunchedEffect
                            } else {
                                latestOnBanner("جاري الاستماع لجملة أخرى لتأكيد التوقيت...")
                            }
                        } else if (isNewAudio && clip.rmsEnergy < 100.0) {
                            lastFailureNote = "المقطع الحالي صامت أو منخفض الصوت — انتظر لحظة حوار"
                        }
                    }
                }
                delay(450L)
            }

            if (state.pendingSmartSync) {
                state.pendingSmartSync = false
                state.isAiSyncing = false
                latestOnBanner(lastFailureNote)
            }
        } finally {
            state.audioCaptureProcessor.captureEnabled = false
        }
    }

    return state
}

@Composable
fun ArabicSubtitleOverlay(
    text: String?,
    visible: Boolean,
    showControls: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = 32.dp,
                end = 32.dp,
                bottom = if (showControls) 148.dp else 36.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        if (visible && !text.isNullOrBlank()) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = text,
                        style = TextStyle(
                            color = Color.Black,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            textDirection = TextDirection.Rtl,
                            lineHeight = 44.sp,
                            drawStyle = Stroke(width = 8f, join = StrokeJoin.Round)
                        )
                    )
                    Text(
                        text = text,
                        style = TextStyle(
                            color = Color.White,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            textDirection = TextDirection.Rtl,
                            lineHeight = 44.sp,
                            shadow = Shadow(
                                color = Color.Black,
                                offset = Offset(1.5f, 2f),
                                blurRadius = 3f
                            )
                        ),
                        modifier = Modifier.testTag("mandatory_arabic_subtitle_text")
                    )
                }
            }
        }
    }
}

@Composable
fun SubtitleLoadingChip(
    subtitleState: SubtitleLoadState,
    modifier: Modifier = Modifier
) {
    val isActive = subtitleState is SubtitleLoadState.Loading || subtitleState is SubtitleLoadState.Translating
    AnimatedVisibility(
        visible = isActive,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val label = when (subtitleState) {
            is SubtitleLoadState.Loading -> "جاري جلب الترجمة العربية..."
            is SubtitleLoadState.Translating -> "ترجمة ذكية AI (${subtitleState.translatedCount}/${subtitleState.totalCount})"
            else -> ""
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(CinemaBlack.copy(alpha = 0.78f))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (subtitleState is SubtitleLoadState.Translating) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = CinemaCyan,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                CircularProgressIndicator(
                    color = CinemaGold,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                color = TextWhite,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun PlayerSubtitlePickerHost(
    state: PlayerSubtitlesState,
    tmdbId: Int,
    isTv: Boolean,
    season: Int,
    episode: Int,
    title: String,
    videoDurationMs: Long,
    streamUrlHint: String?
) {
    if (!state.showSubtitlePicker) return
    SubtitlePickerModal(
        tracks = state.availableSubtitleTracks,
        selectedTrack = state.selectedSubtitleTrack,
        subtitlesEnabled = state.subtitlesEnabled,
        isLoadingTracks = state.isLoadingSubtitleList,
        isAiPickingBest = state.isAiPickingBestSubtitle,
        onAiPickBestSubtitle = if (tmdbId > 0) {
            {
                state.pickBestSubtitleWithAi(
                    tmdbId = tmdbId,
                    isTv = isTv,
                    season = season,
                    episode = episode,
                    movieTitle = title,
                    videoDurationMs = videoDurationMs,
                    streamUrlHint = streamUrlHint
                )
            }
        } else {
            null
        },
        onSelectTrack = { track -> state.selectTrackFromPicker(track) },
        onDisableSubtitles = { state.disableSubtitles() },
        onDismiss = { state.showSubtitlePicker = false }
    )
}

fun formatSubtitleOffsetSec(offsetMs: Long): String {
    val sec = offsetMs / 1000.0
    return if (offsetMs > 0L) {
        String.format(Locale.US, "+%.1fs", sec)
    } else {
        String.format(Locale.US, "%.1fs", sec)
    }
}
