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
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.session.MediaSession
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.example.data.model.StreamResolution
import com.example.data.remote.FaselRepository
import com.example.ui.PlayerSession
import com.example.ui.components.LoadingTheaterView
import com.example.ui.components.TvSecondaryButton
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.FocusBorderWhite
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateSilver
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun PlayerScreen(
    session: PlayerSession?,
    autoPlayNext: Boolean,
    onBack: () -> Unit,
    onSwitchServer: (Int) -> Unit,
    onStreamIntercepted: (String, String) -> Unit,
    onFallbackToWeb: () -> Unit,
    onNextEpisode: () -> Boolean,
    onSaveProgress: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Keep screen awake during active TV video playback
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    BackHandler {
        onBack()
    }

    if (session == null || session.isResolving || session.resolution == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(ObsidianVoid)
        ) {
            LoadingTheaterView(
                message = "Resolving stream for ${session?.title ?: "media"}…"
            )
            TvSecondaryButton(
                text = "Back",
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
                onBack = onBack,
                onSwitchServer = onSwitchServer,
                onFallbackToWeb = onFallbackToWeb,
                onNextEpisode = onNextEpisode,
                onSaveProgress = onSaveProgress,
                modifier = modifier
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
                modifier = modifier
            )
        }
    }
}

@OptIn(UnstableApi::class, ExperimentalTvMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NativeExoPlayerView(
    session: PlayerSession,
    resolution: StreamResolution.DirectStream,
    autoPlayNext: Boolean,
    onBack: () -> Unit,
    onSwitchServer: (Int) -> Unit,
    onFallbackToWeb: () -> Unit,
    onNextEpisode: () -> Boolean,
    onSaveProgress: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exoPlayer = remember(resolution.streamUrl) {
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(resolution.headers["User-Agent"] ?: FaselRepository.USER_AGENT)
            .setDefaultRequestProperties(resolution.headers)
            .setAllowCrossProtocolRedirects(true)

        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .clearVideoSizeConstraints()
                .setForceHighestSupportedBitrate(false)
                .build()
        }

        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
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
        triggerSeekFeedback(if (secs >= 0) "+${secs}s" else "${secs}s")
        if (showControls) scheduleAutoHide()
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
            triggerSeekFeedback("Paused")
        } else {
            exoPlayer.play()
            triggerSeekFeedback("Playing")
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

    DisposableEffect(exoPlayer) {
        val mediaSession = MediaSession.Builder(context, exoPlayer)
            .setId("faseltv_${System.currentTimeMillis()}")
            .build()

        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_ENDED) {
                    onSaveProgress(exoPlayer.duration.coerceAtLeast(0L), exoPlayer.duration.coerceAtLeast(0L))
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

        val mediaItem = MediaItem.Builder()
            .setUri(resolution.streamUrl)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(session.title)
                    .setSubtitle(session.subtitle)
                    .build()
            )
            .build()

        exoPlayer.setMediaItem(mediaItem)
        if (session.resumePositionMs > 5_000L) {
            exoPlayer.seekTo(session.resumePositionMs)
        }
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true

        onDispose {
            hideJob?.cancel()
            onSaveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            exoPlayer.removeListener(listener)
            mediaSession.release()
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
                        triggerSeekFeedback("Playing")
                        if (showControls) scheduleAutoHide()
                        true
                    }
                    Key.MediaPause -> {
                        exoPlayer.pause()
                        triggerSeekFeedback("Paused")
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
                    Key.MediaNext, Key.ChannelUp -> {
                        onNextEpisode()
                    }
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
                color = CrimsonBright,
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
                    .background(ObsidianVoid.copy(alpha = 0.72f))
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text(
                    text = seekFeedbackText.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldAccent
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
                                ObsidianVoid.copy(alpha = 0.86f),
                                Color.Transparent,
                                ObsidianVoid.copy(alpha = 0.94f)
                            )
                        )
                    )
                    .padding(28.dp)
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
                        TvSecondaryButton(
                            text = "Back",
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            onClick = onBack,
                            modifier = Modifier.testTag("player_back_button")
                        )
                        Column {
                            Text(
                                text = session.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = ChalkWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (session.subtitle.isNotBlank()) {
                                Text(
                                    text = "${session.subtitle} • ${resolution.serverName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = GoldAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvSecondaryButton(
                            text = "Web Mode",
                            icon = Icons.Filled.Language,
                            onClick = onFallbackToWeb,
                            modifier = Modifier.testTag("player_web_mode_button")
                        )
                        TvSecondaryButton(
                            text = "Servers",
                            icon = Icons.Filled.Dns,
                            onClick = {
                                showServerMenu = !showServerMenu
                                scheduleAutoHide()
                            },
                            modifier = Modifier.testTag("player_servers_button")
                        )
                    }
                }

                // Server Picker Overlay
                if (showServerMenu && session.servers.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(ObsidianCard)
                            .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Switch Server",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChalkWhite
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            session.servers.forEachIndexed { idx, srv ->
                                val active = idx == session.activeServerIndex
                                Surface(
                                    onClick = {
                                        showServerMenu = false
                                        onSwitchServer(idx)
                                    },
                                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                                    colors = ClickableSurfaceDefaults.colors(
                                        containerColor = if (active) CrimsonPrimary else ObsidianElevated,
                                        focusedContainerColor = ChalkWhite,
                                        contentColor = ChalkWhite,
                                        focusedContentColor = ObsidianVoid
                                    ),
                                    border = ClickableSurfaceDefaults.border(
                                        focusedBorder = Border(BorderStroke(2.dp, FocusBorderWhite))
                                    )
                                ) {
                                    Text(
                                        text = srv.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Transport HUD with D-pad Focusable Seekbar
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
                            style = MaterialTheme.typography.labelLarge,
                            color = ChalkWhite
                        )
                        Text(
                            text = "D-Pad Left/Right to Seek • OK Play/Pause",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateSilver
                        )
                        Text(
                            text = formatDuration(durationMs),
                            style = MaterialTheme.typography.labelLarge,
                            color = SlateSilver
                        )
                    }

                    TvRemoteSeekbar(
                        progress = progressFraction,
                        onSeekLeft = { seekBy(-10_000L) },
                        onSeekRight = { seekBy(10_000L) },
                        onTogglePlayPause = { togglePlayPause() },
                        onSeekToFraction = { fraction ->
                            if (durationMs > 0L) {
                                val target = (durationMs * fraction).toLong()
                                exoPlayer.seekTo(target)
                                currentPosMs = target
                                scheduleAutoHide()
                            }
                        },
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
                            contentDescription = "Rewind 10 seconds",
                            onClick = { seekBy(-10_000L) },
                            modifier = Modifier.testTag("player_rewind_button")
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        PlayerIconButton(
                            icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            isPrimary = true,
                            onClick = { togglePlayPause() },
                            modifier = Modifier
                                .focusRequester(playPauseFocusRequester)
                                .testTag("player_play_pause_button")
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        PlayerIconButton(
                            icon = Icons.Filled.FastForward,
                            contentDescription = "Fast forward 10 seconds",
                            onClick = { seekBy(10_000L) },
                            modifier = Modifier.testTag("player_forward_button")
                        )
                        Spacer(modifier = Modifier.width(24.dp))
                        PlayerIconButton(
                            icon = Icons.Filled.AspectRatio,
                            contentDescription = "Toggle aspect ratio",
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
                            TvSecondaryButton(
                                text = "Next Ep",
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
    onSeekToFraction: (Float) -> Unit,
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
                .background(ObsidianElevated)
                .then(
                    if (isFocused) {
                        Modifier.border(1.5.dp, FocusBorderWhite, RoundedCornerShape(6.dp))
                    } else {
                        Modifier
                    }
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .background(if (isFocused) GoldAccent else CrimsonBright)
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
                .background(if (isFocused) ChalkWhite else GoldAccent)
                .border(2.dp, CrimsonPrimary, CircleShape)
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PlayerIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false
) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isPrimary) CrimsonPrimary else ObsidianElevated,
            focusedContainerColor = ChalkWhite,
            contentColor = ChalkWhite,
            focusedContentColor = ObsidianVoid
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, HairlineBorder)),
            focusedBorder = Border(BorderStroke(2.5.dp, FocusBorderWhite))
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.12f),
        modifier = modifier.size(if (isPrimary) 62.dp else 50.dp)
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

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalLayoutApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebEmbedPlayerView(
    session: PlayerSession,
    resolution: StreamResolution.WebEmbed,
    onBack: () -> Unit,
    onSwitchServer: (Int) -> Unit,
    onStreamIntercepted: (String, String) -> Unit,
    onNextEpisode: () -> Boolean,
    onSaveProgress: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var showControls by remember { mutableStateOf(false) }
    var showServers by remember { mutableStateOf(false) }
    var isWebLoading by remember(resolution.embedUrl) { mutableStateOf(true) }
    var hasFinishedInitialLoad by remember(resolution.embedUrl) { mutableStateOf(false) }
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

    LaunchedEffect(webViewRef, resolution.embedUrl, session.resumePositionMs) {
        while (true) {
            delay(3000)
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
                          if (pos > 2) {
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
                        if (v.currentTime > 2) {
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
                    if (pos > 1_000L) onSaveProgress(pos, dur)
                } else if (cleaned.contains("|")) {
                    val parts = cleaned.split("|")
                    val pos = parts.getOrNull(0)?.toLongOrNull() ?: 0L
                    val dur = parts.getOrNull(1)?.toLongOrNull() ?: 0L
                    if (pos > 1_000L) onSaveProgress(pos, dur)
                }
            }
        }
    }

    fun jsTogglePlayPause() {
        val nextPlaying = !isWebPlaying
        isWebPlaying = nextPlaying
        triggerFeedback(if (nextPlaying) "Playing" else "Paused")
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
        triggerFeedback(if (seconds >= 0) "+${seconds}s" else "${seconds}s")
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
        hasFinishedInitialLoad = true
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
                    Key.MediaNext, Key.ChannelUp -> {
                        onNextEpisode()
                    }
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
                com.example.data.remote.WebViewCookieJar.markWebViewActive()
                val darkPosterBitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(android.graphics.Color.BLACK)
                }
                val darkAndNoCursorCssJs = """
                    (function() {
                      try {
                        var styleId = 'faseltv_dark_nocursor';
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
                    settings.userAgentString = FaselRepository.USER_AGENT
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    webChromeClient = object : WebChromeClient() {
                        override fun getDefaultVideoPoster(): Bitmap = darkPosterBitmap
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(
                            view: WebView?,
                            url: String?,
                            favicon: android.graphics.Bitmap?
                        ) {
                            super.onPageStarted(view, url, favicon)
                            isWebLoading = true
                            view?.evaluateJavascript(darkAndNoCursorCssJs, null)
                        }

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            if (!hasFinishedInitialLoad) {
                                val reqUrl = request?.url?.toString().orEmpty()
                                val lower = reqUrl.lowercase()
                                val isAutoMasterHls = lower.contains(".m3u8") &&
                                    !lower.contains("chunklist") &&
                                    !Regex("""\b(240|360|480|720|1080|2160)p?\.m3u8""").containsMatchIn(lower)
                                if (isAutoMasterHls || lower.contains(".mp4")) {
                                    post {
                                        onStreamIntercepted(reqUrl, resolution.embedUrl)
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
                                delay(300)
                                isWebLoading = false
                                hasFinishedInitialLoad = true
                            }
                        }
                    }
                    loadedEmbedUrl = resolution.embedUrl
                    loadUrl(
                        resolution.embedUrl,
                        mapOf("Referer" to resolution.referer)
                    )
                    webViewRef = this
                }
            },
            update = { webView ->
                if (loadedEmbedUrl != resolution.embedUrl) {
                    loadedEmbedUrl = resolution.embedUrl
                    isWebLoading = true
                    hasFinishedInitialLoad = false
                    webView.loadUrl(resolution.embedUrl, mapOf("Referer" to resolution.referer))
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
                    color = CrimsonBright,
                    modifier = Modifier.size(48.dp)
                )
            }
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
                    .background(ObsidianVoid.copy(alpha = 0.72f))
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text(
                    text = seekFeedbackText.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldAccent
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
                        .background(ObsidianVoid.copy(alpha = 0.86f))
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
                            TvSecondaryButton(
                                text = "Back",
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                onClick = onBack,
                                modifier = Modifier.testTag("web_player_back_button")
                            )
                            Column {
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ChalkWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${resolution.serverName} • Web Stream Mode",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldAccent
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (session.servers.size > 1) {
                                TvSecondaryButton(
                                    text = "Servers",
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
                                TvSecondaryButton(
                                    text = "Next Ep",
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
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            session.servers.forEachIndexed { idx, srv ->
                                val active = idx == session.activeServerIndex
                                Surface(
                                    onClick = {
                                        showServers = false
                                        onSwitchServer(idx)
                                    },
                                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                                    colors = ClickableSurfaceDefaults.colors(
                                        containerColor = if (active) CrimsonPrimary else ObsidianElevated,
                                        focusedContainerColor = ChalkWhite,
                                        contentColor = ChalkWhite,
                                        focusedContentColor = ObsidianVoid
                                    ),
                                    border = ClickableSurfaceDefaults.border(
                                        focusedBorder = Border(BorderStroke(2.dp, FocusBorderWhite))
                                    )
                                ) {
                                    Text(
                                        text = srv.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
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
                                listOf(Color.Transparent, ObsidianVoid.copy(alpha = 0.92f))
                            )
                        )
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerIconButton(
                        icon = Icons.Filled.FastRewind,
                        contentDescription = "Rewind 10 seconds",
                        onClick = { jsSeekBy(-10) },
                        modifier = Modifier.testTag("web_player_rewind_button")
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    PlayerIconButton(
                        icon = if (isWebPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isWebPlaying) "Pause" else "Play",
                        isPrimary = true,
                        onClick = { jsTogglePlayPause() },
                        modifier = Modifier
                            .focusRequester(playPauseFocusRequester)
                            .testTag("web_player_play_pause_button")
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    PlayerIconButton(
                        icon = Icons.Filled.FastForward,
                        contentDescription = "Fast forward 10 seconds",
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