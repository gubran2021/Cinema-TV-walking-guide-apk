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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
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
import com.example.player.SmartAdaptiveAutoQualityEngine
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
        // Auto-load the first Arabic track (or top track) when subtitles are enabled
        if (subtitleStyle.enabled && selectedSubtitleTrack == null) {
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
                onSwitchServer = onSwitchServer,
                onFallbackToWeb = { onFallbackToWeb(resolution.streamUrl) },
                onNextEpisode = onNextEpisode,
                onSaveProgress = onSaveProgress,
                modifier = modifier
            )
        }

        is StreamResolution.WebEmbed -> {
            WebEmbedPlayerView(
                session = session,
                resolution = resolution,
                subtitleCues = activeSubtitleCues,
                subtitleStyle = subtitleStyle,
                onOpenSubtitles = { showSubtitlesModal = true },
                onBack = onBack,
                onSwitchServer = onSwitchServer,
                onStreamIntercepted = onStreamIntercepted,
                onNextEpisode = onNextEpisode,
                onSaveProgress = onSaveProgress,
                modifier = modifier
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

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalLayoutApi::class)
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
            if (!showServerMenu) {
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

    BackHandler(enabled = showControls) {
        if (showServerMenu) {
            showServerMenu = false
        } else {
            showControls = false
        }
    }

    DisposableEffect(exoPlayer, trackSelector) {
        val saaqe = SmartAdaptiveAutoQualityEngine(
            exoPlayer = exoPlayer,
            trackSelector = trackSelector,
            onQualityStateChanged = { saaqeStatusText = it }
        )
        saaqe.start()

        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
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
                onFallbackToWeb()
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
        var tick = 0
        while (true) {
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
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

        if (isBuffering) {
            CircularProgressIndicator(
                color = CinemaRed,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(52.dp)
            )
        }

        val activeNativeCue = if (subtitleStyle.enabled) {
            OnlineSubtitleService.findActiveCue(subtitleCues, currentPosMs, subtitleStyle.offsetMs)
        } else null
        SubtitleOverlayView(
            text = activeNativeCue?.text,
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
                            text = "وضع الويب",
                            icon = Icons.Filled.Language,
                            onClick = onFallbackToWeb,
                            modifier = Modifier.testTag("player_web_mode_button")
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
                            contentDescription = "تراجع 10 ثوانٍ",
                            onClick = { seekBy(-10_000L) },
                            modifier = Modifier.testTag("player_rewind_button")
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        PlayerIconButton(
                            icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                            isPrimary = true,
                            onClick = { togglePlayPause() },
                            modifier = Modifier
                                .focusRequester(playPauseFocusRequester)
                                .testTag("player_play_pause_button")
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        PlayerIconButton(
                            icon = Icons.Filled.FastForward,
                            contentDescription = "تقديم 10 ثوانٍ",
                            onClick = { seekBy(10_000L) },
                            modifier = Modifier.testTag("player_forward_button")
                        )
                        Spacer(modifier = Modifier.width(24.dp))
                        PlayerIconButton(
                            icon = Icons.Filled.AspectRatio,
                            contentDescription = "تبديل أبعاد الشاشة",
                            onClick = {
                                resizeMode = if (resizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT) {
                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                } else {
                                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                                }
                                scheduleAutoHide()
                            },
                            modifier = Modifier.testTag("player_aspect_button")
                        )
                        if (session.currentEpisodeIndex >= 0 &&
                            session.currentEpisodeIndex + 1 < session.episodes.size
                        ) {
                            Spacer(modifier = Modifier.width(14.dp))
                            PlayerPillButton(
                                text = "الحلقة التالية",
                                icon = Icons.Filled.SkipNext,
                                onClick = { onNextEpisode() },
                                modifier = Modifier.testTag("player_next_episode_button")
                            )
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
        val trackWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val thumbSize = if (isFocused) 20.dp else 14.dp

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
                .offset {
                    val x = (clamped * (trackWidthPx - 40f)).roundToInt().coerceAtLeast(0)
                    IntOffset(x, 0)
                }
                .size(thumbSize)
                .clip(CircleShape)
                .background(if (isFocused) TextWhite else CinemaGold)
                .border(2.dp, CinemaRed, CircleShape)
        )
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
            color = if (isFocused) FocusBorderGlow else Color.Transparent
        ),
        modifier = Modifier
            .height(48.dp)
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Text(text = text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebEmbedPlayerView(
    session: PlayerSession,
    resolution: StreamResolution.WebEmbed,
    subtitleCues: List<SubtitleCue>,
    subtitleStyle: SubtitleStylePrefs,
    onOpenSubtitles: () -> Unit,
    onBack: () -> Unit,
    onSwitchServer: (Int) -> Unit,
    onStreamIntercepted: (StreamResolution.DirectStream) -> Unit,
    onNextEpisode: () -> Boolean,
    onSaveProgress: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var showControls by remember { mutableStateOf(false) }
    var showServers by remember { mutableStateOf(false) }
    var webCurrentPosMs by remember(resolution.embedUrl) { mutableLongStateOf(0L) }
    var isWebLoading by remember(resolution.embedUrl) { mutableStateOf(true) }
    var webErrorMessage by remember(resolution.embedUrl) { mutableStateOf<String?>(null) }
    var hasInterceptedStream by remember(
        resolution.embedUrl,
        session.failedDirectUrls,
        session.failedDirectServerIds
    ) { mutableStateOf(false) }
    var loadedEmbedUrl by remember { mutableStateOf<String?>(null) }
    var isWebPlaying by remember { mutableStateOf(true) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var didApplyInitialResume by remember(resolution.embedUrl, session.resumePositionMs) {
        mutableStateOf(false)
    }

    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    var hideJob by remember { mutableStateOf<Job?>(null) }

    fun scheduleAutoHide() {
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(5000)
            if (!showServers) {
                showControls = false
            }
        }
    }

    fun triggerFeedback(label: String) {
        seekFeedbackText = label
        scope.launch {
            delay(800)
            if (seekFeedbackText == label) seekFeedbackText = null
        }
    }

    fun loadResolutionInWebView(webView: WebView, target: StreamResolution.WebEmbed) {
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
            hideJob?.cancel()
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

    val hasActiveWebSubtitles = subtitleStyle.enabled && subtitleCues.isNotEmpty()
    LaunchedEffect(webViewRef, resolution.embedUrl, session.resumePositionMs, hasActiveWebSubtitles) {
        var tick = 0
        while (true) {
            delay(if (hasActiveWebSubtitles) 500 else 3000)
            tick++
            val wv = webViewRef ?: continue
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
                      if (v && !isNaN(v.currentTime)) {
                        var vDur = (v.duration && isFinite(v.duration)) ? v.duration : 0;
                        if ($resumeSec > 5 && vDur > 5 && v.currentTime < 5) {
                          v.currentTime = $resumeSec;
                          return 'SEEKED|' + Math.round($resumeSec * 1000) + '|' + Math.round(vDur * 1000);
                        }
                        if (v.currentTime > 0.2) {
                          return Math.round(v.currentTime * 1000) + '|' + Math.round(vDur * 1000);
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
                    val dur = parts.getOrNull(1)?.toLongOrNull() ?: 0L
                    if (pos > 0L) webCurrentPosMs = pos
                    if (pos > 1_000L) onSaveProgress(pos, dur)
                } else if (cleaned.contains("|")) {
                    val parts = cleaned.split("|")
                    val pos = parts.getOrNull(0)?.toLongOrNull() ?: 0L
                    val dur = parts.getOrNull(1)?.toLongOrNull() ?: 0L
                    if (pos > 0L) webCurrentPosMs = pos
                    if (pos > 1_000L && (!hasActiveWebSubtitles || tick % 6 == 0)) {
                        onSaveProgress(pos, dur)
                    }
                }
            }
        }
    }

    fun jsTogglePlayPause() {
        val nextPlaying = !isWebPlaying
        isWebPlaying = nextPlaying
        triggerFeedback(if (nextPlaying) "تشغيل" else "إيقاف مؤقت")
        if (showControls) scheduleAutoHide()
        webViewRef?.evaluateJavascript(
            """
            (function() {
              function toggleInWin(w) {
                try {
                  if (typeof w.jwplayer === 'function') {
                    var p = w.jwplayer();
                    if (p && p.getState) {
                      if (p.getState() === 'playing') p.pause(); else p.play();
                      return true;
                    }
                  }
                } catch(e) {}
                try {
                  var v = w.document.querySelector('video');
                  if (v) {
                    if (v.paused) v.play(); else v.pause();
                    return true;
                  }
                } catch(e) {}
                return false;
              }
              if (toggleInWin(window)) return;
              try {
                var frames = document.querySelectorAll('iframe');
                for (var i = 0; i < frames.length; i++) {
                  try {
                    if (frames[i].contentWindow && toggleInWin(frames[i].contentWindow)) return;
                  } catch(e) {}
                }
              } catch(e) {}
              var btn = document.querySelector('.jw-icon-playback, .vjs-play-control, .plyr__control[data-plyr="play"], button[aria-label*="Play" i]');
              if (btn) btn.click();
            })();
            """.trimIndent(),
            null
        )
    }

    fun jsSeekBy(seconds: Int) {
        triggerFeedback(if (seconds >= 0) "+${seconds} ث" else "${seconds} ث")
        if (showControls) scheduleAutoHide()
        webViewRef?.evaluateJavascript(
            """
            (function() {
              function seekInWin(w) {
                try {
                  if (typeof w.jwplayer === 'function') {
                    var p = w.jwplayer();
                    if (p && typeof p.getPosition === 'function') {
                      var dur = (typeof p.getDuration === 'function') ? p.getDuration() : 0;
                      var pos = p.getPosition() + ($seconds);
                      var target = (dur && isFinite(dur) && dur > 1) ? Math.min(dur - 1, Math.max(0, pos)) : Math.max(0, pos);
                      p.seek(target);
                      return true;
                    }
                  }
                } catch(e) {}
                try {
                  var v = w.document.querySelector('video');
                  if (v && !isNaN(v.currentTime)) {
                    var vDur = (v.duration && isFinite(v.duration) && v.duration > 1) ? v.duration - 1 : Infinity;
                    v.currentTime = Math.min(vDur, Math.max(0, v.currentTime + ($seconds)));
                    return true;
                  }
                } catch(e) {}
                return false;
              }
              if (seekInWin(window)) return;
              try {
                var frames = document.querySelectorAll('iframe');
                for (var i = 0; i < frames.length; i++) {
                  try {
                    if (frames[i].contentWindow && seekInWin(frames[i].contentWindow)) return;
                  } catch(e) {}
                }
              } catch(e) {}
            })();
            """.trimIndent(),
            null
        )
    }

    BackHandler(enabled = showControls) {
        if (showServers) {
            showServers = false
        } else {
            showControls = false
        }
    }

    LaunchedEffect(resolution.embedUrl) {
        delay(6000)
        isWebLoading = false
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
                    Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                        jsTogglePlayPause()
                        true
                    }
                    Key.MediaRewind -> {
                        jsSeekBy(-10)
                        true
                    }
                    Key.MediaFastForward -> {
                        jsSeekBy(10)
                        true
                    }
                    Key.MediaNext, Key.ChannelUp -> onNextEpisode()
                    Key.DirectionLeft -> {
                        if (!showControls) {
                            jsSeekBy(-10)
                            true
                        } else {
                            scheduleAutoHide()
                            false
                        }
                    }
                    Key.DirectionRight -> {
                        if (!showControls) {
                            jsSeekBy(10)
                            true
                        } else {
                            scheduleAutoHide()
                            false
                        }
                    }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                        if (!showControls) {
                            jsTogglePlayPause()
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
                    setOnHoverListener { _, _ -> true }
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
                            isWebLoading = true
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
                                isWebLoading = false
                                webErrorMessage = "تعذّر تحميل السيرفر (${resolution.serverName})."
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
                                        if (p && typeof p.play === 'function') { p.play(); }
                                      }
                                    } catch(e) {}
                                    try {
                                      var v = w.document.querySelector('video');
                                      if (v && v.paused) {
                                        var pr = v.play();
                                        if (pr && typeof pr.catch === 'function') { pr.catch(function(){}); }
                                      }
                                    } catch(e) {}
                                    try {
                                      var playBtn = w.document.querySelector('.jw-icon-display, .vjs-big-play-button, .plyr__control--overlaid, .play-btn, button[aria-label*="Play" i]');
                                      if (playBtn) { playBtn.click(); }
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
                    isWebLoading = true
                    webErrorMessage = null
                    hasInterceptedStream = false
                    loadResolutionInWebView(webView, resolution)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("web_embed_player")
        )

        AnimatedVisibility(
            visible = isWebLoading,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = CinemaRed,
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        if (webErrorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CinemaBlack.copy(alpha = 0.94f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = webErrorMessage.orEmpty(),
                        color = TextWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PlayerPillButton(
                            text = "إعادة المحاولة",
                            icon = Icons.Filled.PlayArrow,
                            onClick = {
                                webErrorMessage = null
                                isWebLoading = true
                                hasInterceptedStream = false
                                webViewRef?.let { loadResolutionInWebView(it, resolution) }
                            },
                            modifier = Modifier.testTag("web_player_retry_button")
                        )
                        if (session.servers.size > 1) {
                            PlayerPillButton(
                                text = "تغيير السيرفر",
                                icon = Icons.Filled.Dns,
                                onClick = {
                                    showControls = true
                                    showServers = true
                                    scheduleAutoHide()
                                },
                                modifier = Modifier.testTag("web_player_error_servers_button")
                            )
                        }
                    }
                }
            }
        }

        val activeWebCue = if (subtitleStyle.enabled) {
            OnlineSubtitleService.findActiveCue(subtitleCues, webCurrentPosMs, subtitleStyle.offsetMs)
        } else null
        SubtitleOverlayView(
            text = activeWebCue?.text,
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

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(CinemaBlack.copy(alpha = 0.88f))
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            PlayerPillButton(
                                text = "رجوع",
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                onClick = onBack,
                                modifier = Modifier.testTag("web_player_back_button")
                            )
                            Column {
                                Text(
                                    text = session.title,
                                    color = TextWhite,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${resolution.serverName} • وضع الويب",
                                    color = CinemaGold,
                                    fontSize = 12.sp
                                )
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
                                modifier = Modifier.testTag("web_player_subtitles_button")
                            )
                            if (session.servers.size > 1) {
                                PlayerPillButton(
                                    text = "السيرفرات",
                                    icon = Icons.Filled.Dns,
                                    onClick = {
                                        showServers = !showServers
                                        scheduleAutoHide()
                                    },
                                    modifier = Modifier.testTag("web_player_servers_button")
                                )
                            }
                            if (session.currentEpisodeIndex >= 0 &&
                                session.currentEpisodeIndex + 1 < session.episodes.size
                            ) {
                                PlayerPillButton(
                                    text = "الحلقة التالية",
                                    icon = Icons.Filled.SkipNext,
                                    onClick = { onNextEpisode() },
                                    modifier = Modifier.testTag("web_player_next_button")
                                )
                            }
                        }
                    }

                    if (showServers) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .heightIn(max = 240.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            session.servers.forEachIndexed { idx, srv ->
                                ServerChip(
                                    text = srv.name,
                                    active = idx == session.activeServerIndex,
                                    onClick = {
                                        showServers = false
                                        onSwitchServer(idx)
                                    }
                                )
                            }
                        }
                    }
                }

                // Bottom Remote Transport Bar for Web Player
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, CinemaBlack.copy(alpha = 0.92f))
                            )
                        )
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerIconButton(
                        icon = Icons.Filled.FastRewind,
                        contentDescription = "تراجع 10 ثوانٍ",
                        onClick = { jsSeekBy(-10) },
                        modifier = Modifier.testTag("web_player_rewind_button")
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    PlayerIconButton(
                        icon = if (isWebPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isWebPlaying) "إيقاف مؤقت" else "تشغيل",
                        isPrimary = true,
                        onClick = { jsTogglePlayPause() },
                        modifier = Modifier
                            .focusRequester(playPauseFocusRequester)
                            .testTag("web_player_play_pause_button")
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    PlayerIconButton(
                        icon = Icons.Filled.FastForward,
                        contentDescription = "تقديم 10 ثوانٍ",
                        onClick = { jsSeekBy(10) },
                        modifier = Modifier.testTag("web_player_forward_button")
                    )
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
