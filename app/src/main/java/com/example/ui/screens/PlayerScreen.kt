package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Build
import android.view.PointerIcon
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.extractor.NativeStreamSniffer
import com.example.data.extractor.SniffedStream
import com.example.data.model.StreamServer
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DEFAULT_PLAYER_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

private data class InterceptedStream(
    val streamUrl: String,
    val referer: String,
    val headers: Map<String, String>,
    val serverName: String
)

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    title: String,
    tmdbId: Int,
    isTv: Boolean,
    initialSeason: Int = 1,
    initialEpisode: Int = 1,
    customStreamUrl: String? = null,
    favoriteServerId: String? = null,
    initialServerId: String? = null,
    initialPositionMs: Long = 0L,
    onSaveProgress: (season: Int, episode: Int, positionMs: Long, durationMs: Long, serverId: String) -> Unit = { _, _, _, _, _ -> },
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val orderedServers = remember(favoriteServerId) {
        StreamServer.orderedWithFavorite(favoriteServerId)
    }

    var season by remember(initialSeason) { mutableIntStateOf(initialSeason) }
    var episode by remember(initialEpisode) { mutableIntStateOf(initialEpisode) }

    var activeServerIndex by remember(orderedServers, initialServerId) {
        val targetId = initialServerId?.takeIf { it.isNotBlank() }
        val idx = if (targetId != null) {
            orderedServers.indexOfFirst { it.id == targetId }.takeIf { it >= 0 } ?: 0
        } else {
            0
        }
        mutableIntStateOf(idx)
    }

    val currentServer = orderedServers.getOrElse(activeServerIndex) { StreamServer.DEFAULT_SERVER }
    val activeEmbedUrl = remember(customStreamUrl, currentServer, tmdbId, season, episode, isTv) {
        if (!customStreamUrl.isNullOrBlank()) {
            customStreamUrl
        } else {
            currentServer.getStreamUrl(
                tmdbId = tmdbId,
                season = season,
                episode = episode,
                isTv = isTv
            )
        }
    }

    val directCustomStream = remember(activeEmbedUrl, currentServer.name) {
        if (NativeStreamSniffer.isDirectMediaUrl(activeEmbedUrl)) {
            InterceptedStream(
                streamUrl = activeEmbedUrl,
                referer = activeEmbedUrl,
                headers = mapOf("User-Agent" to DEFAULT_PLAYER_USER_AGENT),
                serverName = currentServer.name
            )
        } else {
            null
        }
    }

    var interceptedStream by remember(activeEmbedUrl) { mutableStateOf(directCustomStream) }
    var forceWebMode by remember(activeEmbedUrl) { mutableStateOf(false) }
    var resumePositionMs by remember(tmdbId, season, episode) { mutableLongStateOf(initialPositionMs) }
    var reportedPositionMs by remember { mutableLongStateOf(initialPositionMs) }
    var reportedDurationMs by remember { mutableLongStateOf(0L) }
    var feedbackText by remember { mutableStateOf<String?>(null) }
    var feedbackJob by remember { mutableStateOf<Job?>(null) }

    fun showBanner(message: String) {
        feedbackText = message
        feedbackJob?.cancel()
        feedbackJob = scope.launch {
            delay(2_200L)
            if (feedbackText == message) feedbackText = null
        }
    }

    val activeDirectStream = if (!forceWebMode) interceptedStream else null
    val isUsingNativePlayer = activeDirectStream != null

    val subtitlesState = rememberPlayerSubtitlesState(
        context = context,
        tmdbId = tmdbId,
        isTv = isTv,
        season = season,
        episode = episode,
        movieTitle = title,
        initialPositionMs = resumePositionMs,
        currentPositionProvider = { reportedPositionMs },
        videoDurationMs = reportedDurationMs,
        streamUrlHint = activeDirectStream?.streamUrl ?: activeEmbedUrl,
        isUsingNativePlayer = isUsingNativePlayer,
        onBanner = { showBanner(it) }
    )

    val subtitleLabel = if (isTv) "الموسم $season • الحلقة $episode" else ""

    DisposableEffect(Unit) {
        val window = context.findHostActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            feedbackJob?.cancel()
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    fun switchServer(newIndex: Int) {
        if (newIndex !in orderedServers.indices) return
        resumePositionMs = reportedPositionMs.coerceAtLeast(resumePositionMs)
        activeServerIndex = newIndex
        interceptedStream = null
        forceWebMode = false
        subtitlesState.resetForStreamChange()
        showBanner("التبديل إلى ${orderedServers[newIndex].name}")
    }

    fun playNextEpisode(): Boolean {
        if (!isTv) return false
        episode += 1
        resumePositionMs = 0L
        reportedPositionMs = 0L
        reportedDurationMs = 0L
        interceptedStream = null
        forceWebMode = false
        showBanner("الحلقة $episode")
        return true
    }

    BackHandler {
        if (subtitlesState.showSubtitlePicker) {
            subtitlesState.showSubtitlePicker = false
        } else {
            onBack()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaBlack)
    ) {
        if (activeDirectStream != null) {
            NativeExoPlayerView(
                title = title,
                subtitle = subtitleLabel,
                stream = activeDirectStream,
                resumePositionMs = resumePositionMs,
                isTv = isTv,
                servers = orderedServers,
                activeServerIndex = activeServerIndex,
                subtitlesState = subtitlesState,
                feedbackText = feedbackText,
                onFeedback = { showBanner(it) },
                onPositionUpdated = { pos, dur ->
                    reportedPositionMs = pos
                    reportedDurationMs = dur
                },
                onBack = onBack,
                onSwitchServer = { switchServer(it) },
                onFallbackToWeb = {
                    resumePositionMs = reportedPositionMs.coerceAtLeast(resumePositionMs)
                    forceWebMode = true
                    subtitlesState.resetForStreamChange()
                    showBanner("الانتقال إلى وضع الويب")
                },
                onNextEpisode = { playNextEpisode() },
                onSaveProgress = { pos, dur ->
                    reportedPositionMs = pos
                    reportedDurationMs = dur
                    onSaveProgress(season, episode, pos, dur, currentServer.id)
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            WebEmbedPlayerView(
                title = title,
                subtitle = subtitleLabel,
                embedUrl = activeEmbedUrl,
                serverId = currentServer.id,
                serverName = currentServer.name,
                resumePositionMs = resumePositionMs,
                interceptDisabled = forceWebMode,
                isTv = isTv,
                servers = orderedServers,
                activeServerIndex = activeServerIndex,
                subtitlesState = subtitlesState,
                feedbackText = feedbackText,
                onFeedback = { showBanner(it) },
                onPositionUpdated = { pos, dur ->
                    reportedPositionMs = pos
                    reportedDurationMs = dur
                    subtitlesState.updateActiveCue(pos)
                },
                onBack = onBack,
                onSwitchServer = { switchServer(it) },
                onStreamIntercepted = { stream ->
                    if (!forceWebMode && interceptedStream == null) {
                        interceptedStream = stream
                    }
                },
                onNextEpisode = { playNextEpisode() },
                onSaveProgress = { pos, dur ->
                    reportedPositionMs = pos
                    reportedDurationMs = dur
                    onSaveProgress(season, episode, pos, dur, currentServer.id)
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        PlayerSubtitlePickerHost(
            state = subtitlesState,
            tmdbId = tmdbId,
            isTv = isTv,
            season = season,
            episode = episode,
            title = title,
            videoDurationMs = reportedDurationMs,
            streamUrlHint = activeDirectStream?.streamUrl ?: activeEmbedUrl
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun NativeExoPlayerView(
    title: String,
    subtitle: String,
    stream: InterceptedStream,
    resumePositionMs: Long,
    isTv: Boolean,
    servers: List<StreamServer>,
    activeServerIndex: Int,
    subtitlesState: PlayerSubtitlesState,
    feedbackText: String?,
    onFeedback: (String) -> Unit,
    onPositionUpdated: (Long, Long) -> Unit,
    onBack: () -> Unit,
    onSwitchServer: (Int) -> Unit,
    onFallbackToWeb: () -> Unit,
    onNextEpisode: () -> Boolean,
    onSaveProgress: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exoPlayer = remember(stream.streamUrl) {
        val headers = stream.headers.toMutableMap()
        val ua = headers["User-Agent"] ?: DEFAULT_PLAYER_USER_AGENT
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(ua)
            .setDefaultRequestProperties(headers)
            .setAllowCrossProtocolRedirects(true)

        val bandwidthMeter = DefaultBandwidthMeter.Builder(context)
            .setInitialBitrateEstimate(6_500_000L)
            .build()

        val adaptiveSelection = AdaptiveTrackSelection.Factory(
            /* minDurationForQualityIncreaseMs = */ 2_000,
            /* maxDurationForQualityDecreaseMs = */ 15_000,
            /* minDurationToRetainAfterDiscardMs = */ 8_000,
            /* bandwidthFraction = */ 0.85f
        )

        val trackSelector = DefaultTrackSelector(context, adaptiveSelection).apply {
            parameters = buildUponParameters()
                .clearVideoSizeConstraints()
                .setForceHighestSupportedBitrate(false)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .build()
        }

        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                ctx: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(ctx)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(subtitlesState.audioCaptureProcessor))
                    .build()
            }
        }.setEnableDecoderFallback(true)

        ExoPlayer.Builder(context, renderersFactory)
            .setBandwidthMeter(bandwidthMeter)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
    }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(resumePositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var showControls by remember { mutableStateOf(false) }
    var showServerMenu by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }

    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    var hideJob by remember { mutableStateOf<Job?>(null) }

    fun scheduleAutoHide() {
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(5_000L)
            if (!showServerMenu && !subtitlesState.showSubtitlePicker) {
                showControls = false
            }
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
        subtitlesState.audioCaptureProcessor.updatePlaybackAnchor(target, exoPlayer.isPlaying)
        subtitlesState.audioCaptureProcessor.clear()
        subtitlesState.updateActiveCue(target)
        val secs = (deltaMs / 1_000L).toInt()
        onFeedback(if (secs >= 0) "+${secs}s" else "${secs}s")
        if (showControls) scheduleAutoHide()
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
            onFeedback("إيقاف مؤقت")
        } else {
            exoPlayer.play()
            onFeedback("تشغيل")
        }
        if (showControls) scheduleAutoHide()
    }

    DisposableEffect(exoPlayer) {
        subtitlesState.onDisableExoTextTracks = {
            val selector = exoPlayer.trackSelector as? DefaultTrackSelector
            selector?.setParameters(
                selector.buildUponParameters()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            )
        }
        subtitlesState.onEnableExoTextTrack = { track ->
            val selector = exoPlayer.trackSelector as? DefaultTrackSelector
            if (selector != null) {
                var params = selector.buildUponParameters()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                if (track != null) {
                    val group = exoPlayer.currentTracks.groups.getOrNull(track.groupIndex)
                    if (group != null && group.type == C.TRACK_TYPE_TEXT) {
                        params = params.setOverrideForType(
                            TrackSelectionOverride(group.mediaTrackGroup, track.trackIndex)
                        )
                    }
                }
                selector.setParameters(params)
            }
        }

        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                subtitlesState.audioCaptureProcessor.updatePlaybackAnchor(
                    exoPlayer.currentPosition.coerceAtLeast(0L),
                    playing
                )
            }

            override fun onTracksChanged(tracks: Tracks) {
                subtitlesState.onTracksChanged(tracks)
            }

            override fun onCues(cueGroup: CueGroup) {
                subtitlesState.onCues(cueGroup, exoPlayer.currentPosition.coerceAtLeast(0L))
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_ENDED) {
                    val dur = exoPlayer.duration.coerceAtLeast(0L)
                    onSaveProgress(dur, dur)
                    if (!onNextEpisode()) {
                        showControls = true
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                onFallbackToWeb()
            }
        }
        exoPlayer.addListener(listener)

        val mediaItem = MediaItem.Builder()
            .setUri(stream.streamUrl)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .build()
            )
            .build()

        exoPlayer.setMediaItem(mediaItem)
        if (resumePositionMs > 5_000L) {
            exoPlayer.seekTo(resumePositionMs)
        }
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true

        onDispose {
            hideJob?.cancel()
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            onSaveProgress(pos, dur)
            subtitlesState.audioCaptureProcessor.captureEnabled = false
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer) {
        var lastSaveAtMs = 0L
        while (true) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            currentPosMs = pos
            durationMs = dur
            onPositionUpdated(pos, dur)
            subtitlesState.updateActiveCue(pos)
            if (subtitlesState.audioCaptureProcessor.captureEnabled) {
                subtitlesState.audioCaptureProcessor.updatePlaybackAnchor(pos, exoPlayer.isPlaying)
            }
            val now = System.currentTimeMillis()
            if (exoPlayer.isPlaying && pos > 5_000L && now - lastSaveAtMs >= 5_000L) {
                lastSaveAtMs = now
                onSaveProgress(pos, dur)
            }
            delay(if (exoPlayer.isPlaying) 200L else 500L)
        }
    }

    BackHandler(enabled = showControls) {
        if (showServerMenu) {
            showServerMenu = false
        } else {
            showControls = false
        }
    }

    LaunchedEffect(showControls) {
        if (showControls) {
            runCatching { playPauseFocusRequester.requestFocus() }
        } else {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    val displayedSubtitleText = subtitlesState.computeDisplayedText()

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
                        onFeedback("تشغيل")
                        if (showControls) scheduleAutoHide()
                        true
                    }
                    Key.MediaPause -> {
                        exoPlayer.pause()
                        onFeedback("إيقاف مؤقت")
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
                    subtitleView?.visibility = View.GONE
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

        // Tap surface when controls are hidden to toggle HUD on touch devices
        if (!showControls) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        showControls = true
                        scheduleAutoHide()
                    }
                    .testTag("player_touch_overlay")
            )
        }

        if (isBuffering) {
            CircularProgressIndicator(
                color = CinemaRed,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(52.dp)
            )
        }

        ArabicSubtitleOverlay(
            text = displayedSubtitleText,
            visible = subtitlesState.subtitlesEnabled,
            showControls = showControls,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        SubtitleLoadingChip(
            subtitleState = subtitlesState.subtitleState,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 24.dp, top = if (showControls) 90.dp else 24.dp)
        )

        AnimatedVisibility(
            visible = feedbackText != null,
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
                    text = feedbackText.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = CinemaGold,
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
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        PlayerActionButton(
                            text = "رجوع",
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            onClick = onBack,
                            modifier = Modifier.testTag("player_back_button")
                        )
                        Column {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                color = TextWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = buildString {
                                    if (subtitle.isNotBlank()) {
                                        append(subtitle)
                                        append(" • ")
                                    }
                                    append(stream.serverName)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = CinemaGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlayerActionButton(
                            text = if (subtitlesState.isAiSyncing || subtitlesState.pendingSmartSync) {
                                "جاري المطابقة"
                            } else {
                                "ترجمة ذكية"
                            },
                            icon = Icons.Filled.AutoAwesome,
                            isActive = subtitlesState.isSmartSyncActive ||
                                subtitlesState.userForcedAiTranslation ||
                                subtitlesState.selectedSubtitleTrack?.isEmbeddedStream == true ||
                                subtitlesState.pendingSmartSync,
                            isLoading = subtitlesState.isAiSyncing || subtitlesState.pendingSmartSync,
                            activeAccent = CinemaCyan,
                            onClick = {
                                subtitlesState.triggerSmartAiSubtitleSync(isUsingNativePlayer = true)
                                scheduleAutoHide()
                            },
                            modifier = Modifier.testTag("player_smart_ai_button")
                        )
                        PlayerActionButton(
                            text = "الترجمة",
                            icon = Icons.Filled.Subtitles,
                            isActive = subtitlesState.subtitlesEnabled,
                            activeAccent = CinemaGold,
                            onClick = {
                                subtitlesState.showSubtitlePicker = true
                                scheduleAutoHide()
                            },
                            modifier = Modifier.testTag("player_subtitles_button")
                        )
                        PlayerActionButton(
                            text = "وضع الويب",
                            icon = Icons.Filled.Language,
                            onClick = onFallbackToWeb,
                            modifier = Modifier.testTag("player_web_mode_button")
                        )
                        PlayerActionButton(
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

                if (showServerMenu && servers.isNotEmpty()) {
                    ServerSwitcherPanel(
                        servers = servers,
                        activeServerIndex = activeServerIndex,
                        onSelectServer = { idx ->
                            showServerMenu = false
                            onSwitchServer(idx)
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 64.dp)
                    )
                }

                // Bottom Transport HUD
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val progressFraction = if (durationMs > 0L) {
                        (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatDuration(currentPosMs),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextWhite
                        )
                        Text(
                            text = subtitlesState.subtitleStatusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        Text(
                            text = formatDuration(durationMs),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextGray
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
                        SubtitleOffsetControls(
                            offsetMs = subtitlesState.subtitleOffsetMs,
                            onDecrease = {
                                subtitlesState.adjustOffset(-500L)
                                scheduleAutoHide()
                            },
                            onReset = {
                                subtitlesState.resetOffset()
                                scheduleAutoHide()
                            },
                            onIncrease = {
                                subtitlesState.adjustOffset(500L)
                                scheduleAutoHide()
                            }
                        )
                        Spacer(modifier = Modifier.width(20.dp))
                        PlayerIconButton(
                            icon = Icons.Filled.FastRewind,
                            contentDescription = "تراجع 10 ثوان",
                            onClick = { seekBy(-10_000L) },
                            modifier = Modifier.testTag("player_rewind_button")
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        PlayerIconButton(
                            icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                            isPrimary = true,
                            onClick = { togglePlayPause() },
                            modifier = Modifier
                                .focusRequester(playPauseFocusRequester)
                                .testTag("player_play_pause_button")
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        PlayerIconButton(
                            icon = Icons.Filled.FastForward,
                            contentDescription = "تقديم 10 ثوان",
                            onClick = { seekBy(10_000L) },
                            modifier = Modifier.testTag("player_forward_button")
                        )
                        Spacer(modifier = Modifier.width(20.dp))
                        PlayerIconButton(
                            icon = Icons.Filled.AspectRatio,
                            contentDescription = "تغيير أبعاد العرض",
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
                        if (isTv) {
                            Spacer(modifier = Modifier.width(12.dp))
                            PlayerActionButton(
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebEmbedPlayerView(
    title: String,
    subtitle: String,
    embedUrl: String,
    serverId: String,
    serverName: String,
    resumePositionMs: Long,
    interceptDisabled: Boolean,
    isTv: Boolean,
    servers: List<StreamServer>,
    activeServerIndex: Int,
    subtitlesState: PlayerSubtitlesState,
    feedbackText: String?,
    onFeedback: (String) -> Unit,
    onPositionUpdated: (Long, Long) -> Unit,
    onBack: () -> Unit,
    onSwitchServer: (Int) -> Unit,
    onStreamIntercepted: (InterceptedStream) -> Unit,
    onNextEpisode: () -> Boolean,
    onSaveProgress: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var showControls by remember { mutableStateOf(false) }
    var showServers by remember { mutableStateOf(false) }
    var isWebLoading by remember(embedUrl) { mutableStateOf(true) }
    var didIntercept by remember(embedUrl, interceptDisabled) { mutableStateOf(false) }
    var loadedEmbedUrl by remember { mutableStateOf<String?>(null) }
    var isWebPlaying by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var didApplyInitialResume by remember(embedUrl, resumePositionMs) { mutableStateOf(false) }
    val discoveredStreams = remember(embedUrl) { mutableListOf<SniffedStream>() }

    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    var hideJob by remember { mutableStateOf<Job?>(null) }

    fun scheduleAutoHide() {
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(5_000L)
            if (!showServers && !subtitlesState.showSubtitlePicker) {
                showControls = false
            }
        }
    }

    LaunchedEffect(webViewRef, embedUrl, resumePositionMs) {
        while (true) {
            delay(1_000L)
            val wv = webViewRef ?: continue
            val resumeSec = if (!didApplyInitialResume && resumePositionMs > 5_000L) {
                resumePositionMs / 1000.0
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
                          if (pos > 0.5) {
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
                        if (v.currentTime > 0.5) {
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
                val payload = if (cleaned.startsWith("SEEKED|")) {
                    didApplyInitialResume = true
                    cleaned.removePrefix("SEEKED|")
                } else {
                    cleaned
                }
                if (payload.contains("|")) {
                    val parts = payload.split("|")
                    val pos = parts.getOrNull(0)?.toLongOrNull() ?: 0L
                    val dur = parts.getOrNull(1)?.toLongOrNull() ?: 0L
                    if (pos > 500L) {
                        onPositionUpdated(pos, dur)
                        if (pos > 5_000L) {
                            onSaveProgress(pos, dur)
                        }
                    }
                }
            }
        }
    }

    fun jsTogglePlayPause() {
        val nextPlaying = !isWebPlaying
        isWebPlaying = nextPlaying
        onFeedback(if (nextPlaying) "تشغيل" else "إيقاف مؤقت")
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
        onFeedback(if (seconds >= 0) "+${seconds}s" else "${seconds}s")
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

    LaunchedEffect(embedUrl) {
        delay(6_000L)
        isWebLoading = false
    }

    LaunchedEffect(showControls) {
        if (showControls) {
            runCatching { playPauseFocusRequester.requestFocus() }
        } else {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            hideJob?.cancel()
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    val displayedSubtitleText = subtitlesState.computeDisplayedText()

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
                        var styleId = 'cinema_dark_nocursor';
                        if (!document.getElementById(styleId)) {
                          var st = document.createElement('style');
                          st.id = styleId;
                          st.textContent = 'html, body { background: #000000 !important; background-color: #000000 !important; margin: 0 !important; padding: 0 !important; overflow: hidden !important; } *, video, iframe { cursor: none !important; -webkit-tap-highlight-color: transparent !important; outline: none !important; }';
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
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.setSupportMultipleWindows(false)
                    settings.userAgentString = DEFAULT_PLAYER_USER_AGENT
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    webChromeClient = object : WebChromeClient() {
                        override fun getDefaultVideoPoster(): Bitmap = darkPosterBitmap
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

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            if (!interceptDisabled && !didIntercept && request != null) {
                                val reqUrl = request.url?.toString().orEmpty()
                                val reqHeaders = request.requestHeaders ?: emptyMap()
                                val isVidly = serverId.equals("vidly", ignoreCase = true)
                                if (NativeStreamSniffer.shouldSniffRequest(reqUrl, request.method, reqHeaders) &&
                                    NativeStreamSniffer.isDirectMediaUrl(reqUrl) &&
                                    !NativeStreamSniffer.isAudioOnlyUrl(reqUrl) &&
                                    !NativeStreamSniffer.isSubtitlePlaylistUrl(reqUrl)
                                ) {
                                    val sniffed = NativeStreamSniffer.buildSniffedStream(
                                        streamUrl = reqUrl,
                                        pageUrl = embedUrl,
                                        requestHeaders = reqHeaders,
                                        userAgent = DEFAULT_PLAYER_USER_AGENT
                                    )
                                    val allowed = if (isVidly) {
                                        synchronized(discoveredStreams) {
                                            if (discoveredStreams.none { it.streamUrl == sniffed.streamUrl }) {
                                                discoveredStreams.add(sniffed)
                                            }
                                            NativeStreamSniffer.isAllowedDiscoveredStream(
                                                streamUrl = sniffed.streamUrl,
                                                discoveredStreams = discoveredStreams.toList(),
                                                vidlyProOnly = true,
                                                failedUrls = emptySet()
                                            )
                                        }
                                    } else {
                                        true
                                    }
                                    if (allowed) {
                                        didIntercept = true
                                        val cookieHeader = runCatching {
                                            CookieManager.getInstance().getCookie(reqUrl)
                                        }.getOrNull()
                                        val headers = NativeStreamSniffer.buildRequestHeaders(
                                            stream = sniffed,
                                            headerFallbackLevel = 0,
                                            cookieHeader = cookieHeader,
                                            fallbackChromeUa = DEFAULT_PLAYER_USER_AGENT
                                        )
                                        val handoff = InterceptedStream(
                                            streamUrl = sniffed.streamUrl,
                                            referer = sniffed.referer,
                                            headers = headers,
                                            serverName = serverName
                                        )
                                        post { onStreamIntercepted(handoff) }
                                    }
                                }
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            view?.evaluateJavascript(darkAndNoCursorCssJs, null)
                            val enforceAutoJs = """
                                (function() {
                                  function applyAuto() {
                                    try {
                                      if (typeof jwplayer === 'function') {
                                        var p = jwplayer();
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
                                      var els = document.querySelectorAll('.hd_btn, .quality, button, li, a, span');
                                      for (var j = 0; j < els.length; j++) {
                                        var txt = (els[j].textContent || '').trim().toLowerCase();
                                        if (txt === 'auto' || txt === 'تلقائي') {
                                          if (!els[j].classList.contains('active')) {
                                            els[j].click();
                                          }
                                          break;
                                        }
                                      }
                                    } catch(e) {}
                                    try {
                                      var v = document.querySelector('video');
                                      if (v && v.paused) { v.play(); }
                                    } catch(e) {}
                                  }
                                  applyAuto();
                                  setTimeout(applyAuto, 1000);
                                  setTimeout(applyAuto, 2500);
                                })();
                            """.trimIndent()
                            view?.evaluateJavascript(enforceAutoJs, null)
                            scope.launch {
                                delay(300L)
                                isWebLoading = false
                            }
                        }
                    }
                    loadedEmbedUrl = embedUrl
                    loadUrl(embedUrl, mapOf("Referer" to embedUrl))
                    webViewRef = this
                }
            },
            update = { webView ->
                if (loadedEmbedUrl != embedUrl) {
                    loadedEmbedUrl = embedUrl
                    isWebLoading = true
                    didIntercept = false
                    discoveredStreams.clear()
                    webView.loadUrl(embedUrl, mapOf("Referer" to embedUrl))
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

        ArabicSubtitleOverlay(
            text = displayedSubtitleText,
            visible = subtitlesState.subtitlesEnabled,
            showControls = showControls,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        SubtitleLoadingChip(
            subtitleState = subtitlesState.subtitleState,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 24.dp, top = if (showControls) 90.dp else 24.dp)
        )

        AnimatedVisibility(
            visible = feedbackText != null,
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
                    text = feedbackText.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = CinemaGold,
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
                            PlayerActionButton(
                                text = "رجوع",
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                onClick = onBack,
                                modifier = Modifier.testTag("web_player_back_button")
                            )
                            Column {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = buildString {
                                        if (subtitle.isNotBlank()) {
                                            append(subtitle)
                                            append(" • ")
                                        }
                                        append(serverName)
                                        append(" • وضع الويب")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinemaGold
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PlayerActionButton(
                                text = "ترجمة ذكية",
                                icon = Icons.Filled.AutoAwesome,
                                isActive = subtitlesState.userForcedAiTranslation ||
                                    subtitlesState.isSmartSyncActive,
                                activeAccent = CinemaCyan,
                                onClick = {
                                    subtitlesState.triggerSmartAiSubtitleSync(isUsingNativePlayer = false)
                                    scheduleAutoHide()
                                },
                                modifier = Modifier.testTag("web_player_smart_ai_button")
                            )
                            PlayerActionButton(
                                text = "الترجمة",
                                icon = Icons.Filled.Subtitles,
                                isActive = subtitlesState.subtitlesEnabled,
                                activeAccent = CinemaGold,
                                onClick = {
                                    subtitlesState.showSubtitlePicker = true
                                    scheduleAutoHide()
                                },
                                modifier = Modifier.testTag("web_player_subtitles_button")
                            )
                            if (servers.size > 1) {
                                PlayerActionButton(
                                    text = "السيرفرات",
                                    icon = Icons.Filled.Dns,
                                    onClick = {
                                        showServers = !showServers
                                        scheduleAutoHide()
                                    },
                                    modifier = Modifier.testTag("web_player_servers_button")
                                )
                            }
                            if (isTv) {
                                PlayerActionButton(
                                    text = "الحلقة التالية",
                                    icon = Icons.Filled.SkipNext,
                                    onClick = { onNextEpisode() },
                                    modifier = Modifier.testTag("web_player_next_button")
                                )
                            }
                        }
                    }

                    if (showServers) {
                        ServerSwitcherPanel(
                            servers = servers,
                            activeServerIndex = activeServerIndex,
                            onSelectServer = { idx ->
                                showServers = false
                                onSwitchServer(idx)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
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
                    SubtitleOffsetControls(
                        offsetMs = subtitlesState.subtitleOffsetMs,
                        onDecrease = {
                            subtitlesState.adjustOffset(-500L)
                            scheduleAutoHide()
                        },
                        onReset = {
                            subtitlesState.resetOffset()
                            scheduleAutoHide()
                        },
                        onIncrease = {
                            subtitlesState.adjustOffset(500L)
                            scheduleAutoHide()
                        }
                    )
                    Spacer(modifier = Modifier.width(20.dp))
                    PlayerIconButton(
                        icon = Icons.Filled.FastRewind,
                        contentDescription = "تراجع 10 ثوان",
                        onClick = { jsSeekBy(-10) },
                        modifier = Modifier.testTag("web_player_rewind_button")
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    PlayerIconButton(
                        icon = if (isWebPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isWebPlaying) "إيقاف مؤقت" else "تشغيل",
                        isPrimary = true,
                        onClick = { jsTogglePlayPause() },
                        modifier = Modifier
                            .focusRequester(playPauseFocusRequester)
                            .testTag("web_player_play_pause_button")
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    PlayerIconButton(
                        icon = Icons.Filled.FastForward,
                        contentDescription = "تقديم 10 ثوان",
                        onClick = { jsSeekBy(10) },
                        modifier = Modifier.testTag("web_player_forward_button")
                    )
                }
            }
        }
    }
}
