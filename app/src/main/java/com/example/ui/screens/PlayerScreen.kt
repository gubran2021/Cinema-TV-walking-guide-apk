package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.os.Build
import android.view.PointerIcon
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.extractor.NativeStreamSniffer
import com.example.data.extractor.ServerStreamResolver
import com.example.data.extractor.SniffedStream
import com.example.data.model.PlayerSession
import com.example.data.model.StreamResolution
import com.example.data.subtitle.OnlineSubtitleService
import com.example.data.subtitle.OnlineSubtitleTrack
import com.example.data.subtitle.SubtitleCue
import com.example.data.subtitle.SubtitleStylePrefs
import com.example.data.subtitle.SubtitleStyleStorage
import com.example.ui.components.OnlineSubtitlesModal
import com.example.ui.components.SubtitleOverlayView
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaCardBorder
import com.example.ui.theme.CinemaDark
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun PlayerScreen(
    session: PlayerSession?,
    autoPlayNext: Boolean = true,
    onBack: () -> Unit,
    onSwitchServer: (Int) -> Unit,
    onStreamIntercepted: (StreamResolution.DirectStream) -> Unit,
    onFallbackToWeb: (failedStreamUrl: String?) -> Unit,
    onNextEpisode: () -> Boolean,
    onSaveProgress: (Long, Long) -> Unit,
    onResolveImdbId: (suspend (tmdbId: Int, isTv: Boolean) -> String?)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var subtitleStyle by remember { mutableStateOf(SubtitleStyleStorage.load(context)) }
    var subtitleTracks by remember(session?.tmdbId, session?.isTv, session?.season, session?.episode) {
        mutableStateOf<List<OnlineSubtitleTrack>>(emptyList())
    }
    var selectedSubtitleTrack by remember(session?.tmdbId, session?.isTv, session?.season, session?.episode) {
        mutableStateOf<OnlineSubtitleTrack?>(null)
    }
    var activeSubtitleCues by remember(session?.tmdbId, session?.isTv, session?.season, session?.episode) {
        mutableStateOf<List<SubtitleCue>>(emptyList())
    }
    var isLoadingSubtitles by remember(session?.tmdbId, session?.isTv, session?.season, session?.episode) {
        mutableStateOf(false)
    }
    var subtitleStatusMessage by remember(session?.tmdbId, session?.isTv, session?.season, session?.episode) {
        mutableStateOf<String?>(null)
    }
    var showSubtitlesModal by remember { mutableStateOf(false) }
    var subtitleRefreshNonce by remember { mutableIntStateOf(0) }
    var activeVideoDurationMs by remember(session?.tmdbId, session?.isTv, session?.season, session?.episode) {
        mutableLongStateOf(0L)
    }
    var didUserManuallySelectSubtitle by remember(session?.tmdbId, session?.isTv, session?.season, session?.episode) {
        mutableStateOf(false)
    }
    var didMatchSubtitleWithDuration by remember(session?.tmdbId, session?.isTv, session?.season, session?.episode) {
        mutableStateOf(false)
    }

    fun updateSubtitleStyle(next: SubtitleStylePrefs) {
        subtitleStyle = next
        SubtitleStyleStorage.save(context, next)
    }

    fun selectAndLoadTrack(track: OnlineSubtitleTrack?, isManual: Boolean = true) {
        if (isManual) {
            didUserManuallySelectSubtitle = true
        }
        selectedSubtitleTrack = track
        if (track == null) {
            activeSubtitleCues = emptyList()
            return
        }
        scope.launch {
            isLoadingSubtitles = true
            val cues = OnlineSubtitleService.downloadAndParse(track)
            if (selectedSubtitleTrack?.url == track.url) {
                activeSubtitleCues = cues
                if (cues.isEmpty()) {
                    subtitleStatusMessage = "تعذّر تحميل ملف الترجمة المحدد."
                }
            }
            isLoadingSubtitles = false
        }
    }

    LaunchedEffect(
        session?.tmdbId,
        session?.isTv,
        session?.season,
        session?.episode,
        subtitleRefreshNonce
    ) {
        val current = session ?: return@LaunchedEffect
        val resolver = onResolveImdbId ?: return@LaunchedEffect
        if (current.tmdbId <= 0) {
            subtitleStatusMessage = "لا تتوفر ترجمة أون لاين للروابط المخصصة."
            return@LaunchedEffect
        }
        isLoadingSubtitles = true
        subtitleStatusMessage = null
        val imdbId = runCatching { resolver(current.tmdbId, current.isTv) }.getOrNull()
        if (imdbId.isNullOrBlank()) {
            subtitleTracks = emptyList()
            subtitleStatusMessage = "لم يتم العثور على معرّف IMDb لهذا العمل."
            isLoadingSubtitles = false
            return@LaunchedEffect
        }
        val fetched = OnlineSubtitleService.fetchTracks(
            imdbId = imdbId,
            isTv = current.isTv,
            season = current.season,
            episode = current.episode
        )
        subtitleTracks = fetched
        if (fetched.isEmpty()) {
            subtitleStatusMessage = "لا توجد ترجمات متاحة لهذا العمل حالياً."
            isLoadingSubtitles = false
            return@LaunchedEffect
        }
        // Automatically select the subtitle track whose timing best matches the movie/episode
        if (subtitleStyle.enabled && !didUserManuallySelectSubtitle && selectedSubtitleTrack == null) {
            val matched = OnlineSubtitleService.selectBestMatchingTrack(
                candidates = fetched,
                videoDurationMs = activeVideoDurationMs
            )
            if (matched != null) {
                selectedSubtitleTrack = matched.first
                activeSubtitleCues = matched.second
                if (activeVideoDurationMs > 60_000L) {
                    didMatchSubtitleWithDuration = true
                }
            }
        }
        isLoadingSubtitles = false
    }

    // Re-score once the real video duration is known so timing matches the active cut/release
    LaunchedEffect(activeVideoDurationMs > 60_000L, subtitleTracks) {
        if (activeVideoDurationMs <= 60_000L || subtitleTracks.isEmpty()) return@LaunchedEffect
        if (!subtitleStyle.enabled || didUserManuallySelectSubtitle || didMatchSubtitleWithDuration) {
            return@LaunchedEffect
        }
        val matched = OnlineSubtitleService.selectBestMatchingTrack(
            candidates = subtitleTracks,
            videoDurationMs = activeVideoDurationMs
        )
        if (matched != null && !didUserManuallySelectSubtitle) {
            selectedSubtitleTrack = matched.first
            activeSubtitleCues = matched.second
            didMatchSubtitleWithDuration = true
        }
    }

    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    BackHandler {
        if (showSubtitlesModal) {
            showSubtitlesModal = false
        } else {
            onBack()
        }
    }

    val serverAttemptKey = remember(
        session?.tmdbId,
        session?.season,
        session?.episode,
        session?.activeServerIndex,
        session?.customUrl
    ) {
        Triple(
            session?.tmdbId,
            session?.season to session?.episode,
            session?.activeServerIndex to session?.customUrl
        )
    }
    var hasStreamAppeared by remember(serverAttemptKey) { mutableStateOf(false) }
    var autoTriedServerIndices by remember(
        session?.tmdbId,
        session?.season,
        session?.episode,
        session?.customUrl
    ) { mutableStateOf(emptySet<Int>()) }
    var allServersTimedOut by remember(
        session?.tmdbId,
        session?.season,
        session?.episode,
        session?.customUrl
    ) { mutableStateOf(false) }

    val handleManualSwitchServer: (Int) -> Unit = { serverIdx ->
        autoTriedServerIndices = setOf(serverIdx)
        allServersTimedOut = false
        onSwitchServer(serverIdx)
    }

    LaunchedEffect(serverAttemptKey, hasStreamAppeared, session?.servers?.size, session?.resolution) {
        val current = session ?: return@LaunchedEffect
        // If stream has appeared or resolution is already a DirectStream, do NOT switch servers while playing
        if (hasStreamAppeared || current.resolution is StreamResolution.DirectStream) return@LaunchedEffect
        delay(SERVER_LOAD_TIMEOUT_MS)
        if (hasStreamAppeared || current.resolution is StreamResolution.DirectStream) return@LaunchedEffect
        val updatedTried = autoTriedServerIndices + current.activeServerIndex
        autoTriedServerIndices = updatedTried
        val nextIdx = resolveNextServerIndex(
            activeIndex = current.activeServerIndex,
            serverCount = current.servers.size,
            triedIndices = updatedTried
        )
        if (nextIdx != null) {
            onSwitchServer(nextIdx)
        } else {
            allServersTimedOut = true
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (session == null || session.isResolving || session.resolution == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CinemaBlack)
            ) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(
                        color = CinemaRed,
                        modifier = Modifier.size(52.dp)
                    )
                    Text(
                        text = "جاري تجهيز البث لـ ${session?.title ?: "العمل"}...",
                        color = TextWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    session?.activeServer?.let { srv ->
                        Text(
                            text = srv.name,
                            color = CinemaGold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        } else {
            when (val resolution = session.resolution) {
                is StreamResolution.DirectStream -> {
                    NativeExoPlayerView(
                        session = session,
                        resolution = resolution,
                        autoPlayNext = autoPlayNext,
                        subtitleCues = activeSubtitleCues,
                        subtitleStyle = subtitleStyle,
                        onOpenSubtitles = { showSubtitlesModal = true },
                        onBack = onBack,
                        onSwitchServer = handleManualSwitchServer,
                        onFallbackToWeb = { onFallbackToWeb(resolution.streamUrl) },
                        onStreamReady = {
                            hasStreamAppeared = true
                            allServersTimedOut = false
                        },
                        onVideoDurationChanged = { dur ->
                            if (dur > 60_000L && kotlin.math.abs(dur - activeVideoDurationMs) > 5_000L) {
                                activeVideoDurationMs = dur
                            }
                        },
                        onNextEpisode = onNextEpisode,
                        onSaveProgress = onSaveProgress,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                is StreamResolution.WebEmbed -> {
                    WebEmbedPlayerView(
                        session = session,
                        resolution = resolution,
                        allServersTimedOut = allServersTimedOut,
                        onSwitchServer = handleManualSwitchServer,
                        onStreamIntercepted = onStreamIntercepted,
                        onStreamReady = {
                            hasStreamAppeared = true
                            allServersTimedOut = false
                        },
                        onSaveProgress = onSaveProgress,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    if (showSubtitlesModal && session != null && !session.isResolving && session.resolution != null) {
        OnlineSubtitlesModal(
            tracks = subtitleTracks,
            selectedTrack = selectedSubtitleTrack,
            isLoading = isLoadingSubtitles,
            statusMessage = subtitleStatusMessage,
            style = subtitleStyle,
            onSelectTrack = { selectAndLoadTrack(it) },
            onRefresh = { subtitleRefreshNonce++ },
            onStyleChange = { updateSubtitleStyle(it) },
            onDismiss = { showSubtitlesModal = false }
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun NativeExoPlayerView(
    session: PlayerSession,
    resolution: StreamResolution.DirectStream,
    autoPlayNext: Boolean,
    subtitleCues: List<SubtitleCue>,
    subtitleStyle: SubtitleStylePrefs,
    onOpenSubtitles: () -> Unit,
    onBack: () -> Unit,
    onSwitchServer: (Int) -> Unit,
    onFallbackToWeb: () -> Unit,
    onStreamReady: () -> Unit,
    onVideoDurationChanged: (Long) -> Unit,
    onNextEpisode: () -> Boolean,
    onSaveProgress: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val trackSelector = remember(resolution.streamUrl, resolution.headers) {
        DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .clearVideoSizeConstraints()
                .setPreferredAudioLanguages("ar", "en")
                .setPreferredTextLanguages("ar", "en")
                .setForceHighestSupportedBitrate(false)
                .build()
        }
    }

    var headerFallbackLevel by remember(resolution.streamUrl, resolution.headers) {
        mutableIntStateOf(0)
    }
    var retryResumePositionMs by remember(resolution.streamUrl, resolution.headers) {
        mutableLongStateOf(session.resumePositionMs)
    }

    val exoPlayer = remember(resolution.streamUrl, resolution.headers, headerFallbackLevel, trackSelector) {
        val baseCookie = resolution.headers.entries
            .firstOrNull { it.key.equals("Cookie", ignoreCase = true) }
            ?.value
            ?: runCatching { CookieManager.getInstance().getCookie(resolution.streamUrl) }.getOrNull()
        val baseReferer = resolution.headers.entries
            .firstOrNull { it.key.equals("Referer", ignoreCase = true) }
            ?.value
            ?: resolution.referer
        val baseOrigin = resolution.headers.entries
            .firstOrNull { it.key.equals("Origin", ignoreCase = true) }
            ?.value
        val baseUa = resolution.headers.entries
            .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
            ?.value
            ?: ServerStreamResolver.USER_AGENT

        val mergedHeaders = NativeStreamSniffer.buildRequestHeaders(
            stream = SniffedStream(
                streamUrl = resolution.streamUrl,
                referer = baseReferer,
                origin = baseOrigin,
                userAgent = baseUa,
                mimeType = resolution.mimeType,
                hasRealRequestHeaders = resolution.headers.isNotEmpty(),
                hasExplicitOrigin = baseOrigin != null
            ),
            headerFallbackLevel = headerFallbackLevel,
            cookieHeader = baseCookie,
            fallbackChromeUa = ServerStreamResolver.USER_AGENT
        )

        val dataSourceFactory = OkHttpDataSource.Factory(ServerStreamResolver.mediaHttpClient)
            .setUserAgent(mergedHeaders["User-Agent"] ?: ServerStreamResolver.USER_AGENT)
            .setDefaultRequestProperties(mergedHeaders)

        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                        /* minBufferMs = */ 30_000,
                        /* maxBufferMs = */ 120_000,
                        /* bufferForPlaybackMs = */ 2_500,
                        /* bufferForPlaybackAfterRebufferMs = */ 5_000
                    )
                    .setBackBuffer(
                        /* backBufferDurationMs = */ 30_000,
                        /* retainBackBufferFromKeyframe = */ true
                    )
                    .build()
            )
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(dataSourceFactory)
                    .setLoadErrorHandlingPolicy(
                        DefaultLoadErrorHandlingPolicy(6)
                    )
            )
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var showControls by remember { mutableStateOf(false) }
    var showServerMenu by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var availableQualities by remember(resolution.streamUrl) {
        mutableStateOf<List<VideoQualityOption>>(emptyList())
    }
    var selectedQualityId by remember(resolution.streamUrl) {
        mutableStateOf<String?>(null)
    }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    var showMiniSeekbar by remember { mutableStateOf(false) }
    var miniSeekbarJob by remember { mutableStateOf<Job?>(null) }
    var isArabicAudio by remember(resolution.streamUrl) { mutableStateOf(false) }
    var isEmbeddedSubtitleArabic by remember(resolution.streamUrl) { mutableStateOf(false) }
    var embeddedSubtitleText by remember(resolution.streamUrl) { mutableStateOf<String?>(null) }

    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    val qualityButtonFocusRequester = remember { FocusRequester() }
    val serversButtonFocusRequester = remember { FocusRequester() }
    val qualityMenuItemFocusRequester = remember { FocusRequester() }
    val serversMenuItemFocusRequester = remember { FocusRequester() }
    var consumedBackDownForMenu by remember { mutableStateOf(false) }
    var hideJob by remember { mutableStateOf<Job?>(null) }

    fun scheduleAutoHide() {
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(5000)
            if (!showServerMenu && !showQualityMenu) {
                showControls = false
            }
        }
    }

    fun triggerSeekFeedback(label: String) {
        seekFeedbackText = label
        scope.launch {
            delay(800)
            if (seekFeedbackText == label) seekFeedbackText = null
        }
    }

    fun triggerMiniSeekbar() {
        showMiniSeekbar = true
        miniSeekbarJob?.cancel()
        miniSeekbarJob = scope.launch {
            delay(800)
            showMiniSeekbar = false
        }
    }

    fun seekBy(deltaMs: Long) {
        val max = exoPlayer.duration.coerceAtLeast(0L)
        val target = if (max > 1_000L) {
            (exoPlayer.currentPosition + deltaMs).coerceIn(0L, max - 1_000L)
        } else {
            (exoPlayer.currentPosition + deltaMs).coerceAtLeast(0L)
        }
        exoPlayer.seekTo(target)
        currentPosMs = target
        triggerMiniSeekbar()
        if (showControls) scheduleAutoHide()
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
            triggerSeekFeedback("إيقاف مؤقت")
        } else {
            exoPlayer.play()
            triggerSeekFeedback("تشغيل")
        }
        if (showControls) scheduleAutoHide()
    }

    fun applyVideoQuality(option: VideoQualityOption?) {
        selectedQualityId = option?.id
        val builder = trackSelector.buildUponParameters()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        if (option == null) {
            builder.clearVideoSizeConstraints()
        } else {
            var matchedGroup: Tracks.Group? = null
            var matchedTrackIndex = -1
            var bestBitrate = -1
            for (group in exoPlayer.currentTracks.groups) {
                if (group.type != C.TRACK_TYPE_VIDEO) continue
                for (i in 0 until group.length) {
                    if (!group.isTrackSupported(i)) continue
                    val format = group.getTrackFormat(i)
                    if (format.height == option.height) {
                        val bitrate = format.bitrate.coerceAtLeast(0)
                        if (bitrate >= bestBitrate) {
                            bestBitrate = bitrate
                            matchedGroup = group
                            matchedTrackIndex = i
                        }
                    }
                }
            }
            if (matchedGroup != null && matchedTrackIndex >= 0) {
                builder.setOverrideForType(
                    TrackSelectionOverride(matchedGroup.mediaTrackGroup, listOf(matchedTrackIndex))
                )
            } else if (option.height > 0) {
                builder.setMaxVideoSize(Int.MAX_VALUE, option.height)
            }
        }
        trackSelector.parameters = builder.build()
        triggerSeekFeedback(if (option == null) "الجودة: تلقائي" else "الجودة: ${option.label}")
        showQualityMenu = false
        runCatching { qualityButtonFocusRequester.requestFocus() }
        scheduleAutoHide()
    }

    fun closeActiveSubMenu(): Boolean {
        return when {
            showQualityMenu -> {
                showQualityMenu = false
                runCatching { qualityButtonFocusRequester.requestFocus() }
                scheduleAutoHide()
                true
            }
            showServerMenu -> {
                showServerMenu = false
                runCatching { serversButtonFocusRequester.requestFocus() }
                scheduleAutoHide()
                true
            }
            else -> false
        }
    }

    BackHandler(enabled = showControls) {
        if (!closeActiveSubMenu()) {
            showControls = false
        }
    }

    LaunchedEffect(trackSelector, isArabicAudio, subtitleStyle.enabled) {
        val shouldDisableText = isArabicAudio || !subtitleStyle.enabled
        val builder = trackSelector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, shouldDisableText)
        if (!shouldDisableText) {
            builder.setPreferredTextLanguages("ar", "en")
        }
        trackSelector.parameters = builder.build()
        if (shouldDisableText) {
            embeddedSubtitleText = null
        }
    }

    DisposableEffect(exoPlayer, trackSelector) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) {
                    onStreamReady()
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                var detectedArabicAudio = false
                var detectedArabicSub = false
                val detectedQualities = mutableMapOf<Int, VideoQualityOption>()
                for (group in tracks.groups) {
                    if (group.type == C.TRACK_TYPE_AUDIO) {
                        for (i in 0 until group.length) {
                            if (group.isTrackSelected(i)) {
                                val format = group.getTrackFormat(i)
                                if (isArabicTrackMetadata(format.language, format.label)) {
                                    detectedArabicAudio = true
                                }
                            }
                        }
                    } else if (group.type == C.TRACK_TYPE_TEXT) {
                        for (i in 0 until group.length) {
                            if (group.isTrackSelected(i)) {
                                val format = group.getTrackFormat(i)
                                if (isArabicTrackMetadata(format.language, format.label)) {
                                    detectedArabicSub = true
                                }
                            }
                        }
                    } else if (group.type == C.TRACK_TYPE_VIDEO) {
                        for (i in 0 until group.length) {
                            if (!group.isTrackSupported(i)) continue
                            val format = group.getTrackFormat(i)
                            val h = format.height
                            if (h <= 0) continue
                            val bitrate = format.bitrate.coerceAtLeast(0)
                            val existing = detectedQualities[h]
                            if (existing == null || bitrate > existing.bitrate) {
                                detectedQualities[h] = VideoQualityOption(
                                    id = "h_$h",
                                    label = formatVideoQualityLabel(h),
                                    height = h,
                                    bitrate = bitrate
                                )
                            }
                        }
                    }
                }
                availableQualities = detectedQualities.values.sortedByDescending { it.height }
                isArabicAudio = detectedArabicAudio
                isEmbeddedSubtitleArabic = detectedArabicSub
                if (detectedArabicAudio) {
                    embeddedSubtitleText = null
                    trackSelector.parameters = trackSelector.buildUponParameters()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                }
            }

            override fun onCues(cueGroup: CueGroup) {
                if (isArabicAudio) {
                    embeddedSubtitleText = null
                    return
                }
                embeddedSubtitleText = extractCueText(cueGroup)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    onStreamReady()
                }
                if (playbackState == Player.STATE_ENDED) {
                    onSaveProgress(
                        exoPlayer.duration.coerceAtLeast(0L),
                        exoPlayer.duration.coerceAtLeast(0L)
                    )
                    if (autoPlayNext && session.currentEpisodeIndex >= 0 &&
                        session.currentEpisodeIndex + 1 < session.episodes.size
                    ) {
                        onNextEpisode()
                    } else {
                        showControls = true
                    }
                }
            }

            override fun onRenderedFirstFrame() {
                onStreamReady()
            }

            override fun onPlayerError(error: PlaybackException) {
                val httpStatus = generateSequence(error.cause) { it.cause }
                    .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                    .firstOrNull()
                    ?.responseCode
                val isOngoingPlayback = exoPlayer.currentPosition > 5_000L || durationMs > 0L
                if (shouldRetryDirectStreamHeaders(
                        errorCode = error.errorCode,
                        httpStatusCode = httpStatus,
                        currentLevel = headerFallbackLevel,
                        maxLevel = NativeStreamSniffer.MAX_HEADER_FALLBACK_LEVEL
                    )
                ) {
                    retryResumePositionMs = exoPlayer.currentPosition.coerceAtLeast(retryResumePositionMs)
                    headerFallbackLevel++
                } else if (isOngoingPlayback && headerFallbackLevel < NativeStreamSniffer.MAX_HEADER_FALLBACK_LEVEL) {
                    retryResumePositionMs = exoPlayer.currentPosition.coerceAtLeast(retryResumePositionMs)
                    headerFallbackLevel++
                } else {
                    onFallbackToWeb()
                }
            }
        }
        exoPlayer.addListener(listener)

        val resolvedMime = resolution.mimeType ?: NativeStreamSniffer.detectMimeType(resolution.streamUrl)
        val mediaItemBuilder = MediaItem.Builder()
            .setUri(resolution.streamUrl)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(session.title)
                    .setSubtitle(session.subtitle)
                    .build()
            )
        if (!resolvedMime.isNullOrBlank()) {
            mediaItemBuilder.setMimeType(resolvedMime)
        }

        exoPlayer.setMediaItem(mediaItemBuilder.build())
        val initialSeekMs = retryResumePositionMs.coerceAtLeast(session.resumePositionMs)
        if (initialSeekMs > 5_000L) {
            exoPlayer.seekTo(initialSeekMs)
        }
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true

        onDispose {
            hideJob?.cancel()
            onSaveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    if (exoPlayer.isPlaying) {
                        exoPlayer.pause()
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (exoPlayer.playbackState == Player.STATE_READY || exoPlayer.playbackState == Player.STATE_BUFFERING) {
                        exoPlayer.play()
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            if (durationMs > 60_000L) {
                onVideoDurationChanged(durationMs)
            }
            if (tick % 2 == 0 && exoPlayer.isPlaying && currentPosMs > 5_000L) {
                onSaveProgress(currentPosMs, durationMs)
            }
            tick++
            delay(250)
        }
    }

    LaunchedEffect(showControls) {
        if (showControls) {
            runCatching { playPauseFocusRequester.requestFocus() }
        } else {
            showQualityMenu = false
            showServerMenu = false
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(showQualityMenu) {
        if (showQualityMenu) {
            runCatching { qualityMenuItemFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(showServerMenu) {
        if (showServerMenu) {
            runCatching { serversMenuItemFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.key == Key.Back || event.key == Key.Escape) {
                    if (event.type == KeyEventType.KeyDown) {
                        if (closeActiveSubMenu()) {
                            consumedBackDownForMenu = true
                            return@onPreviewKeyEvent true
                        }
                    } else if (event.type == KeyEventType.KeyUp && consumedBackDownForMenu) {
                        consumedBackDownForMenu = false
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.MediaPlay -> {
                        exoPlayer.play()
                        triggerSeekFeedback("تشغيل")
                        if (showControls) scheduleAutoHide()
                        true
                    }
                    Key.MediaPause -> {
                        exoPlayer.pause()
                        triggerSeekFeedback("إيقاف مؤقت")
                        if (showControls) scheduleAutoHide()
                        true
                    }
                    Key.MediaPlayPause -> {
                        togglePlayPause()
                        true
                    }
                    Key.MediaRewind -> {
                        seekBy(-10_000L)
                        true
                    }
                    Key.MediaFastForward -> {
                        seekBy(10_000L)
                        true
                    }
                    Key.MediaNext, Key.ChannelUp -> onNextEpisode()
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                        if (!showControls) {
                            togglePlayPause()
                            true
                        } else {
                            scheduleAutoHide()
                            false
                        }
                    }
                    Key.DirectionLeft -> {
                        if (!showControls) {
                            seekBy(-10_000L)
                            true
                        } else {
                            scheduleAutoHide()
                            false
                        }
                    }
                    Key.DirectionRight -> {
                        if (!showControls) {
                            seekBy(10_000L)
                            true
                        } else {
                            scheduleAutoHide()
                            false
                        }
                    }
                    Key.DirectionUp, Key.DirectionDown, Key.Menu -> {
                        if (!showControls) {
                            showControls = true
                            scheduleAutoHide()
                            true
                        } else {
                            scheduleAutoHide()
                            false
                        }
                    }
                    else -> false
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    setBackgroundColor(android.graphics.Color.BLACK)
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        pointerIcon = PointerIcon.getSystemIcon(ctx, PointerIcon.TYPE_NULL)
                    }
                    setOnHoverListener { _, _ -> true }
                    isFocusable = false
                    isFocusableInTouchMode = false
                    descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    this.resizeMode = resizeMode
                    // Hide default ExoPlayer SubtitleView so embedded cues render via SubtitleOverlayView
                    subtitleView?.visibility = View.GONE
                }
            },
            update = { view ->
                view.keepScreenOn = true
                if (view.resizeMode != resizeMode) {
                    view.resizeMode = resizeMode
                }
                if (view.subtitleView?.visibility != View.GONE) {
                    view.subtitleView?.visibility = View.GONE
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("exo_player_view")
        )

        if (isBuffering) {
            CircularProgressIndicator(
                color = CinemaRed,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(52.dp)
            )
        }

        val activeOnlineCue = if (subtitleStyle.enabled && !isArabicAudio) {
            OnlineSubtitleService.findActiveCue(subtitleCues, currentPosMs, subtitleStyle.offsetMs)
        } else null
        val unifiedSubtitleText = when {
            isArabicAudio || !subtitleStyle.enabled -> null
            isEmbeddedSubtitleArabic -> embeddedSubtitleText?.takeIf { it.isNotBlank() }
            activeOnlineCue != null -> activeOnlineCue.text
            else -> embeddedSubtitleText?.takeIf { it.isNotBlank() }
        }
        SubtitleOverlayView(
            text = unifiedSubtitleText,
            style = subtitleStyle,
            controlsVisible = showControls,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        AnimatedVisibility(
            visible = seekFeedbackText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 20.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(CinemaBlack.copy(alpha = 0.78f))
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text(
                    text = seekFeedbackText.orEmpty(),
                    color = CinemaGold,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        val sharedProgressFraction = if (durationMs > 0L) {
            (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f

        AnimatedVisibility(
            visible = !showControls && showMiniSeekbar,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CinemaBlack.copy(alpha = 0.72f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = formatDuration(currentPosMs),
                        color = TextWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .height(20.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        val thumbSize = 14.dp
                        val thumbPx = with(density) { thumbSize.toPx() }
                        val thumbOffsetX = computeSeekbarThumbOffsetPx(
                            progress = sharedProgressFraction,
                            trackWidthPx = constraints.maxWidth.toFloat(),
                            thumbSizePx = thumbPx
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(CinemaSurfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(sharedProgressFraction)
                                    .fillMaxHeight()
                                    .background(CinemaRed)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(thumbOffsetX, 0) }
                                .size(thumbSize)
                                .clip(CircleShape)
                                .background(CinemaGold)
                                .border(2.dp, CinemaRed, CircleShape)
                        )
                    }
                    Text(
                        text = formatDuration(durationMs),
                        color = TextGray,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                CinemaBlack.copy(alpha = 0.88f),
                                Color.Transparent,
                                CinemaBlack.copy(alpha = 0.94f)
                            )
                        )
                    )
                    .padding(24.dp)
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        var isZoomFocused by remember { mutableStateOf(false) }
                        val zoomDescription = when (resizeMode) {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT -> "تغيير مقاس العرض: مناسب"
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "تغيير مقاس العرض: ملء الشاشة"
                            else -> "تغيير مقاس العرض: أصل الفيديو"
                        }
                        Surface(
                            onClick = {
                                resizeMode = when (resizeMode) {
                                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                }
                                scheduleAutoHide()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isZoomFocused) CinemaGold else CinemaSurface.copy(alpha = 0.9f),
                            contentColor = if (isZoomFocused) CinemaBlack else TextWhite,
                            border = BorderStroke(
                                width = if (isZoomFocused) 2.dp else 1.dp,
                                color = if (isZoomFocused) FocusBorderGlow else CinemaCardBorder
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .onFocusChanged { isZoomFocused = it.isFocused }
                                .testTag("player_zoom_button")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = Icons.Filled.AspectRatio,
                                    contentDescription = zoomDescription,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = session.title,
                                color = TextWhite,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = listOfNotNull(
                                    session.subtitle.takeIf { it.isNotBlank() },
                                    resolution.serverName
                                ).joinToString(" • "),
                                color = CinemaGold,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val activeQualityLabel = availableQualities
                            .firstOrNull { it.id == selectedQualityId }?.label ?: "تلقائي"
                        PlayerPillButton(
                            text = activeQualityLabel,
                            icon = Icons.Filled.HighQuality,
                            onClick = {
                                showServerMenu = false
                                showQualityMenu = !showQualityMenu
                                scheduleAutoHide()
                            },
                            modifier = Modifier
                                .focusRequester(qualityButtonFocusRequester)
                                .testTag("player_quality_button")
                        )
                        PlayerPillButton(
                            text = "الترجمة",
                            icon = Icons.Filled.Subtitles,
                            onClick = {
                                showControls = false
                                onOpenSubtitles()
                            },
                            modifier = Modifier.testTag("player_subtitles_button")
                        )
                        if (session.servers.isNotEmpty()) {
                            PlayerPillButton(
                                text = "السيرفرات",
                                icon = Icons.Filled.Dns,
                                onClick = {
                                    showQualityMenu = false
                                    showServerMenu = !showServerMenu
                                    scheduleAutoHide()
                                },
                                modifier = Modifier
                                    .focusRequester(serversButtonFocusRequester)
                                    .testTag("player_servers_button")
                            )
                        }
                    }
                }

                // Vertical Quality Picker Overlay
                if (showQualityMenu) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 64.dp)
                            .width(220.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(CinemaDark.copy(alpha = 0.45f))
                            .border(1.dp, CinemaCardBorder.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "جودة العرض",
                            color = TextWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            ServerChip(
                                text = "تلقائي (Auto)",
                                active = selectedQualityId == null,
                                onClick = { applyVideoQuality(null) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (selectedQualityId == null) {
                                            Modifier.focusRequester(qualityMenuItemFocusRequester)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .testTag("player_quality_option_auto")
                            )
                            availableQualities.forEach { quality ->
                                ServerChip(
                                    text = quality.label,
                                    active = quality.id == selectedQualityId,
                                    onClick = { applyVideoQuality(quality) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (quality.id == selectedQualityId) {
                                                Modifier.focusRequester(qualityMenuItemFocusRequester)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .testTag("player_quality_option_${quality.height}p")
                                )
                            }
                        }
                    }
                }

                // Vertical Server Picker Overlay
                if (showServerMenu && session.servers.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 64.dp)
                            .width(240.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(CinemaDark.copy(alpha = 0.45f))
                            .border(1.dp, CinemaCardBorder.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "تغيير السيرفر",
                            color = TextWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            val focusServerIdx = session.activeServerIndex
                                .takeIf { it in session.servers.indices } ?: 0
                            session.servers.forEachIndexed { idx, srv ->
                                ServerChip(
                                    text = srv.name,
                                    active = idx == session.activeServerIndex,
                                    onClick = {
                                        showServerMenu = false
                                        onSwitchServer(idx)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (idx == focusServerIdx) {
                                                Modifier.focusRequester(serversMenuItemFocusRequester)
                                            } else {
                                                Modifier
                                            }
                                        )
                                )
                            }
                        }
                    }
                }

                // Bottom Transport HUD: LTR seekbar on the left, controls anchored on the far right
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val progressFraction = if (durationMs > 0L) {
                        (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = formatDuration(currentPosMs),
                                color = TextWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )

                            TvRemoteSeekbar(
                                progress = progressFraction,
                                onSeekLeft = { seekBy(-10_000L) },
                                onSeekRight = { seekBy(10_000L) },
                                onTogglePlayPause = { togglePlayPause() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("player_seekbar")
                            )

                            Text(
                                text = formatDuration(durationMs),
                                color = TextGray,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )

                            if (session.currentEpisodeIndex >= 0 &&
                                session.currentEpisodeIndex + 1 < session.episodes.size
                            ) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    PlayerPillButton(
                                        text = "الحلقة التالية",
                                        icon = Icons.Filled.SkipNext,
                                        onClick = { onNextEpisode() },
                                        modifier = Modifier.testTag("player_next_episode_button")
                                    )
                                }
                            }

                            // Rewind, Play/Pause, Forward anchored at the far right of the seekbar line
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlayerIconButton(
                                    icon = Icons.Filled.FastRewind,
                                    contentDescription = "تراجع 10 ثوانٍ",
                                    onClick = { seekBy(-10_000L) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .focusProperties { up = qualityButtonFocusRequester }
                                        .testTag("player_rewind_button")
                                )
                                PlayerIconButton(
                                    icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                                    isPrimary = true,
                                    onClick = { togglePlayPause() },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .focusRequester(playPauseFocusRequester)
                                        .focusProperties { up = qualityButtonFocusRequester }
                                        .testTag("player_play_pause_button")
                                )
                                PlayerIconButton(
                                    icon = Icons.Filled.FastForward,
                                    contentDescription = "تقديم 10 ثوانٍ",
                                    onClick = { seekBy(10_000L) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .focusProperties { up = qualityButtonFocusRequester }
                                        .testTag("player_forward_button")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvRemoteSeekbar(
    progress: Float,
    onSeekLeft: () -> Unit,
    onSeekRight: () -> Unit,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val density = LocalDensity.current

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = modifier
                .height(48.dp)
                .onFocusChanged { isFocused = it.isFocused }
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionLeft, Key.MediaRewind -> {
                            onSeekLeft()
                            true
                        }
                        Key.DirectionRight, Key.MediaFastForward -> {
                            onSeekRight()
                            true
                        }
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                            onTogglePlayPause()
                            true
                        }
                        else -> false
                    }
                }
                .clickable { onTogglePlayPause() },
            contentAlignment = Alignment.CenterStart
        ) {
            val barHeight = if (isFocused) 10.dp else 6.dp
            val clamped = progress.coerceIn(0f, 1f)
            val thumbSize = if (isFocused) 20.dp else 16.dp
            val thumbPx = with(density) { thumbSize.toPx() }
            val thumbOffsetX = computeSeekbarThumbOffsetPx(
                progress = clamped,
                trackWidthPx = constraints.maxWidth.toFloat(),
                thumbSizePx = thumbPx
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .clip(RoundedCornerShape(6.dp))
                    .background(CinemaSurfaceVariant)
                    .then(
                        if (isFocused) {
                            Modifier.border(1.5.dp, FocusBorderGlow, RoundedCornerShape(6.dp))
                        } else {
                            Modifier
                        }
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(clamped)
                        .fillMaxHeight()
                        .background(if (isFocused) CinemaGold else CinemaRed)
                )
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset(thumbOffsetX, 0) }
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(if (isFocused) TextWhite else CinemaGold)
                    .border(2.dp, CinemaRed, CircleShape)
            )
        }
    }
}

@Composable
private fun PlayerIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false
) {
    var isFocused by remember { mutableStateOf(false) }
    val size = if (isPrimary) 62.dp else 50.dp
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = when {
            isFocused -> TextWhite
            isPrimary -> CinemaRed
            else -> CinemaSurfaceVariant
        },
        contentColor = if (isFocused) CinemaBlack else TextWhite,
        border = BorderStroke(
            width = if (isFocused) 2.5.dp else 1.dp,
            color = if (isFocused) FocusBorderGlow else CinemaCardBorder
        ),
        modifier = modifier
            .size(size)
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(if (isPrimary) 30.dp else 24.dp)
            )
        }
    }
}

@Composable
private fun PlayerPillButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (isFocused) CinemaGold else CinemaSurface.copy(alpha = 0.9f),
        contentColor = if (isFocused) CinemaBlack else TextWhite,
        border = BorderStroke(
            width = if (isFocused) 2.dp else 1.dp,
            color = if (isFocused) FocusBorderGlow else CinemaCardBorder
        ),
        modifier = modifier
            .height(48.dp)
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text = text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun ServerChip(
    text: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = when {
            isFocused -> CinemaGold
            active -> CinemaRed.copy(alpha = 0.85f)
            else -> Color.Black.copy(alpha = 0.34f)
        },
        contentColor = if (isFocused) CinemaBlack else TextWhite,
        border = BorderStroke(
            width = if (isFocused) 2.dp else 1.dp,
            color = if (isFocused) FocusBorderGlow else Color.White.copy(alpha = 0.14f)
        ),
        modifier = modifier
            .height(48.dp)
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
        ) {
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebEmbedPlayerView(
    session: PlayerSession,
    resolution: StreamResolution.WebEmbed,
    allServersTimedOut: Boolean = false,
    onSwitchServer: (Int) -> Unit,
    onStreamIntercepted: (StreamResolution.DirectStream) -> Unit,
    onStreamReady: () -> Unit,
    onSaveProgress: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var showServers by remember { mutableStateOf(false) }
    var webCurrentPosMs by remember(resolution.embedUrl) { mutableLongStateOf(0L) }
    var isWebLoading by remember(resolution.embedUrl) { mutableStateOf(true) }
    var webErrorMessage by remember(resolution.embedUrl) { mutableStateOf<String?>(null) }
    var loadedEmbedUrl by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var didApplyInitialResume by remember(resolution.embedUrl, session.resumePositionMs) {
        mutableStateOf(false)
    }

    val currentResolution by rememberUpdatedState(resolution)
    val currentSession by rememberUpdatedState(session)
    val currentOnStreamIntercepted by rememberUpdatedState(onStreamIntercepted)
    val hasInterceptedStreamAtomic = remember { AtomicBoolean(false) }
    val pendingVidlyFallback = remember { AtomicReference<StreamResolution.DirectStream?>(null) }
    val vidlyFallbackWindowOpen = remember { AtomicBoolean(false) }

    LaunchedEffect(resolution.embedUrl, session.failedDirectUrls, session.failedDirectServerIds) {
        hasInterceptedStreamAtomic.set(false)
        pendingVidlyFallback.set(null)
        vidlyFallbackWindowOpen.set(false)
        delay(5_000L)
        vidlyFallbackWindowOpen.set(true)
        val fallback = pendingVidlyFallback.getAndSet(null)
        if (fallback != null && hasInterceptedStreamAtomic.compareAndSet(false, true)) {
            currentOnStreamIntercepted(fallback)
        }
    }

    LaunchedEffect(resolution.embedUrl) {
        delay(6_000L)
        isWebLoading = false
    }

    val rootFocusRequester = remember { FocusRequester() }

    fun tryDispatchCandidate(
        rawUrl: String,
        requestHeaders: Map<String, String>?,
        pageUrlOverride: String? = null,
        mimeTypeOverride: String? = null,
        postAction: (Runnable) -> Unit
    ) {
        val activeRes = currentResolution
        val activeSess = currentSession
        if (hasInterceptedStreamAtomic.get()) return
        if (activeRes.serverId.isNotBlank() && activeRes.serverId in activeSess.failedDirectServerIds) return
        val normalized = NativeStreamSniffer.normalizeStreamUrl(rawUrl)
        if (ServerStreamResolver.isBlockedAdUrl(normalized)) return

        val effectivePageUrl = pageUrlOverride?.takeIf { ServerStreamResolver.isSafeHttpUrl(it) }
            ?: activeRes.embedUrl
        val cookieHeader = runCatching {
            val cm = CookieManager.getInstance()
            val c1 = cm.getCookie(normalized)?.trim().orEmpty()
            val c2 = if (effectivePageUrl.isNotBlank()) cm.getCookie(effectivePageUrl)?.trim().orEmpty() else ""
            listOf(c1, c2)
                .flatMap { it.split(";") }
                .map { it.trim() }
                .filter { it.contains("=") }
                .distinct()
                .joinToString("; ")
                .ifBlank { null }
        }.getOrNull()

        val fallbackOpen = vidlyFallbackWindowOpen.get()
        val intercepted = ServerStreamResolver.buildInterceptedDirectResolution(
            rawUrl = normalized,
            requestHeaders = requestHeaders,
            cookieHeader = cookieHeader,
            pageUrl = effectivePageUrl,
            serverName = activeRes.serverName,
            serverId = activeRes.serverId,
            userAgent = ServerStreamResolver.USER_AGENT,
            failedDirectUrls = activeSess.failedDirectUrls,
            failedDirectServerIds = activeSess.failedDirectServerIds,
            allowFallbackForVidly = fallbackOpen,
            mimeTypeOverride = mimeTypeOverride,
            allowChunklistFallback = fallbackOpen
        )
        if (intercepted != null) {
            if (hasInterceptedStreamAtomic.compareAndSet(false, true)) {
                postAction(Runnable { currentOnStreamIntercepted(intercepted) })
            }
            return
        }

        if (!fallbackOpen) {
            val candidate = ServerStreamResolver.buildInterceptedDirectResolution(
                rawUrl = normalized,
                requestHeaders = requestHeaders,
                cookieHeader = cookieHeader,
                pageUrl = effectivePageUrl,
                serverName = activeRes.serverName,
                serverId = activeRes.serverId,
                userAgent = ServerStreamResolver.USER_AGENT,
                failedDirectUrls = activeSess.failedDirectUrls,
                failedDirectServerIds = activeSess.failedDirectServerIds,
                allowFallbackForVidly = true,
                mimeTypeOverride = mimeTypeOverride,
                allowChunklistFallback = true
            )
            if (candidate != null) {
                pendingVidlyFallback.updateAndGet { existing ->
                    if (existing == null ||
                        NativeStreamSniffer.streamQualityScore(candidate.streamUrl) >
                        NativeStreamSniffer.streamQualityScore(existing.streamUrl)
                    ) {
                        candidate
                    } else {
                        existing
                    }
                }
            }
        }
    }

    fun loadResolutionInWebView(webView: WebView, target: StreamResolution.WebEmbed) {
        webView.stopLoading()
        if (!ServerStreamResolver.isSafeHttpUrl(target.embedUrl)) return
        if (ServerStreamResolver.requiresIframeWrapper(target.serverId, target.embedUrl)) {
            val html = ServerStreamResolver.buildIframeWrapperHtml(target.embedUrl)
            if (html.isNotBlank()) {
                webView.loadDataWithBaseURL(
                    ServerStreamResolver.iframeWrapperBaseUrl(target.embedUrl),
                    html,
                    "text/html",
                    "UTF-8",
                    null
                )
                return
            }
        }
        webView.loadUrl(target.embedUrl)
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                onPause()
                loadUrl("about:blank")
                removeAllViews()
                destroy()
            }
            webViewRef = null
        }
    }

    val streamScanJs = remember {
        """
        (function() {
          function mimeFromContentType(ct) {
            if (!ct || typeof ct !== 'string') return '';
            var lower = ct.toLowerCase();
            if (lower.indexOf('mpegurl') !== -1) return 'application/x-mpegURL';
            if (lower.indexOf('dash+xml') !== -1) return 'application/dash+xml';
            if (lower.indexOf('video/mp4') !== -1) return 'video/mp4';
            if (lower.indexOf('video/webm') !== -1) return 'video/webm';
            if (lower.indexOf('video/x-matroska') !== -1) return 'video/x-matroska';
            return '';
          }
          function report(raw, pageUrl, mimeType) {
            try {
              if (!raw || typeof raw !== 'string') return;
              if (raw.indexOf('blob:') === 0 || raw.indexOf('data:') === 0) return;
              var abs = new URL(raw, pageUrl || window.location.href).href;
              if (window.CinemaStreamSniffer) {
                if (typeof window.CinemaStreamSniffer.onStreamUrlWithMime === 'function') {
                  window.CinemaStreamSniffer.onStreamUrlWithMime(abs, pageUrl || window.location.href, mimeType || '');
                } else if (typeof window.CinemaStreamSniffer.onStreamUrl === 'function') {
                  window.CinemaStreamSniffer.onStreamUrl(abs, pageUrl || window.location.href);
                }
              }
            } catch(e) {}
          }
          function hasMediaSignal(txt) {
            var l = txt.toLowerCase();
            return l.indexOf('.m3u8') !== -1 || l.indexOf('%2em3u8') !== -1 ||
              l.indexOf('.mpd') !== -1 || l.indexOf('.mp4') !== -1 || l.indexOf('%2emp4') !== -1 ||
              l.indexOf('/master.txt') !== -1 || l.indexOf('/hls.txt') !== -1 ||
              l.indexOf('/playlist.txt') !== -1 || l.indexOf('/index.txt') !== -1 ||
              l.indexOf('/manifest.txt') !== -1 || l.indexOf('/stream.txt') !== -1 ||
              l.indexOf('/video.txt') !== -1 || l.indexOf('/main.txt') !== -1 ||
              l.indexOf('/play.txt') !== -1 ||
              l.indexOf('/m3u8-proxy') !== -1 || l.indexOf('/hls-proxy') !== -1 ||
              l.indexOf('/m3u8_proxy') !== -1 || l.indexOf('/hls_proxy') !== -1 ||
              l.indexOf('/proxy/m3u8') !== -1 || l.indexOf('/proxy/hls') !== -1 ||
              l.indexOf('format=hls') !== -1 || l.indexOf('format=m3u8') !== -1 ||
              l.indexOf('type=hls') !== -1 || l.indexOf('type=m3u8') !== -1 ||
              l.indexOf('mime_type=video') !== -1 || l.indexOf('\\x2f') !== -1 ||
              l.indexOf('#extm3u') !== -1;
          }
          function reportText(txt, pageUrl, sourceUrl) {
            try {
              if (!txt || typeof txt !== 'string' || txt.length > 500000) return;
              var trimmed = txt.trimStart();
              if (sourceUrl && trimmed.indexOf('#EXTM3U') === 0) {
                report(sourceUrl, pageUrl, 'application/x-mpegURL');
                return;
              }
              if (!hasMediaSignal(txt)) return;
              if (window.CinemaStreamSniffer && typeof window.CinemaStreamSniffer.onResponseText === 'function') {
                window.CinemaStreamSniffer.onResponseText(txt, pageUrl || window.location.href);
              }
            } catch(e) {}
          }
          function installHooks(w) {
            try {
              if (!w || w.__cinemaSnifferHooked) return;
              w.__cinemaSnifferHooked = true;
              if (typeof w.fetch === 'function') {
                var origFetch = w.fetch;
                w.fetch = function() {
                  var arg0 = arguments[0];
                  var reqUrl = '';
                  try {
                    reqUrl = (typeof arg0 === 'string') ? arg0 : (arg0 && arg0.url ? arg0.url : '');
                    if (reqUrl) report(reqUrl, w.location.href, '');
                  } catch(e) {}
                  var p = origFetch.apply(this, arguments);
                  try {
                    p.then(function(resp) {
                      try {
                        var ct = (resp.headers && resp.headers.get('content-type')) || '';
                        var mime = mimeFromContentType(ct);
                        var finalUrl = resp.url || reqUrl;
                        if (finalUrl) report(finalUrl, w.location.href, mime);
                        var shouldRead = ct === '' || ct.indexOf('json') !== -1 || ct.indexOf('mpegurl') !== -1 || ct.indexOf('text') !== -1 || ct.indexOf('octet-stream') !== -1 || ct.indexOf('xml') !== -1 || ct.indexOf('dash') !== -1;
                        if (shouldRead) {
                          resp.clone().text().then(function(t) { reportText(t, w.location.href, finalUrl); }).catch(function(){});
                        }
                      } catch(e) {}
                    }).catch(function(){});
                  } catch(e) {}
                  return p;
                };
              }
              if (w.XMLHttpRequest && w.XMLHttpRequest.prototype) {
                var origOpen = w.XMLHttpRequest.prototype.open;
                w.XMLHttpRequest.prototype.open = function(method, url) {
                  var reqUrl = url ? String(url) : '';
                  try {
                    if (reqUrl) report(reqUrl, w.location.href, '');
                    this.addEventListener('load', function() {
                      try {
                        var ct = '';
                        try { ct = this.getResponseHeader('content-type') || ''; } catch(e) {}
                        var mime = mimeFromContentType(ct);
                        var finalUrl = this.responseURL || reqUrl;
                        if (finalUrl) report(finalUrl, w.location.href, mime);
                        if (!this.responseType || this.responseType === 'text') {
                          reportText(this.responseText, w.location.href, finalUrl);
                        } else if (this.responseType === 'json' && this.response) {
                          reportText(JSON.stringify(this.response), w.location.href, finalUrl);
                        }
                      } catch(e) {}
                    });
                  } catch(e) {}
                  return origOpen.apply(this, arguments);
                };
              }
            } catch(e) {}
          }
          function scanWin(w) {
            if (!w) return;
            installHooks(w);
            try {
              var entries = w.performance && w.performance.getEntriesByType ? w.performance.getEntriesByType('resource') : [];
              for (var i = 0; i < entries.length; i++) {
                if (entries[i] && entries[i].name) report(entries[i].name, w.location.href, '');
              }
            } catch(e) {}
            try {
              if (!w.__cinemaScriptsScanned) {
                w.__cinemaScriptsScanned = true;
                var scripts = w.document.querySelectorAll('script:not([src])');
                for (var sc = 0; sc < scripts.length; sc++) {
                  var scText = scripts[sc].textContent || '';
                  if (scText && scText.length < 300000 && hasMediaSignal(scText)) {
                    reportText(scText, w.location.href, '');
                  }
                }
              }
            } catch(e) {}
            try {
              var vids = w.document.querySelectorAll('video, source');
              for (var j = 0; j < vids.length; j++) {
                var typeAttr = vids[j].getAttribute ? (vids[j].getAttribute('type') || '') : '';
                var hintMime = mimeFromContentType(typeAttr);
                if (vids[j].currentSrc) report(vids[j].currentSrc, w.location.href, hintMime);
                if (vids[j].src) report(vids[j].src, w.location.href, hintMime);
                var dataSrc = vids[j].getAttribute ? vids[j].getAttribute('data-src') : '';
                if (dataSrc) report(dataSrc, w.location.href, hintMime);
              }
            } catch(e) {}
            try {
              if (w.hls && typeof w.hls.url === 'string') {
                report(w.hls.url, w.location.href, 'application/x-mpegURL');
              }
            } catch(e) {}
            try {
              if (w.videojs && typeof w.videojs.getAllPlayers === 'function') {
                var vplayers = w.videojs.getAllPlayers() || [];
                for (var vp = 0; vp < vplayers.length; vp++) {
                  var vsrc = (typeof vplayers[vp].currentSrc === 'function') ? vplayers[vp].currentSrc() : '';
                  var vtype = (typeof vplayers[vp].currentType === 'function') ? vplayers[vp].currentType() : '';
                  if (vsrc) report(vsrc, w.location.href, mimeFromContentType(vtype));
                }
              }
            } catch(e) {}
            try {
              if (typeof w.jwplayer === 'function') {
                var p = w.jwplayer();
                if (p && typeof p.getPlaylist === 'function') {
                  var pl = p.getPlaylist() || [];
                  for (var k = 0; k < pl.length; k++) {
                    if (pl[k].file) report(pl[k].file, w.location.href, '');
                    var srcs = pl[k].sources || [];
                    for (var s = 0; s < srcs.length; s++) {
                      if (srcs[s] && srcs[s].file) report(srcs[s].file, w.location.href, '');
                    }
                  }
                }
                if (p && typeof p.play === 'function') {
                  var st = (typeof p.getState === 'function') ? String(p.getState() || '').toLowerCase() : '';
                  if (st !== 'playing' && st !== 'buffering') { p.play(); }
                }
              }
            } catch(e) {}
            var activeVid = null;
            try {
              activeVid = w.document.querySelector('video');
              if (activeVid && activeVid.paused) {
                var pr = activeVid.play();
                if (pr && typeof pr.catch === 'function') { pr.catch(function(){}); }
              }
            } catch(e) {}
            try {
              if (!activeVid || activeVid.paused) {
                var playBtn = w.document.querySelector('.jw-icon-display, .vjs-big-play-button, .plyr__control--overlaid, .play-btn, button[aria-label*="Play" i], .btn-play, #play');
                if (playBtn) { playBtn.click(); }
              }
            } catch(e) {}
          }
          scanWin(window);
          try {
            var frames = document.querySelectorAll('iframe');
            for (var f = 0; f < frames.length; f++) {
              try {
                if (frames[f].contentWindow) scanWin(frames[f].contentWindow);
              } catch(e) {}
            }
          } catch(e) {}
        })();
        """.trimIndent()
    }

    LaunchedEffect(webViewRef, resolution.embedUrl) {
        while (true) {
            delay(1500)
            val wv = webViewRef ?: continue
            if (!hasInterceptedStreamAtomic.get()) {
                wv.evaluateJavascript(streamScanJs, null)
            }
            val resumeSec = if (!didApplyInitialResume && session.resumePositionMs > 5_000L) {
                session.resumePositionMs / 1000.0
            } else {
                0.0
            }
            wv.evaluateJavascript(
                """
                (function() {
                  function inspectWin(w) {
                    try {
                      if (typeof w.jwplayer === 'function') {
                        var p = w.jwplayer();
                        if (p && typeof p.setMute === 'function') {
                          p.setMute(true);
                        }
                        if (p && typeof p.getPosition === 'function') {
                          var pos = p.getPosition() || 0;
                          var dur = (typeof p.getDuration === 'function') ? (p.getDuration() || 0) : 0;
                          if ($resumeSec > 5 && dur > 5 && pos < 5) {
                            p.seek($resumeSec);
                            return 'SEEKED|' + Math.round($resumeSec * 1000) + '|' + Math.round(dur * 1000);
                          }
                          if (pos > 0.2) {
                            return Math.round(pos * 1000) + '|' + Math.round(dur * 1000);
                          }
                        }
                      }
                    } catch(e) {}
                    try {
                      var v = w.document.querySelector('video');
                      if (v) {
                        v.muted = true;
                        if (!isNaN(v.currentTime)) {
                          var vDur = (v.duration && isFinite(v.duration)) ? v.duration : 0;
                          if ($resumeSec > 5 && vDur > 5 && v.currentTime < 5) {
                            v.currentTime = $resumeSec;
                            return 'SEEKED|' + Math.round($resumeSec * 1000) + '|' + Math.round(vDur * 1000);
                          }
                          if (v.currentTime > 0.2) {
                            return Math.round(v.currentTime * 1000) + '|' + Math.round(vDur * 1000);
                          }
                        }
                      }
                    } catch(e) {}
                    return '';
                  }
                  var res = inspectWin(window);
                  if (res) return res;
                  try {
                    var frames = document.querySelectorAll('iframe');
                    for (var i = 0; i < frames.length; i++) {
                      try {
                        if (frames[i].contentWindow) {
                          res = inspectWin(frames[i].contentWindow);
                          if (res) return res;
                        }
                      } catch(e) {}
                    }
                  } catch(e) {}
                  return '';
                })();
                """.trimIndent()
            ) { raw ->
                val cleaned = raw?.trim()?.trim('"').orEmpty()
                if (cleaned.startsWith("SEEKED|")) {
                    didApplyInitialResume = true
                    val parts = cleaned.removePrefix("SEEKED|").split("|")
                    val pos = parts.getOrNull(0)?.toLongOrNull() ?: 0L
                    if (pos > 0L) webCurrentPosMs = pos
                } else if (cleaned.contains("|")) {
                    val parts = cleaned.split("|")
                    val pos = parts.getOrNull(0)?.toLongOrNull() ?: 0L
                    if (pos > 0L) webCurrentPosMs = pos
                }
            }
        }
    }

    BackHandler(enabled = showServers) {
        showServers = false
    }

    LaunchedEffect(Unit) {
        runCatching { rootFocusRequester.requestFocus() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
    ) {
        AndroidView(
            factory = { ctx ->
                val darkPosterBitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(android.graphics.Color.BLACK)
                }
                val darkAndNoCursorCssJs = """
                    (function() {
                      try {
                        var styleId = 'cinematv_dark_nocursor';
                        if (!document.getElementById(styleId)) {
                          var st = document.createElement('style');
                          st.id = styleId;
                          st.textContent = 'html, body { background: #000000 !important; background-color: #000000 !important; margin: 0 !important; padding: 0 !important; width: 100% !important; height: 100% !important; } iframe, video { max-width: 100% !important; } *, video, iframe { cursor: none !important; -webkit-tap-highlight-color: transparent !important; outline: none !important; }';
                          (document.head || document.documentElement).appendChild(st);
                        }
                        if (document.documentElement) document.documentElement.style.backgroundColor = '#000000';
                        if (document.body) document.body.style.backgroundColor = '#000000';
                      } catch(e) {}
                    })();
                """.trimIndent()

                WebView(ctx).apply {
                    keepScreenOn = true
                    setBackgroundColor(android.graphics.Color.BLACK)
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    overScrollMode = View.OVER_SCROLL_NEVER
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        pointerIcon = PointerIcon.getSystemIcon(ctx, PointerIcon.TYPE_NULL)
                    }
                    isFocusable = false
                    isFocusableInTouchMode = false

                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.allowContentAccess = true
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    settings.builtInZoomControls = false
                    settings.displayZoomControls = false
                    settings.javaScriptCanOpenWindowsAutomatically = false
                    settings.setSupportMultipleWindows(false)
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.userAgentString = ServerStreamResolver.USER_AGENT
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    onResume()
                    resumeTimers()

                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onStreamUrl(url: String?, pageUrl: String?) {
                                onStreamUrlWithMime(url, pageUrl, null)
                            }

                            @JavascriptInterface
                            fun onStreamUrlWithMime(url: String?, pageUrl: String?, mimeType: String?) {
                                if (url.isNullOrBlank()) return
                                val originHeaders = pageUrl?.takeIf { ServerStreamResolver.isSafeHttpUrl(it) }?.let { pg ->
                                    val ref = ServerStreamResolver.cleanRefererFor(pg)
                                    buildMap {
                                        put("Referer", ref)
                                        NativeStreamSniffer.extractOrigin(ref)?.let { put("Origin", it) }
                                    }
                                }
                                tryDispatchCandidate(
                                    rawUrl = url,
                                    requestHeaders = originHeaders,
                                    pageUrlOverride = pageUrl,
                                    mimeTypeOverride = mimeType?.takeIf { it.isNotBlank() },
                                    postAction = { action -> post(action) }
                                )
                            }

                            @JavascriptInterface
                            fun onResponseText(text: String?, pageUrl: String?) {
                                if (text.isNullOrBlank() || hasInterceptedStreamAtomic.get()) return
                                val base = pageUrl?.takeIf { ServerStreamResolver.isSafeHttpUrl(it) }
                                    ?: currentResolution.embedUrl
                                val urls = NativeStreamSniffer.extractMediaUrlsFromText(text, base)
                                for (foundUrl in urls) {
                                    if (hasInterceptedStreamAtomic.get()) break
                                    onStreamUrlWithMime(foundUrl, base, null)
                                }
                            }
                        },
                        "CinemaStreamSniffer"
                    )

                    webChromeClient = object : WebChromeClient() {
                        override fun getDefaultVideoPoster(): Bitmap = darkPosterBitmap
                        override fun onCreateWindow(
                            view: WebView?,
                            isDialog: Boolean,
                            isUserGesture: Boolean,
                            resultMsg: android.os.Message?
                        ): Boolean = false
                    }

                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(
                            view: WebView?,
                            url: String?,
                            favicon: Bitmap?
                        ) {
                            super.onPageStarted(view, url, favicon)
                            isWebLoading = true
                            view?.evaluateJavascript(darkAndNoCursorCssJs, null)
                            view?.evaluateJavascript(streamScanJs, null)
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val reqUrl = request?.url?.toString().orEmpty()
                            if (reqUrl.equals("about:blank", ignoreCase = true)) return false
                            if (!ServerStreamResolver.isSafeHttpUrl(reqUrl)) return true
                            if (ServerStreamResolver.isBlockedAdUrl(reqUrl)) return true
                            return false
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            super.onReceivedError(view, request, error)
                            if (request?.isForMainFrame == true) {
                                isWebLoading = false
                                webErrorMessage = "تعذّر تحميل السيرفر (${currentResolution.serverName})."
                            }
                        }

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val reqUrl = request?.url?.toString().orEmpty()
                            if (ServerStreamResolver.isBlockedAdUrl(reqUrl)) {
                                return WebResourceResponse(
                                    "text/plain",
                                    "utf-8",
                                    ByteArrayInputStream(ByteArray(0))
                                )
                            }
                            if (!hasInterceptedStreamAtomic.get() &&
                                NativeStreamSniffer.shouldSniffRequest(
                                    url = reqUrl,
                                    method = request?.method,
                                    requestHeaders = request?.requestHeaders
                                )
                            ) {
                                val reqReferer = request?.requestHeaders?.entries
                                    ?.firstOrNull { it.key.equals("Referer", ignoreCase = true) }
                                    ?.value
                                tryDispatchCandidate(
                                    rawUrl = reqUrl,
                                    requestHeaders = request?.requestHeaders,
                                    pageUrlOverride = reqReferer,
                                    postAction = { action -> post(action) }
                                )
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            view?.evaluateJavascript(darkAndNoCursorCssJs, null)
                            view?.evaluateJavascript(streamScanJs, null)
                            val enforceAutoJs = """
                                (function() {
                                  function applyInWin(w) {
                                    try {
                                      if (typeof w.jwplayer === 'function') {
                                        var p = w.jwplayer();
                                        if (p && typeof p.getQualityLevels === 'function') {
                                          var levels = p.getQualityLevels() || [];
                                          var autoIdx = 0;
                                          for (var i = 0; i < levels.length; i++) {
                                            var lbl = (levels[i].label || '').toLowerCase();
                                            if (lbl.indexOf('auto') !== -1 || lbl.indexOf('تلقائي') !== -1) {
                                              autoIdx = i;
                                              break;
                                            }
                                          }
                                          if (typeof p.setCurrentQuality === 'function') {
                                            p.setCurrentQuality(autoIdx);
                                          }
                                        }
                                        if (p && typeof p.setMute === 'function') {
                                          p.setMute(true);
                                        }
                                        if (p && typeof p.play === 'function') {
                                          var st = (typeof p.getState === 'function') ? String(p.getState() || '').toLowerCase() : '';
                                          if (st !== 'playing' && st !== 'buffering') { p.play(); }
                                        }
                                      }
                                    } catch(e) {}
                                    var v = null;
                                    try {
                                      v = w.document.querySelector('video');
                                      if (v) { v.muted = true; }
                                      if (v && v.paused) {
                                        var pr = v.play();
                                        if (pr && typeof pr.catch === 'function') { pr.catch(function(){}); }
                                      }
                                    } catch(e) {}
                                    try {
                                      if (!v || v.paused) {
                                        var playBtn = w.document.querySelector('.jw-icon-display, .vjs-big-play-button, .plyr__control--overlaid, .play-btn, button[aria-label*="Play" i]');
                                        if (playBtn) { playBtn.click(); }
                                      }
                                    } catch(e) {}
                                  }
                                  function applyAuto() {
                                    applyInWin(window);
                                    try {
                                      var frames = document.querySelectorAll('iframe');
                                      for (var i = 0; i < frames.length; i++) {
                                        try {
                                          if (frames[i].contentWindow) applyInWin(frames[i].contentWindow);
                                        } catch(e) {}
                                      }
                                    } catch(e) {}
                                  }
                                  applyAuto();
                                  setTimeout(applyAuto, 1000);
                                  setTimeout(applyAuto, 2500);
                                  setTimeout(applyAuto, 4500);
                                })();
                            """.trimIndent()
                            view?.evaluateJavascript(enforceAutoJs, null)
                            scope.launch {
                                delay(300)
                                isWebLoading = false
                            }
                        }
                    }

                    loadedEmbedUrl = resolution.embedUrl
                    loadResolutionInWebView(this, resolution)
                    webViewRef = this
                }
            },
            update = { webView ->
                webView.onResume()
                webView.resumeTimers()
                if (loadedEmbedUrl != resolution.embedUrl) {
                    loadedEmbedUrl = resolution.embedUrl
                    hasInterceptedStreamAtomic.set(false)
                    pendingVidlyFallback.set(null)
                    vidlyFallbackWindowOpen.set(false)
                    webErrorMessage = null
                    loadResolutionInWebView(webView, resolution)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = 0.001f,
                    scaleY = 0.001f,
                    alpha = 0.001f
                )
                .testTag("web_embed_sniffer")
        )

        // Always hide the server screen behind a pure black screen with the red loading circle matching the built-in player
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CircularProgressIndicator(
                    color = CinemaRed,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("web_embed_loading_spinner")
                )
                if (allServersTimedOut) {
                    Text(
                        text = "لم يستجب أي سيرفر، اختر سيرفراً آخر يدوياً",
                        color = TextWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (session.servers.size > 1 && !showServers) {
                        PlayerPillButton(
                            text = "فتح السيرفرات",
                            icon = Icons.Filled.Dns,
                            onClick = { showServers = true },
                            modifier = Modifier.testTag("web_embed_retry_servers_button")
                        )
                    }
                    if (showServers && session.servers.size > 1) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .width(240.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(CinemaDark.copy(alpha = 0.45f))
                                .border(1.dp, CinemaCardBorder.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                .padding(12.dp)
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            session.servers.forEachIndexed { idx, srv ->
                                ServerChip(
                                    text = srv.name,
                                    active = idx == session.activeServerIndex,
                                    onClick = {
                                        showServers = false
                                        onSwitchServer(idx)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

private val EMBEDDED_HTML_TAG_REGEX = Regex("""<[^>]+>""")
private val EMBEDDED_ASS_TAG_REGEX = Regex("""\{\\[^}]*\}""")

internal fun isArabicTrackMetadata(language: String?, label: String?): Boolean {
    val lang = language?.trim()?.lowercase().orEmpty()
    if (lang == "ar" || lang == "ara" || lang.startsWith("ar-") || lang.startsWith("ar_") || lang.contains("arabic")) {
        return true
    }
    val lbl = label?.trim()?.lowercase().orEmpty()
    if (lbl.contains("arabic") || lbl.contains("العربية") || lbl.contains("عربي") || lbl.contains("مدبلج")) {
        return true
    }
    return Regex("""(^|[^a-z])(ar|ara)([^a-z]|$)""").containsMatchIn(lbl)
}

private fun extractCueText(cueGroup: CueGroup): String? {
    val lines = cueGroup.cues.mapNotNull { cue ->
        cue.text?.toString()
            ?.replace("\\N", "\n")
            ?.replace("\\n", "\n")
            ?.replace(EMBEDDED_ASS_TAG_REGEX, "")
            ?.replace(EMBEDDED_HTML_TAG_REGEX, "")
            ?.replace("&amp;", "&")
            ?.replace("&lt;", "<")
            ?.replace("&gt;", ">")
            ?.replace("&quot;", "\"")
            ?.replace("&#39;", "'")
            ?.replace("&nbsp;", " ")
            ?.lines()
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.joinToString("\n")
            ?.takeIf { it.isNotBlank() }
    }
    return lines.takeIf { it.isNotEmpty() }?.joinToString("\n")
}

internal fun computeSeekbarThumbOffsetPx(
    progress: Float,
    trackWidthPx: Float,
    thumbSizePx: Float
): Int {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val safeTrackWidth = trackWidthPx.coerceAtLeast(0f)
    val safeThumbSize = thumbSizePx.coerceAtLeast(0f)
    val maxOffsetPx = (safeTrackWidth - safeThumbSize).roundToInt().coerceAtLeast(0)
    return (clampedProgress * maxOffsetPx).roundToInt().coerceIn(0, maxOffsetPx)
}

internal const val SERVER_LOAD_TIMEOUT_MS = 35_000L

internal fun resolveNextServerIndex(
    activeIndex: Int,
    serverCount: Int,
    triedIndices: Set<Int>
): Int? {
    if (serverCount <= 1) return null
    for (step in 1 until serverCount) {
        val candidate = (activeIndex + step) % serverCount
        if (candidate !in triedIndices) return candidate
    }
    return null
}

internal data class VideoQualityOption(
    val id: String,
    val label: String,
    val height: Int,
    val bitrate: Int
)

internal fun formatVideoQualityLabel(height: Int): String = when {
    height >= 2160 -> "4K (${height}p)"
    height >= 1440 -> "2K (${height}p)"
    else -> "${height}p"
}

internal fun shouldRetryDirectStreamHeaders(
    errorCode: Int,
    httpStatusCode: Int?,
    currentLevel: Int,
    maxLevel: Int
): Boolean {
    if (currentLevel >= maxLevel) return false
    if (httpStatusCode == 404 || httpStatusCode == 410) return false
    return when (errorCode) {
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> true
        else -> httpStatusCode != null
    }
}
