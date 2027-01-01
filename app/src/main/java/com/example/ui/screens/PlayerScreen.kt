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
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.extractor.NativeStreamSniffer
import com.example.data.extractor.ServerStreamResolver
import com.example.data.model.PlayerSession
import com.example.data.model.StreamResolution
import com.example.player.SmartAdaptiveAutoQualityEngine
import com.example.player.VideoQualityOption
import com.example.ui.components.StreamQualityModal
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

    fun updateSubtitleStyle(next: SubtitleStylePrefs) {
        subtitleStyle = next
        SubtitleStyleStorage.save(context, next)
    }

    fun selectAndLoadTrack(track: OnlineSubtitleTrack?) {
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
        if (current.tmdbId <= 0) return@LaunchedEffect
        isLoadingSubtitles = true
        val imdbId = runCatching { resolver(current.tmdbId, current.isTv) }.getOrNull()
        if (imdbId.isNullOrBlank()) {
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
        if (fetched.isNotEmpty() && subtitleStyle.enabled && selectedSubtitleTrack == null) {
            val preferred = fetched.firstOrNull { it.isArabic } ?: fetched.first()
            selectedSubtitleTrack = preferred
            val cues = OnlineSubtitleService.downloadAndParse(preferred)
            if (selectedSubtitleTrack?.url == preferred.url) {
                activeSubtitleCues = cues
            }
        }
        isLoadingSubtitles = false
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

    if (session == null || session.isResolving || session.resolution == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(CinemaBlack)
        ) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CircularProgressIndicator(
                    color = CinemaGold,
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
            PlayerPillButton(
                text = "رجوع",
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(24.dp)
                    .testTag("player_loading_back_button")
            )
        }
        return
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (val resolution = session.resolution) {
            is StreamResolution.DirectStream -> {
                NativeExoPlayerView(
                    session = session,
                    resolution = resolution,
                    autoPlayNext = autoPlayNext,
                    subtitleCues = activeSubtitleCues,
                    subtitleStyle = subtitleStyle,
                    onSubtitleStyleChanged = { updateSubtitleStyle(it) },
                    onOpenSubtitles = { showSubtitlesModal = true },
                    onBack = onBack,
                    onSwitchServer = onSwitchServer,
                    onFallbackToWeb = { onFallbackToWeb(resolution.streamUrl) },
                    onNextEpisode = onNextEpisode,
                    onSaveProgress = onSaveProgress,
                    modifier = Modifier.fillMaxSize()
                )
            }

            is StreamResolution.WebEmbed -> {
                WebEmbedPlayerView(
                    session = session,
                    resolution = resolution,
                    onBack = onBack,
                    onSwitchServer = onSwitchServer,
                    onStreamIntercepted = onStreamIntercepted,
                    onNextEpisode = onNextEpisode,
                    onSaveProgress = onSaveProgress,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (showSubtitlesModal) {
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
}

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NativeExoPlayerView(
    session: PlayerSession,
    resolution: StreamResolution.DirectStream,
    autoPlayNext: Boolean,
    subtitleCues: List<SubtitleCue>,
    subtitleStyle: SubtitleStylePrefs,
    onSubtitleStyleChanged: (SubtitleStylePrefs) -> Unit,
    onOpenSubtitles: () -> Unit,
    onBack: () -> Unit,
    onSwitchServer: (Int) -> Unit,
    onFallbackToWeb: () -> Unit,
    onNextEpisode: () -> Boolean,
    onSaveProgress: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val trackSelector = remember(resolution.streamUrl) {
        DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .clearVideoSizeConstraints()
                .setPreferredAudioLanguages("ar", "en")
                .setPreferredTextLanguages("ar")
                .setSelectUndeterminedTextLanguage(true)
                .setForceHighestSupportedBitrate(false)
                .build()
        }
    }

    val exoPlayer = remember(resolution.streamUrl, resolution.headers) {
        val mergedHeaders = LinkedHashMap<String, String>(resolution.headers)
        if (mergedHeaders.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
            mergedHeaders["User-Agent"] = ServerStreamResolver.USER_AGENT
        }
        val cookie = runCatching {
            CookieManager.getInstance().getCookie(resolution.streamUrl)
        }.getOrNull()
        if (!cookie.isNullOrBlank() && mergedHeaders.keys.none { it.equals("Cookie", ignoreCase = true) }) {
            mergedHeaders["Cookie"] = cookie
        }

        val dataSourceFactory = OkHttpDataSource.Factory(ServerStreamResolver.httpClient)
            .setUserAgent(mergedHeaders["User-Agent"] ?: ServerStreamResolver.USER_AGENT)
            .setDefaultRequestProperties(mergedHeaders)

        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
    }

    var saaqeStatusText by remember { mutableStateOf("SAAQE™ Auto HD") }
    var selectedQuality by remember { mutableStateOf(VideoQualityOption.AUTO) }
    var showQualityModal by remember { mutableStateOf(false) }

    val saaqe = remember(exoPlayer, trackSelector) {
        SmartAdaptiveAutoQualityEngine(
            exoPlayer = exoPlayer,
            trackSelector = trackSelector,
            onQualityStateChanged = { saaqeStatusText = it }
        )
    }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var showControls by remember { mutableStateOf(false) }
    var showServerMenu by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }

    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    var hideJob by remember { mutableStateOf<Job?>(null) }

    fun scheduleAutoHide() {
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(5000)
            if (!showServerMenu && !showQualityModal) {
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

    fun seekBy(deltaMs: Long) {
        val max = exoPlayer.duration.coerceAtLeast(0L)
        val target = if (max > 1_000L) {
            (exoPlayer.currentPosition + deltaMs).coerceIn(0L, max - 1_000L)
        } else {
            (exoPlayer.currentPosition + deltaMs).coerceAtLeast(0L)
        }
        exoPlayer.seekTo(target)
        currentPosMs = target
        val secs = (deltaMs / 1000L).toInt()
        triggerSeekFeedback(if (secs >= 0) "+${secs} ث" else "${secs} ث")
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

    BackHandler(enabled = showControls || showQualityModal || showServerMenu) {
        if (showQualityModal) {
            showQualityModal = false
        } else if (showServerMenu) {
            showServerMenu = false
        } else {
            showControls = false
        }
    }

    DisposableEffect(saaqe) {
        saaqe.start()
        onDispose {
            saaqe.stop()
        }
    }

    DisposableEffect(exoPlayer, trackSelector) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                var isArabicAudio = false
                for (group in tracks.groups) {
                    if (group.type == androidx.media3.common.C.TRACK_TYPE_AUDIO) {
                        for (i in 0 until group.length) {
                            if (group.isTrackSelected(i)) {
                                val format = group.getTrackFormat(i)
                                val lang = format.language?.lowercase().orEmpty()
                                if (lang.startsWith("ar") || lang.contains("ara") || lang.contains("arabic")) {
                                    isArabicAudio = true
                                }
                            }
                        }
                    }
                }
                // If audio is Arabic, do NOT show subtitles ("وإذا كان الصوت عربي لاتظهر الترجمة")
                // If audio is NOT Arabic, enable subtitles ("إظاهر الترجمة والصوت المدمجة ويكون الصوت عربي واذا لم يجد العربي يكون انجليزي")
                onSubtitleStyleChanged(subtitleStyle.copy(enabled = !isArabicAudio))
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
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

            override fun onPlayerError(error: PlaybackException) {
                if (session.servers.size > 1) {
                    val nextIndex = (session.activeServerIndex + 1) % session.servers.size
                    onSwitchServer(nextIndex)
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
        if (session.resumePositionMs > 5_000L) {
            exoPlayer.seekTo(session.resumePositionMs)
        }
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true

        onDispose {
            saaqe.stop()
            hideJob?.cancel()
            onSaveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            if (exoPlayer.isPlaying && currentPosMs > 5_000L) {
                onSaveProgress(currentPosMs, durationMs)
            }
            delay(500)
        }
    }

    LaunchedEffect(showControls) {
        if (showControls) {
            runCatching { playPauseFocusRequester.requestFocus() }
        } else {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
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
                }
            },
            update = { view ->
                if (view.resizeMode != resizeMode) {
                    view.resizeMode = resizeMode
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("exo_player_view")
        )

        // Subtitle Overlay View
        val activeNativeCue = if (subtitleStyle.enabled) {
            OnlineSubtitleService.findActiveCue(subtitleCues, currentPosMs, subtitleStyle.offsetMs)
        } else null
        SubtitleOverlayView(
            text = activeNativeCue?.text,
            style = subtitleStyle,
            controlsVisible = showControls,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        if (isBuffering) {
            CircularProgressIndicator(
                color = CinemaRed,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(52.dp)
            )
        }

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
                        PlayerPillButton(
                            text = "رجوع",
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            onClick = onBack,
                            modifier = Modifier.testTag("player_back_button")
                        )
                        Column {
                            Text(
                                text = session.title,
                                color = TextWhite,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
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
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(CinemaRed.copy(alpha = 0.85f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = saaqeStatusText,
                                        color = TextWhite,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PlayerPillButton(
                            text = "الترجمة",
                            icon = Icons.Filled.Subtitles,
                            onClick = {
                                showControls = false
                                onOpenSubtitles()
                            },
                            modifier = Modifier.testTag("player_subtitles_button")
                        )
                        PlayerPillButton(
                            text = "الجودة: ${selectedQuality.shortBadge}",
                            icon = Icons.Filled.HighQuality,
                            onClick = {
                                showControls = false
                                showQualityModal = true
                            },
                            modifier = Modifier.testTag("player_quality_button")
                        )
                        if (session.servers.isNotEmpty()) {
                            PlayerPillButton(
                                text = "السيرفرات",
                                icon = Icons.Filled.Dns,
                                onClick = {
                                    showServerMenu = !showServerMenu
                                    scheduleAutoHide()
                                },
                                modifier = Modifier.testTag("player_servers_button")
                            )
                        }
                    }
                }

                // Server Picker Overlay
                if (showServerMenu && session.servers.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(CinemaDark)
                            .border(1.dp, CinemaCardBorder, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "تغيير السيرفر",
                            color = TextWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            session.servers.forEachIndexed { idx, srv ->
                                ServerChip(
                                    text = srv.name,
                                    active = idx == session.activeServerIndex,
                                    onClick = {
                                        showServerMenu = false
                                        onSwitchServer(idx)
                                    }
                                )
                            }
                        }
                    }
                }

                // Bottom Transport HUD
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val progressFraction = if (durationMs > 0L) {
                        (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDuration(currentPosMs),
                            color = TextWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "الأسهم يمين/يسار للتقديم والتأخير • OK تشغيل/إيقاف",
                            color = TextGray,
                            fontSize = 11.sp
                        )
                        Text(
                            text = formatDuration(durationMs),
                            color = TextGray,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    TvRemoteSeekbar(
                        progress = progressFraction,
                        onSeekLeft = { seekBy(-10_000L) },
                        onSeekRight = { seekBy(10_000L) },
                        onTogglePlayPause = { togglePlayPause() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("player_seekbar")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerIconButton(
                            icon = Icons.Filled.FastRewind,
                            contentDescription = "إرجاع 10 ثواني",
                            onClick = { seekBy(-10_000L) }
                        )
                        Spacer(modifier = Modifier.width(20.dp))
                        PlayerIconButton(
                            icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                            onClick = { togglePlayPause() },
                            isPrimary = true,
                            modifier = Modifier
                                .focusRequester(playPauseFocusRequester)
                                .testTag("player_play_pause_button")
                        )
                        Spacer(modifier = Modifier.width(20.dp))
                        PlayerIconButton(
                            icon = Icons.Filled.FastForward,
                            contentDescription = "تقديم 10 ثواني",
                            onClick = { seekBy(10_000L) }
                        )
                        if (session.currentEpisodeIndex >= 0 &&
                            session.currentEpisodeIndex + 1 < session.episodes.size
                        ) {
                            Spacer(modifier = Modifier.width(20.dp))
                            PlayerIconButton(
                                icon = Icons.Filled.SkipNext,
                                contentDescription = "الحلقة التالية",
                                onClick = { onNextEpisode() }
                            )
                        }
                    }
                }
            }
        }

        if (showQualityModal) {
            StreamQualityModal(
                currentOption = selectedQuality,
                onSelectQuality = { option ->
                    selectedQuality = option
                    saaqe.setQuality(option)
                    triggerSeekFeedback(option.shortBadge)
                },
                onDismiss = { showQualityModal = false }
            )
        }
    }
}

@Composable
private fun WebEmbedPlayerView(
    session: PlayerSession,
    resolution: StreamResolution.WebEmbed,
    onBack: () -> Unit,
    onSwitchServer: (Int) -> Unit,
    onStreamIntercepted: (StreamResolution.DirectStream) -> Unit,
    onNextEpisode: () -> Boolean,
    onSaveProgress: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var webErrorMessage by remember(resolution.embedUrl) { mutableStateOf<String?>(null) }
    var loadedEmbedUrl by remember(resolution.embedUrl) { mutableStateOf<String?>(null) }
    var hasInterceptedStream by remember(resolution.embedUrl) { mutableStateOf(false) }
    var secondsElapsed by remember(resolution.embedUrl) { mutableIntStateOf(0) }

    LaunchedEffect(resolution.embedUrl) {
        secondsElapsed = 0
        while (true) {
            delay(1000)
            secondsElapsed++
        }
    }

    fun loadResolutionInWebView(webView: WebView, target: StreamResolution.WebEmbed) {
        val headers = hashMapOf(
            "Referer" to target.referer,
            "User-Agent" to ServerStreamResolver.USER_AGENT
        )
        val cookie = runCatching {
            CookieManager.getInstance().getCookie(target.embedUrl)
        }.getOrNull()
        if (!cookie.isNullOrBlank()) {
            headers["Cookie"] = cookie
        }
        webView.loadUrl(target.embedUrl, headers)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Invisible Background Sniffer WebView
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
                          st.textContent = 'html, body { background: #000000 !important; margin: 0 !important; padding: 0 !important; width: 100% !important; height: 100% !important; } iframe, video { max-width: 100% !important; }';
                          (document.head || document.documentElement).appendChild(st);
                        }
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
                    isFocusable = false
                    isFocusableInTouchMode = false
                    descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS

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
                            view?.evaluateJavascript(darkAndNoCursorCssJs, null)
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val reqUrl = request?.url?.toString().orEmpty()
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
                                webErrorMessage = "تعذّر الاتصال بالسيرفر (${resolution.serverName})."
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
                            if (!hasInterceptedStream &&
                                resolution.serverId !in session.failedDirectServerIds &&
                                NativeStreamSniffer.shouldSniffRequest(
                                    url = reqUrl,
                                    method = request?.method,
                                    requestHeaders = request?.requestHeaders
                                )
                            ) {
                                val cookieHeader = runCatching {
                                    CookieManager.getInstance().getCookie(reqUrl)
                                }.getOrNull()
                                val intercepted = ServerStreamResolver.buildInterceptedDirectResolution(
                                    rawUrl = reqUrl,
                                    requestHeaders = request?.requestHeaders,
                                    cookieHeader = cookieHeader,
                                    pageUrl = resolution.embedUrl,
                                    serverName = resolution.serverName,
                                    serverId = resolution.serverId,
                                    userAgent = ServerStreamResolver.USER_AGENT,
                                    failedDirectUrls = session.failedDirectUrls,
                                    failedDirectServerIds = session.failedDirectServerIds
                                )
                                if (intercepted != null) {
                                    hasInterceptedStream = true
                                    post { onStreamIntercepted(intercepted) }
                                }
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            view?.evaluateJavascript(darkAndNoCursorCssJs, null)
                        }
                    }

                    loadedEmbedUrl = resolution.embedUrl
                    loadResolutionInWebView(this, resolution)
                }
            },
            update = { webView ->
                webView.onResume()
                webView.resumeTimers()
                if (loadedEmbedUrl != resolution.embedUrl) {
                    loadedEmbedUrl = resolution.embedUrl
                    webErrorMessage = null
                    hasInterceptedStream = false
                    loadResolutionInWebView(webView, resolution)
                }
            },
            modifier = Modifier
                .size(1.dp)
                .alpha(0.01f)
                .testTag("web_embed_sniffer")
        )

        // Native Cinema UI
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerPillButton(
                    text = "رجوع",
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    onClick = onBack,
                    modifier = Modifier.testTag("web_embed_back_button")
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(CinemaDark)
                        .border(1.dp, CinemaCardBorder, RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = resolution.serverName,
                        color = CinemaGold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Center Native Loading & Server Switcher
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.widthIn(max = 520.dp)
                ) {
                    CircularProgressIndicator(
                        color = CinemaRed,
                        strokeWidth = 4.dp,
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("web_embed_loading_spinner")
                    )

                    Text(
                        text = "جاري تحضير البث المباشر في المشغل المدمج...",
                        color = TextWhite,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "${session.title} • جاري تخطي الإعلانات وتحديد الجودة تلقائياً...",
                        color = TextGray,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )

                    if (secondsElapsed >= 6 || webErrorMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        if (webErrorMessage != null) {
                            Text(
                                text = webErrorMessage ?: "",
                                color = CinemaRed,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Text(
                                text = "استغرق السيرفر وقتاً طويلاً؟ يمكنك التبديل إلى سيرفر بديل:",
                                color = CinemaGold,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                        }

                        if (session.servers.size > 1) {
                            PlayerPillButton(
                                text = "الانتقال للسيرفر التالي",
                                icon = Icons.Filled.Refresh,
                                onClick = {
                                    val nextIdx = (session.activeServerIndex + 1) % session.servers.size
                                    onSwitchServer(nextIdx)
                                },
                                modifier = Modifier.testTag("switch_next_server_button")
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                session.servers.forEachIndexed { idx, srv ->
                                    ServerChip(
                                        text = srv.name,
                                        active = idx == session.activeServerIndex,
                                        onClick = { onSwitchServer(idx) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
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
        shape = RoundedCornerShape(24.dp),
        color = if (isFocused) CinemaGold else CinemaDark,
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
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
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
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = when {
            isFocused -> CinemaGold
            isPrimary -> CinemaRed
            else -> CinemaDark
        },
        contentColor = if (isFocused) CinemaBlack else TextWhite,
        border = BorderStroke(
            width = if (isFocused) 2.dp else 1.dp,
            color = if (isFocused) FocusBorderGlow else CinemaCardBorder
        ),
        modifier = modifier
            .size(if (isPrimary) 64.dp else 52.dp)
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(if (isPrimary) 32.dp else 24.dp)
            )
        }
    }
}

@Composable
private fun ServerChip(
    text: String,
    active: Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = when {
            isFocused -> CinemaGold
            active -> CinemaRed
            else -> CinemaSurfaceVariant
        },
        contentColor = if (isFocused) CinemaBlack else TextWhite,
        border = BorderStroke(
            width = if (isFocused) 2.dp else 1.dp,
            color = if (isFocused) FocusBorderGlow else CinemaCardBorder
        ),
        modifier = Modifier
            .height(48.dp)
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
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

    BoxWithConstraints(
        modifier = modifier
            .height(28.dp)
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
    }
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSecs = ms / 1000L
    val hours = totalSecs / 3600L
    val mins = (totalSecs % 3600L) / 60L
    val secs = totalSecs % 60L
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, mins, secs)
    } else {
        "%02d:%02d".format(mins, secs)
    }
}
