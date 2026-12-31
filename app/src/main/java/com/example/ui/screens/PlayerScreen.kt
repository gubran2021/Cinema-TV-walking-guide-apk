package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FastForward
import androidx.media3.common.TrackSelectionOverride
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.extractor.NativeStreamSniffer
import com.example.data.extractor.SniffedStream
import com.example.data.extractor.VidzeeApiExtractor
import com.example.data.model.StreamServer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.player.MediaCodecHardwareDecoder
import com.example.player.MediaCodecHardwareHelper
import com.example.player.SmartSecureHlsFastStartEngine
import com.example.player.StreamAudioCaptureProcessor
import com.example.data.subtitles.RemoteSubtitleTrack
import com.example.data.subtitles.SpokenAnchor
import com.example.data.subtitles.SubtitleCue
import com.example.data.subtitles.SubtitleLoadState
import com.example.data.subtitles.SubtitleManager
import com.example.data.subtitles.SubtitleParser
import com.example.ui.components.AudioSubtitlesModal
import com.example.ui.components.EmbeddedAudioTrack
import com.example.ui.components.EmbeddedSubtitleTrack
import com.example.ui.components.ServerPickerModal
import com.example.ui.components.StreamQualityModal
import com.example.ui.components.SubtitlePickerModal
import com.example.ui.components.VideoQualityTrack
import com.example.ui.components.formatBitrateMbps
import com.example.ui.components.formatStreamProtocolBadge
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaDark
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite
import com.example.ui.video.HdrColorEngine
import com.example.ui.video.HdrColorPreset
import com.example.util.NetworkErrorFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private const val WEB_TV_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

private const val STANDARD_CHROME_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

private fun isVidlyProUrl(url: String): Boolean {
    return url.contains("vidly.pro", ignoreCase = true)
}

private fun isCinezoUrl(url: String): Boolean {
    return url.contains("player.cinezo.live/", ignoreCase = true)
}

private fun isVidzeeUrl(url: String): Boolean {
    return url.contains("vidzee.site", ignoreCase = true)
}

private fun isMovenerdsUrl(url: String): Boolean {
    return url.contains("movenerds.space", ignoreCase = true)
}

/**
 * Returns a known active mirror URL for servers that rotate domains or suffer intermittent
 * edge outages, so Stage 1 retry can recover on the same server before the 35s timer expires.
 */
internal fun resolveAlternateServerUrl(url: String): String? {
    val lower = url.lowercase()
    return when {
        lower.contains("player.vidfast.vc") -> url.replace("player.vidfast.vc", "vidfast.pro", ignoreCase = true)
        lower.contains("vidfast.vc") -> url.replace("vidfast.vc", "vidfast.pro", ignoreCase = true)
        lower.contains("vidrock.net") -> url.replace("vidrock.net", "vidrock.to", ignoreCase = true)
        lower.contains("vidrock.to") -> url.replace("vidrock.to", "vidrock.net", ignoreCase = true)
        lower.contains("movenerds.space/watch/") -> url.replace("/watch/", "/embed/", ignoreCase = true)
        lower.contains("movenerds.space/embed/") -> url.replace("/embed/", "/watch/", ignoreCase = true)
        lower.contains("vidqueen.st") && lower.contains("?autoplay=true") ->
            url.replace("?autoplay=true", "", ignoreCase = true)
        else -> null
    }
}

private fun dispatchCenterTapToWebView(wv: WebView?) {
    wv ?: return
    val w = wv.width
    val h = wv.height
    if (w <= 0 || h <= 0) return
    val x = w * 0.5f
    val y = h * 0.5f
    val downTime = SystemClock.uptimeMillis()
    runCatching {
        val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0)
        val up = MotionEvent.obtain(downTime, downTime + 60L, MotionEvent.ACTION_UP, x, y, 0)
        wv.dispatchTouchEvent(down)
        wv.dispatchTouchEvent(up)
        down.recycle()
        up.recycle()
    }
}

internal const val MIN_AUTO_SWITCH_WAIT_MS = 35_000L

internal fun canAutoSwitchServer(elapsedMs: Long, minWaitMs: Long = MIN_AUTO_SWITCH_WAIT_MS): Boolean {
    return elapsedMs >= minWaitMs
}

internal fun remainingAutoSwitchSeconds(elapsedMs: Long, minWaitMs: Long = MIN_AUTO_SWITCH_WAIT_MS): Long {
    val remainingMs = (minWaitMs - elapsedMs).coerceAtLeast(0L)
    return if (remainingMs == 0L) 0L else (remainingMs + 999L) / 1000L
}

internal fun isExactServerDocumentUrl(requestUrl: String, activeUrl: String): Boolean {
    if (requestUrl.isBlank() || activeUrl.isBlank()) return false
    val reqClean = requestUrl.substringBefore('#').substringBefore('?').trimEnd('/')
    val activeClean = activeUrl.substringBefore('#').substringBefore('?').trimEnd('/')
    return reqClean.equals(activeClean, ignoreCase = true)
}

private fun buildUniversalEmbedIframeHtml(streamUrl: String): String {
    val safeUrl = streamUrl
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
          <meta name="referrer" content="origin">
          <style>
            html, body {
              position: fixed;
              inset: 0;
              margin: 0;
              padding: 0;
              width: 100vw;
              height: 100vh;
              overflow: hidden;
              background: #000000;
            }
            iframe {
              position: fixed;
              inset: 0;
              border: 0;
              width: 100vw;
              height: 100vh;
              display: block;
            }
          </style>
        </head>
        <body>
          <iframe
            src="$safeUrl"
            width="100%"
            height="100%"
            frameborder="0"
            loading="eager"
            referrerpolicy="origin"
            allowfullscreen
            webkitallowfullscreen
            mozallowfullscreen
            allow="autoplay *; fullscreen *; encrypted-media *; picture-in-picture *; accelerometer *; gyroscope *; clipboard-write *"
          ></iframe>
        </body>
        </html>
    """.trimIndent()
}

private fun buildVidzeeDirectEmbedHtml(url: String): String {
    val safeUrl = url
    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
          <script src="https://cdn.jsdelivr.net/npm/hls.js@latest"></script>
          <style>
            html, body {
              position: fixed;
              inset: 0;
              margin: 0;
              padding: 0;
              width: 100vw;
              height: 100vh;
              overflow: hidden;
              background: #000000;
            }
            video {
              width: 100vw;
              height: 100vh;
              display: block;
              background: #000000;
            }
            #msg {
              position: absolute;
              top: 50%;
              left: 50%;
              transform: translate(-50%, -50%);
              color: #ffffff;
              font-family: sans-serif;
              font-size: 15px;
              text-align: center;
              z-index: 10;
            }
          </style>
        </head>
        <body>
          <div id="msg">جاري تحميل سيرفر VidZee...</div>
          <video id="video" controls autoplay playsinline></video>
          <script>
            (async function() {
              const targetUrl = "$safeUrl";
              const isTv = targetUrl.includes('/tv/');
              const parts = targetUrl.split('?')[0].split('/').filter(Boolean);
              const idIdx = parts.indexOf(isTv ? 'tv' : 'movie');
              if (idIdx === -1 || !parts[idIdx + 1]) {
                document.getElementById('msg').textContent = 'تعذر تحديد معرّف الفيديو';
                return;
              }
              const tmdbId = parts[idIdx + 1];
              const season = isTv ? (parts[idIdx + 2] || '1') : '1';
              const episode = isTv ? (parts[idIdx + 3] || '1') : '1';

              const apiBase = 'https://core.vidzee.wtf/streams';
              const slugs = ['tik', 'dcloud'];

              for (const s of slugs) {
                try {
                  const endpoint = isTv
                    ? apiBase + '/tv/' + tmdbId + '/' + season + '/' + episode + '?s=' + s + '&e=0'
                    : apiBase + '/movie/' + tmdbId + '?s=' + s + '&e=0';
                  const res = await fetch(endpoint, { headers: { 'Referer': 'https://vidzee.wtf/' } });
                  const data = await res.json();
                  const streamUrl = data.url;
                  if (streamUrl) {
                    document.getElementById('msg').style.display = 'none';
                    const video = document.getElementById('video');
                    if (Hls.isSupported()) {
                      const hls = new Hls();
                      hls.loadSource(streamUrl);
                      hls.attachMedia(video);
                      hls.on(Hls.Events.MANIFEST_PARSED, function() { video.play().catch(function(){}); });
                    } else if (video.canPlayType('application/vnd.apple.mpegurl')) {
                      video.src = streamUrl;
                      video.addEventListener('loadedmetadata', function() { video.play().catch(function(){}); });
                    }
                    return;
                  }
                } catch (e) {}
              }
              document.getElementById('msg').textContent = 'تعذر تشغيل سيرفر VidZee، يرجى تجربة سيرفر آخر';
            })();
          </script>
        </body>
        </html>
    """.trimIndent()
}

private class StreamSessionCookieJar : CookieJar {
    private val cookiesByHost = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val now = System.currentTimeMillis()
        cookies.forEach { cookie ->
            val key = cookie.domain.lowercase(Locale.ROOT)
            cookiesByHost.compute(key) { _, existing ->
                val list = existing ?: mutableListOf()
                list.removeAll { it.expiresAt < now || (it.name == cookie.name && it.path == cookie.path && it.domain == cookie.domain) }
                if (cookie.expiresAt >= now) {
                    list.add(cookie)
                }
                if (list.isEmpty()) null else list
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val matched = mutableListOf<Cookie>()
        cookiesByHost.forEach { (key, list) ->
            synchronized(list) {
                list.removeAll { it.expiresAt < now }
                list.forEach { cookie ->
                    if (cookie.matches(url)) {
                        matched.add(cookie)
                    }
                }
                if (list.isEmpty()) {
                    cookiesByHost.remove(key, list)
                }
            }
        }
        return matched
    }

    fun clear() {
        cookiesByHost.clear()
    }
}

private class PlayerJsBridge(
    private val onTimeUpdate: (timeMs: Long, isPlaying: Boolean) -> Unit,
    private val onStreamUrlDetected: (url: String) -> Unit = {}
) {
    @JavascriptInterface
    fun reportPlayback(seconds: Double, playing: Boolean) {
        runCatching {
            if (seconds >= 0) {
                onTimeUpdate((seconds * 1000.0).toLong(), playing)
            }
        }
    }

    @JavascriptInterface
    fun reportStreamUrl(rawUrl: String) {
        runCatching {
            val trimmed = rawUrl.trim()
            if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                onStreamUrlDetected(trimmed)
            }
        }
    }

    @JavascriptInterface
    fun reportPostMessage(rawJson: String) {
        runCatching {
            val obj = JSONObject(rawJson)
            val data = obj.optJSONObject("data") ?: obj
            val timeSec = when {
                data.has("currentTime") -> data.optDouble("currentTime", -1.0)
                data.has("time") -> data.optDouble("time", -1.0)
                data.has("position") -> data.optDouble("position", -1.0)
                else -> -1.0
            }
            if (timeSec >= 0.0) {
                val event = obj.optString("event", data.optString("event", ""))
                val playing = !event.contains("pause", ignoreCase = true)
                onTimeUpdate((timeSec * 1000.0).toLong(), playing)
            }
        }
    }
}

@OptIn(UnstableApi::class)
enum class VideoZoomMode(
    val labelAr: String,
    val badge: String,
    val resizeMode: Int,
    val scaleFactor: Float
) {
    FIT("عادي (ملائمة الشاشة)", "1.0x", AspectRatioFrameLayout.RESIZE_MODE_FIT, 1.0f),
    ZOOM_FILL("ملء الشاشة (قص الحواف)", "ملء", AspectRatioFrameLayout.RESIZE_MODE_ZOOM, 1.0f),
    ZOOM_125("تكبير 1.25x", "1.25x", AspectRatioFrameLayout.RESIZE_MODE_FIT, 1.25f),
    ZOOM_150("تكبير 1.5x", "1.5x", AspectRatioFrameLayout.RESIZE_MODE_FIT, 1.5f),
    STRETCH("تمدد كامل", "تمدد", AspectRatioFrameLayout.RESIZE_MODE_FILL, 1.0f);

    fun next(): VideoZoomMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class VideoQualityMode(
    val labelAr: String,
    val badge: String,
    val maxWidth: Int,
    val maxHeight: Int,
    val forceHighest: Boolean
) {
    AUTO("جودة تلقائية ذكية (Auto)", "Auto", Int.MAX_VALUE, Int.MAX_VALUE, false),
    HIGHEST("أعلى جودة متاحة (MAX)", "MAX", Int.MAX_VALUE, Int.MAX_VALUE, true),
    QHD_1440("1440p 2K (QHD)", "2K", 2560, 1440, false),
    HD_1080("1080p FHD", "1080p", 1920, 1080, false),
    HD_720("720p HD", "720p", 1280, 720, false),
    SD_480("480p SD", "480p", 854, 480, false);

    fun next(): VideoQualityMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

internal fun formatQualityBadge(width: Int, height: Int): String? {
    return when {
        height >= 2000 || width >= 3500 -> "4K"
        height >= 1400 || width >= 2500 -> "2K"
        height >= 1000 || width >= 1800 -> "1080p"
        height >= 680 || width >= 1200 -> "720p"
        height >= 460 || width >= 800 -> "480p"
        height >= 340 || width >= 600 -> "360p"
        height > 0 -> "${height}p"
        else -> null
    }
}

internal fun formatQualityHeightBadge(height: Int): String? {
    return formatQualityBadge(width = 0, height = height)
}

@OptIn(UnstableApi::class)
enum class HardwareAccelMode(
    val labelAr: String,
    val badge: String,
    val extensionMode: Int,
    val asyncQueueing: Boolean,
    val preferSoftwareCodec: Boolean
) {
    HW_PLUS(
        labelAr = "MediaCodec Hardware Decoder (HW+)",
        badge = "HW+",
        extensionMode = DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON,
        asyncQueueing = true,
        preferSoftwareCodec = false
    ),
    HW(
        labelAr = "MediaCodec قياسي (HW)",
        badge = "HW",
        extensionMode = DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF,
        asyncQueueing = false,
        preferSoftwareCodec = false
    ),
    SW(
        labelAr = "معالجة برمجية (SW)",
        badge = "SW",
        extensionMode = DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON,
        asyncQueueing = false,
        preferSoftwareCodec = true
    );

    fun next(): HardwareAccelMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

private fun isLikelySoftwareDecoder(codecName: String): Boolean {
    return MediaCodecHardwareHelper.isLikelySoftwareDecoder(codecName)
}

@OptIn(UnstableApi::class)
@SuppressLint("SetJavaScriptEnabled")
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
    initialHwAccelMode: String = HardwareAccelMode.HW_PLUS.name,
    onSaveHwAccelMode: (String) -> Unit = {},
    initialVideoQualityMode: String = VideoQualityMode.AUTO.name,
    initialPreferredQualityHeight: Int = 0,
    onSaveVideoQualityMode: (String) -> Unit = {},
    onSavePreferredQualityHeight: (Int) -> Unit = {},
    onSaveProgress: (season: Int, episode: Int, positionMs: Long, durationMs: Long, serverId: String?) -> Unit = { _, _, _, _, _ -> },
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val subtitleManager = remember { SubtitleManager(context.applicationContext) }

    val orderedServers = remember(favoriteServerId) {
        StreamServer.orderedWithFavorite(favoriteServerId)
    }
    var serverIndex by remember(orderedServers, initialServerId) {
        val startIndex = if (!initialServerId.isNullOrBlank()) {
            orderedServers.indexOfFirst { it.id == initialServerId }.coerceAtLeast(0)
        } else {
            0
        }
        mutableIntStateOf(startIndex)
    }
    val currentServer = orderedServers.getOrElse(serverIndex) { orderedServers.first() }
    var season by remember { mutableIntStateOf(initialSeason.coerceAtLeast(1)) }
    var episode by remember { mutableIntStateOf(initialEpisode.coerceAtLeast(1)) }
    var showServerPicker by remember { mutableStateOf(false) }
    var showExtractorInfo by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(true) }
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var lastLoadedWebUrl by remember { mutableStateOf<String?>(null) }
    var lastLoadedSourceServerUrl by remember { mutableStateOf<String?>(null) }
    var customView by remember { mutableStateOf<View?>(null) }

    // Integrated Built-in ExoPlayer vs Web TV Mode State
    var preferBuiltInPlayer by remember { mutableStateOf(true) }
    var sniffedStream by remember { mutableStateOf<SniffedStream?>(null) }
    var discoveredStreams by remember { mutableStateOf<List<SniffedStream>>(emptyList()) }
    var isUsingNativePlayer by remember { mutableStateOf(false) }
    var webFallbackRevealed by remember { mutableStateOf(false) }
    var exoPlayerInstance by remember { mutableStateOf<ExoPlayer?>(null) }
    var nativePlayerView by remember { mutableStateOf<PlayerView?>(null) }
    var nativeDurationMs by remember { mutableLongStateOf(0L) }
    var nativeIsBuffering by remember { mutableStateOf(false) }
    var showBufferingOverlay by remember { mutableStateOf(false) }
    var nativePlaybackStarted by remember { mutableStateOf(false) }
    var activeVideoResolution by remember { mutableStateOf<String?>(null) }
    var activeVideoHeight by remember { mutableIntStateOf(0) }
    var activeVideoBitrateBps by remember { mutableIntStateOf(0) }
    var availableQualityTracks by remember { mutableStateOf<List<VideoQualityTrack>>(emptyList()) }
    var manualQualityTrackId by remember { mutableStateOf<String?>(null) }
    var showStreamQualityModal by remember { mutableStateOf(false) }
    var activeVideoDecoderName by remember { mutableStateOf<String?>(null) }
    var activeVideoDecoderIsHardware by remember { mutableStateOf<Boolean?>(null) }
    var activeVideoDecoderIsAdaptive by remember { mutableStateOf(false) }
    val droppedVideoFramesCounter = remember { IntArray(1) }
    val backgroundWebViewBlanked = remember { BooleanArray(1) }
    val deviceHardwareCodecs = remember { MediaCodecHardwareHelper.queryDeviceHardwareCodecs() }
    val mediaCodecDecoder = remember { MediaCodecHardwareDecoder() }
    val sshfeEngine = remember { SmartSecureHlsFastStartEngine() }
    val audioCaptureProcessor = remember { StreamAudioCaptureProcessor() }
    var pendingModeSwitchPosMs by remember { mutableLongStateOf(0L) }
    var pendingSeekTargetMs by remember { mutableStateOf<Long?>(null) }
    var pendingSeekSetAtMs by remember { mutableLongStateOf(0L) }
    var pendingSeekRetried by remember { mutableStateOf(false) }
    var activePlayerStreamUrl by remember { mutableStateOf<String?>(null) }
    val sessionCookieJar = remember { StreamSessionCookieJar() }
    val sharedOkHttpClient = remember {
        val dispatcher = Dispatcher().apply {
            maxRequests = 32
            maxRequestsPerHost = 12
        }
        OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .cookieJar(sessionCookieJar)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
            .build()
    }
    val sshfeOkHttpClient = remember(sharedOkHttpClient, sshfeEngine) {
        sharedOkHttpClient.newBuilder()
            .addInterceptor(sshfeEngine.createInterceptor())
            .build()
    }
    val sharedBandwidthMeter = remember(context) {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = activityManager?.isLowRamDevice == true ||
            (activityManager?.memoryClass ?: 256) <= 128
        val initialBps = if (isLowRam) 4_000_000L else 6_500_000L
        DefaultBandwidthMeter.Builder(context)
            .setInitialBitrateEstimate(initialBps)
            .build()
    }

    // Hardware Acceleration Mode State (Default: MediaCodec Hardware Decoder HW+)
    var hwAccelMode by remember(initialHwAccelMode) {
        val initial = HardwareAccelMode.entries.firstOrNull { it.name == initialHwAccelMode }
            ?: HardwareAccelMode.HW_PLUS
        mutableStateOf(initial)
    }

    // Web Mode TV State
    var webModeTv by remember { mutableStateOf(true) }

    // GPU HDR Color Enhancement State (Default: Facial & Character Clarity)
    var hdrPreset by remember { mutableStateOf(HdrColorPreset.FACE_CLARITY) }

    // Video Zoom Mode State
    var zoomMode by remember { mutableStateOf(VideoZoomMode.FIT) }

    // Quality & Server Auto State (quality is persisted across app restarts)
    var videoQualityMode by remember(initialVideoQualityMode) {
        val initial = VideoQualityMode.entries.firstOrNull { it.name == initialVideoQualityMode }
            ?: VideoQualityMode.AUTO
        mutableStateOf(initial)
    }
    var preferredQualityHeight by remember(initialPreferredQualityHeight) {
        mutableIntStateOf(initialPreferredQualityHeight)
    }
    var autoServerEnabled by remember { mutableStateOf(true) }

    // Ensure window hardware acceleration is explicitly enabled for smooth video rendering
    LaunchedEffect(context) {
        context.findHostActivity()?.window?.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
    }

    // Continue Watching Resume & Save State
    var hasAppliedInitialSeek by remember(tmdbId, initialSeason, initialEpisode, initialPositionMs) {
        mutableStateOf(false)
    }
    var lastSavedPositionMs by remember { mutableLongStateOf(0L) }

    // Automatic Server Failover State (only switches after confirming the current server truly cannot play)
    var autoSwitchAttempts by remember(tmdbId, season, episode, customStreamUrl) { mutableIntStateOf(0) }
    var hasTriggeredAutoNext by remember(tmdbId, season, episode) { mutableStateOf(false) }
    var failedStreamUrlsForServer by remember { mutableStateOf<Set<String>>(emptySet()) }
    var streamHeaderFallbackLevel by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var streamDisableForcedMime by remember { mutableStateOf<Set<String>>(emptySet()) }
    var streamDisableChunklessHls by remember { mutableStateOf<Set<String>>(emptySet()) }
    var streamForceHls by remember { mutableStateOf<Set<String>>(emptySet()) }
    var streamForceSoftwareDecoder by remember { mutableStateOf<Set<String>>(emptySet()) }
    var serverReloadRetryDone by remember { mutableStateOf(false) }
    var serverDirectWebAttempt by remember { mutableStateOf(false) }
    var directStreamRetryDone by remember { mutableStateOf(false) }
    var streamRetryNonce by remember { mutableIntStateOf(0) }
    var mainFrameFatalErrorCode by remember { mutableIntStateOf(0) }
    var mainFrameFatalErrorUrl by remember { mutableStateOf<String?>(null) }
    var currentServerAttemptStartedAtMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var webViewRecreateKey by remember { mutableIntStateOf(0) }

    // Mandatory Arabic Subtitles State
    var subtitleState by remember { mutableStateOf<SubtitleLoadState>(SubtitleLoadState.Loading) }
    var subtitleCues by remember { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var activeOnlineCueText by remember { mutableStateOf<String?>(null) }
    var subtitleStatusLabel by remember { mutableStateOf("جاري تجهيز الترجمة العربية...") }
    var playbackPosMs by remember { mutableLongStateOf(0L) }
    var isVideoPlaying by remember { mutableStateOf(true) }
    var hasBridgeTime by remember { mutableStateOf(false) }
    var subtitleOffsetMs by remember { mutableLongStateOf(0L) }
    var subtitleReloadTrigger by remember { mutableIntStateOf(0) }
    var showSubtitlePicker by remember { mutableStateOf(false) }
    var showAudioSubtitlesModal by remember { mutableStateOf(false) }
    var availableEmbeddedAudioTracks by remember { mutableStateOf<List<EmbeddedAudioTrack>>(emptyList()) }
    var availableEmbeddedSubtitleTracks by remember { mutableStateOf<List<EmbeddedSubtitleTrack>>(emptyList()) }
    var selectedEmbeddedAudioTrackId by remember { mutableStateOf<String?>(null) }
    var selectedEmbeddedSubtitleTrackId by remember { mutableStateOf<String?>(null) }
    var embeddedSubtitlesEnabled by remember { mutableStateOf(false) }
    var appliedAutoAudioLanguage by remember { mutableStateOf(false) }
    var appliedAutoEmbeddedSubtitle by remember { mutableStateOf(false) }
    var userSelectedOnlineSubtitleThisStream by remember { mutableStateOf(false) }
    var subtitlesAutoDisabledForArabicAudio by remember { mutableStateOf(false) }
    var userManuallyEnabledSubsThisStream by remember { mutableStateOf(false) }
    var availableSubtitleTracks by remember { mutableStateOf<List<RemoteSubtitleTrack>>(emptyList()) }
    var isLoadingSubtitleList by remember { mutableStateOf(false) }
    var selectedSubtitleTrack by remember { mutableStateOf<RemoteSubtitleTrack?>(null) }
    var subtitlesEnabled by remember { mutableStateOf(true) }
    var aiSmartSubtitlesEnabled by remember { mutableStateOf(true) }
    var userForcedAiTranslation by remember { mutableStateOf(false) }
    var hasEmbeddedSubtitles by remember { mutableStateOf(false) }
    var embeddedSubtitleLang by remember { mutableStateOf<String?>(null) }
    var embeddedCueRawText by remember { mutableStateOf<String?>(null) }
    var previousEmbeddedCueRawText by remember { mutableStateOf<String?>(null) }
    var embeddedCuePositionMs by remember { mutableLongStateOf(0L) }
    var recentEnglishAnchors by remember { mutableStateOf<List<SpokenAnchor>>(emptyList()) }
    var liveAiArabicText by remember { mutableStateOf<String?>(null) }
    var liveAiError by remember { mutableStateOf<String?>(null) }
    var isAiSyncing by remember { mutableStateOf(false) }
    var isAiPickingBestSubtitle by remember { mutableStateOf(false) }
    var skipNextTrackReloadKey by remember { mutableStateOf<String?>(null) }
    var pendingSmartSync by remember { mutableStateOf(false) }
    var isSmartSyncActive by remember { mutableStateOf(false) }
    var smartSyncAttempts by remember { mutableIntStateOf(0) }
    var smartSyncStartedAtMs by remember { mutableLongStateOf(0L) }
    var hasAutoAlignedCurrentStream by remember(tmdbId, season, episode, activePlayerStreamUrl) {
        mutableStateOf(false)
    }
    val playerCoroutineScope = rememberCoroutineScope()

    // TV Remote HUD Banner state
    var showRemoteBanner by remember { mutableStateOf(false) }
    var remoteBannerText by remember { mutableStateOf("") }
    var interactionTick by remember { mutableIntStateOf(0) }

    val playerFocusRequester = remember { FocusRequester() }
    val seekbarFocusRequester = remember { FocusRequester() }
    val qualityButtonFocusRequester = remember { FocusRequester() }
    val controlsEntryFocusRequester = remember { FocusRequester() }

    fun triggerHudBanner(message: String) {
        remoteBannerText = message
        showRemoteBanner = true
    }

    val activeUrl = remember(customStreamUrl, currentServer, tmdbId, season, episode, isTv) {
        if (!customStreamUrl.isNullOrBlank()) {
            customStreamUrl
        } else {
            currentServer.getStreamUrl(tmdbId, season, episode, isTv)
        }
    }
    val isVidlyProActive = isVidlyProUrl(activeUrl) ||
        (customStreamUrl.isNullOrBlank() && currentServer.id == "vidly")
    val currentActiveUrl by rememberUpdatedState(activeUrl)
    val currentIsVidlyProActive by rememberUpdatedState(isVidlyProActive)
    val currentWebModeTv by rememberUpdatedState(webModeTv)

    fun loadUrlInWebView(
        wv: WebView,
        url: String,
        useDirectMode: Boolean? = null,
        sourceServerUrl: String = activeUrl
    ) {
        lastLoadedWebUrl = url
        lastLoadedSourceServerUrl = sourceServerUrl
        val baseDomain = NativeStreamSniffer.extractOrigin(url)?.let { "$it/" }
        val effectiveDirect = useDirectMode ?: (isVidzeeUrl(url) || (isMovenerdsUrl(url) && url.contains("/watch/", ignoreCase = true)))
        serverDirectWebAttempt = effectiveDirect

        // Use desktop Chrome UA across all servers so Cloudflare/bot checks don't stall on Linux TV UA
        wv.settings.userAgentString = STANDARD_CHROME_UA

        // Default to the proven full-viewport iframe wrapper (width/height 100%, frameborder=0, allowfullscreen)
        // for all servers, and alternate Iframe <-> Direct automatically on retry (plus mirror fallback).
        if (isVidzeeUrl(url)) {
            wv.loadDataWithBaseURL(
                "https://vidzee.site/",
                buildVidzeeDirectEmbedHtml(url),
                "text/html",
                "UTF-8",
                url
            )
        } else if (effectiveDirect) {
            val referer = baseDomain ?: url
            wv.loadUrl(url, mapOf("Referer" to referer))
        } else if (baseDomain != null) {
            wv.loadDataWithBaseURL(
                baseDomain,
                buildUniversalEmbedIframeHtml(url),
                "text/html",
                "UTF-8",
                null
            )
        } else {
            wv.loadUrl(url, mapOf("Referer" to url))
        }
    }

    fun pauseBackgroundWebView(wv: WebView?, blankPage: Boolean = false) {
        wv ?: return
        runCatching {
            if (blankPage && !backgroundWebViewBlanked[0]) {
                backgroundWebViewBlanked[0] = true
                lastLoadedWebUrl = null
                lastLoadedSourceServerUrl = null
                wv.stopLoading()
                wv.loadUrl("about:blank")
                wv.clearHistory()
                CookieManager.getInstance().flush()
            } else if (!backgroundWebViewBlanked[0]) {
                wv.evaluateJavascript(
                    """
                    (function() {
                        window.__cinemaNativeActive = true;
                        if (window.__cinemaTimePoller) { clearInterval(window.__cinemaTimePoller); window.__cinemaTimePoller = null; }
                        if (window.__cinemaAutoPlayLoop) { clearInterval(window.__cinemaAutoPlayLoop); window.__cinemaAutoPlayLoop = null; }
                        if (window.__cinemaVideoObserver) { window.__cinemaVideoObserver.disconnect(); window.__cinemaVideoObserver = null; }
                        document.querySelectorAll('video').forEach(function(v) {
                            v.autoplay = false;
                            v.pause();
                            v.muted = true;
                            v.style.setProperty('opacity', '0', 'important');
                            v.style.setProperty('visibility', 'hidden', 'important');
                        });
                    })();
                    """.trimIndent(),
                    null
                )
            }
            wv.setLayerType(View.LAYER_TYPE_NONE, null)
            wv.visibility = View.GONE
            wv.onPause()
            wv.pauseTimers()
        }
    }

    fun resumeBackgroundWebView(wv: WebView?) {
        wv ?: return
        runCatching {
            wv.visibility = View.VISIBLE
            wv.resumeTimers()
            wv.onResume()
            if (backgroundWebViewBlanked[0]) {
                backgroundWebViewBlanked[0] = false
                lastLoadedWebUrl = null
                lastLoadedSourceServerUrl = null
            } else {
                wv.evaluateJavascript("window.__cinemaNativeActive = false;", null)
            }
        }
    }

    fun releaseCurrentExoPlayerSafely() {
        val previous = exoPlayerInstance
        exoPlayerInstance = null
        runCatching { nativePlayerView?.player = null }
        if (previous != null) {
            runCatching {
                previous.stop()
                previous.clearMediaItems()
                previous.clearVideoSurface()
                previous.release()
            }
        }
    }

    fun resetServerVerificationState() {
        failedStreamUrlsForServer = emptySet()
        streamHeaderFallbackLevel = emptyMap()
        streamDisableForcedMime = emptySet()
        streamDisableChunklessHls = emptySet()
        streamForceHls = emptySet()
        streamForceSoftwareDecoder = emptySet()
        sessionCookieJar.clear()
        sshfeEngine.reset()
        serverReloadRetryDone = false
        directStreamRetryDone = false
        mainFrameFatalErrorCode = 0
        mainFrameFatalErrorUrl = null
    }

    fun registerCapturedStream(captured: SniffedStream) {
        if (NativeStreamSniffer.isAudioOnlyUrl(captured.streamUrl) ||
            NativeStreamSniffer.isSubtitlePlaylistUrl(captured.streamUrl)
        ) {
            return
        }
        val existingIdx = discoveredStreams.indexOfFirst { it.streamUrl == captured.streamUrl }
        var upgradedStream: SniffedStream? = null
        if (existingIdx >= 0) {
            val existing = discoveredStreams[existingIdx]
            val merged = NativeStreamSniffer.mergeBetterStream(existing, captured)
            if (merged !== existing) {
                discoveredStreams = discoveredStreams.toMutableList().apply { set(existingIdx, merged) }
                    .sortedByDescending { NativeStreamSniffer.streamQualityScore(it.streamUrl) }
                upgradedStream = merged
            }
        } else {
            val candidateList = if (currentIsVidlyProActive) {
                listOf(captured) + discoveredStreams
            } else {
                discoveredStreams + captured
            }
            discoveredStreams = candidateList
                .filter { !NativeStreamSniffer.isAudioOnlyUrl(it.streamUrl) && !NativeStreamSniffer.isSubtitlePlaylistUrl(it.streamUrl) }
                .distinctBy { it.streamUrl }
                .sortedByDescending { NativeStreamSniffer.streamQualityScore(it.streamUrl) }
                .take(20)
        }
        val persistedInDiscovered = discoveredStreams.firstOrNull { it.streamUrl == captured.streamUrl }
        if (preferBuiltInPlayer &&
            captured.streamUrl !in failedStreamUrlsForServer &&
            (!currentIsVidlyProActive || (
                persistedInDiscovered != null &&
                    NativeStreamSniffer.isAllowedDiscoveredStream(
                        streamUrl = persistedInDiscovered.streamUrl,
                        discoveredStreams = discoveredStreams,
                        vidlyProOnly = true,
                        failedUrls = failedStreamUrlsForServer
                    )
                ))
        ) {
            val latest = sniffedStream
            val latestIsPrimaryRousav = latest != null && NativeStreamSniffer.isPrimaryRousavMainMaster(latest.streamUrl)
            val capturedIsPrimaryRousav = NativeStreamSniffer.isPrimaryRousavMainMaster(captured.streamUrl)
            val latestIsMainMaster = latest != null && NativeStreamSniffer.isMainMasterM3u8(latest.streamUrl)
            val capturedIsMainMaster = NativeStreamSniffer.isMainMasterM3u8(captured.streamUrl)

            // Upgrade the active sniffed URL in place if real request headers arrived before playback started
            if (upgradedStream != null && latest?.streamUrl == upgradedStream.streamUrl && !nativePlaybackStarted) {
                sniffedStream = upgradedStream
                return
            }

            // Once locked onto api.rousav.tech main/master.m3u8, NEVER switch it to any other link
            if (latestIsPrimaryRousav) {
                return
            }

            // If api.rousav.tech main/master.m3u8 arrives, promote and lock it immediately as the primary stream
            if (capturedIsPrimaryRousav) {
                if (nativePlaybackStarted) {
                    nativePlaybackStarted = false
                }
                sniffedStream = upgradedStream ?: captured
                return
            }

            // Once on another main/master.m3u8, do not flip-flop to a different non-rousav link
            if (latestIsMainMaster) {
                return
            }

            val isMasterUpgrade = latest != null &&
                NativeStreamSniffer.isMasterM3u8(captured.streamUrl) &&
                !NativeStreamSniffer.isMasterM3u8(latest.streamUrl)
            val canUpgradeToMaster = capturedIsMainMaster || isMasterUpgrade
            if (latest == null ||
                canUpgradeToMaster ||
                (!nativePlaybackStarted && !isUsingNativePlayer &&
                    NativeStreamSniffer.streamQualityScore(captured.streamUrl) > NativeStreamSniffer.streamQualityScore(latest.streamUrl))
            ) {
                if (canUpgradeToMaster && nativePlaybackStarted) {
                    nativePlaybackStarted = false
                }
                sniffedStream = upgradedStream ?: captured
            }
        }
    }

    fun tryAdvanceToNextServerConfirmed(bannerPrefix: String): Boolean {
        val total = orderedServers.size
        if (!autoServerEnabled || !customStreamUrl.isNullOrBlank() || autoSwitchAttempts >= total - 1) {
            return false
        }
        val elapsedMs = (SystemClock.elapsedRealtime() - currentServerAttemptStartedAtMs).coerceAtLeast(0L)
        if (!canAutoSwitchServer(elapsedMs)) {
            return false
        }
        exoPlayerInstance?.stop()
        exoPlayerInstance?.clearMediaItems()
        resetServerVerificationState()
        currentServerAttemptStartedAtMs = SystemClock.elapsedRealtime()
        isUsingNativePlayer = false
        nativePlaybackStarted = false
        nativeIsBuffering = false
        showBufferingOverlay = false
        webFallbackRevealed = false
        sniffedStream = null
        hasBridgeTime = false
        isLoading = true
        mediaCodecDecoder.reset()
        autoSwitchAttempts += 1
        val nextIdx = (serverIndex + 1) % total
        val nextServer = orderedServers[nextIdx]
        serverIndex = nextIdx
        resumeBackgroundWebView(webViewInstance)
        triggerHudBanner("$bannerPrefix ${nextServer.name}")
        return true
    }

    // Attempts every recovery option on the current server before allowing failover to another server.
    // Returns true if staying on the current server for another check; false if failover/exhausted.
    fun tryNextCandidateOrFailover(failedUrl: String?, confirmBannerPrefix: String): Boolean {
        val updatedFailed = if (!failedUrl.isNullOrBlank()) {
            failedStreamUrlsForServer + failedUrl
        } else {
            failedStreamUrlsForServer
        }
        failedStreamUrlsForServer = updatedFailed

        val failedIsPrimaryRousav = !failedUrl.isNullOrBlank() &&
            NativeStreamSniffer.isPrimaryRousavMainMaster(failedUrl)

        // 1. Try any other untried captured stream on the exact same server first (excluding failed, audio-only & subtitle links).
        // When api.rousav.tech main/master.m3u8 fails for the first time, do NOT switch to a secondary link — reload the
        // server page once to refresh its token/headers so it stays the primary link.
        val nextCandidate = if (failedIsPrimaryRousav && !serverReloadRetryDone) {
            null
        } else {
            NativeStreamSniffer
                .filterStreamsForServer(
                    discoveredStreams.filter { it.streamUrl !in updatedFailed },
                    currentIsVidlyProActive
                )
                .maxByOrNull { NativeStreamSniffer.streamQualityScore(it.streamUrl) }
        }
        if (nextCandidate != null) {
            exoPlayerInstance?.stop()
            exoPlayerInstance?.clearMediaItems()
            availableQualityTracks = emptyList()
            manualQualityTrackId = null
            availableEmbeddedAudioTracks = emptyList()
            availableEmbeddedSubtitleTracks = emptyList()
            selectedEmbeddedAudioTrackId = null
            selectedEmbeddedSubtitleTrackId = null
            embeddedSubtitlesEnabled = false
            appliedAutoAudioLanguage = false
            appliedAutoEmbeddedSubtitle = false
            userSelectedOnlineSubtitleThisStream = false
            userManuallyEnabledSubsThisStream = false
            if (subtitlesAutoDisabledForArabicAudio) {
                subtitlesEnabled = true
                subtitlesAutoDisabledForArabicAudio = false
            }
            activeVideoBitrateBps = 0
            activeVideoResolution = null
            activeVideoHeight = 0
            nativePlaybackStarted = false
            nativeIsBuffering = true
            showBufferingOverlay = false
            webFallbackRevealed = false
            isLoading = true
            sniffedStream = nextCandidate
            triggerHudBanner("🔄 تجربة رابط بث بديل على نفس السيرفر...")
            return true
        }

        // 2. For direct media links, retry once cleanly before declaring the link dead
        if (NativeStreamSniffer.isDirectMediaUrl(activeUrl)) {
            if (!directStreamRetryDone) {
                directStreamRetryDone = true
                failedStreamUrlsForServer = emptySet()
                nativePlaybackStarted = false
                nativeIsBuffering = true
                showBufferingOverlay = false
                isLoading = true
                streamRetryNonce += 1
                triggerHudBanner("🔄 إعادة التحقق من رابط البث المباشر قبل الانتقال...")
                return true
            }
        } else if (!serverReloadRetryDone) {
            // 3. Reload the current server's embed page once (alternating Direct <-> Iframe) to obtain fresh tokens/headers
            // Clear per-stream failure caches so deterministic URLs on the reloaded page get verified with fresh cookies/headers
            serverReloadRetryDone = true
            failedStreamUrlsForServer = emptySet()
            streamHeaderFallbackLevel = emptyMap()
            streamDisableForcedMime = emptySet()
            streamDisableChunklessHls = emptySet()
            streamForceHls = emptySet()
            streamForceSoftwareDecoder = emptySet()
            sessionCookieJar.clear()
            mainFrameFatalErrorCode = 0
            mainFrameFatalErrorUrl = null
            exoPlayerInstance?.stop()
            exoPlayerInstance?.clearMediaItems()
            isUsingNativePlayer = false
            nativePlaybackStarted = false
            nativeIsBuffering = false
            showBufferingOverlay = false
            webFallbackRevealed = false
            hasBridgeTime = false
            isLoading = true
            sniffedStream = null
            webViewInstance?.let { wv ->
                resumeBackgroundWebView(wv)
                val altUrl = resolveAlternateServerUrl(activeUrl)
                val retryUrl = if (altUrl != null && lastLoadedWebUrl == activeUrl) altUrl else activeUrl
                loadUrlInWebView(wv, retryUrl, useDirectMode = !serverDirectWebAttempt, sourceServerUrl = activeUrl)
            }
            triggerHudBanner("🔄 إعادة التحقق من رابط السيرفر الحالي قبل الانتقال...")
            return true
        }

        // 4. Only now — and strictly after 35 seconds — allow switching to the next server
        val elapsedMs = (SystemClock.elapsedRealtime() - currentServerAttemptStartedAtMs).coerceAtLeast(0L)
        val remainingSec = remainingAutoSwitchSeconds(elapsedMs)
        val canEventuallySwitch = autoServerEnabled && customStreamUrl.isNullOrBlank() && autoSwitchAttempts < orderedServers.size - 1
        if (canEventuallySwitch && remainingSec > 0L) {
            exoPlayerInstance?.stop()
            isUsingNativePlayer = false
            nativePlaybackStarted = false
            nativeIsBuffering = false
            showBufferingOverlay = false
            webFallbackRevealed = false
            isLoading = true
            sniffedStream = null
            resumeBackgroundWebView(webViewInstance)
            triggerHudBanner("⏳ جاري انتظار السيرفر الحالي ($remainingSec ثانية متبقية قبل الانتقال)...")
            return true
        }

        val switched = tryAdvanceToNextServerConfirmed(confirmBannerPrefix)
        if (!switched) {
            exoPlayerInstance?.stop()
            isUsingNativePlayer = false
            nativePlaybackStarted = false
            nativeIsBuffering = false
            showBufferingOverlay = false
            webFallbackRevealed = false
            isLoading = true
            sniffedStream = null
            val wv = webViewInstance
            resumeBackgroundWebView(wv)
            if (autoServerEnabled && customStreamUrl.isNullOrBlank()) {
                triggerHudBanner("⚠️ تم التأكد من تعذر تشغيل جميع السيرفرات، جرّب إعادة المحاولة أو التبديل يدوياً")
            } else {
                triggerHudBanner("⚠️ تم التأكد من تعذر تشغيل رابط هذا السيرفر، بدّل السيرفر بـ CH+/CH-")
            }
        }
        return false
    }

    // Check immediately if the passed URL is already a direct video stream (.m3u8 / .mp4 / .mpd)
    LaunchedEffect(activeUrl) {
        exoPlayerInstance?.stop()
        exoPlayerInstance?.clearMediaItems()
        resetServerVerificationState()
        currentServerAttemptStartedAtMs = SystemClock.elapsedRealtime()
        isUsingNativePlayer = false
        nativePlaybackStarted = false
        nativeIsBuffering = false
        showBufferingOverlay = false
        webFallbackRevealed = false
        nativeDurationMs = 0L
        playbackPosMs = 0L
        hasBridgeTime = false
        activeVideoResolution = null
        activeVideoHeight = 0
        activeVideoBitrateBps = 0
        availableQualityTracks = emptyList()
        manualQualityTrackId = null
        availableEmbeddedAudioTracks = emptyList()
        availableEmbeddedSubtitleTracks = emptyList()
        selectedEmbeddedAudioTrackId = null
        selectedEmbeddedSubtitleTrackId = null
        embeddedSubtitlesEnabled = false
        appliedAutoAudioLanguage = false
        appliedAutoEmbeddedSubtitle = false
        userSelectedOnlineSubtitleThisStream = false
        userManuallyEnabledSubsThisStream = false
        if (subtitlesAutoDisabledForArabicAudio) {
            subtitlesEnabled = true
            subtitlesAutoDisabledForArabicAudio = false
        }
        (exoPlayerInstance?.trackSelector as? DefaultTrackSelector)?.let { selector ->
            selector.setParameters(
                selector.buildUponParameters()
                    .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setPreferredAudioLanguages("ar", "ara", "arb", "en", "eng")
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            )
        }
        discoveredStreams = emptyList()
        activeVideoDecoderName = null
        activeVideoDecoderIsHardware = null
        activeVideoDecoderIsAdaptive = false
        droppedVideoFramesCounter[0] = 0
        mediaCodecDecoder.reset()
        audioCaptureProcessor.clear()
        pendingModeSwitchPosMs = 0L
        pendingSeekTargetMs = null
        pendingSeekSetAtMs = 0L
        pendingSeekRetried = false
        activePlayerStreamUrl = null
        activeOnlineCueText = null
        hasEmbeddedSubtitles = false
        embeddedSubtitleLang = null
        embeddedCueRawText = null
        previousEmbeddedCueRawText = null
        recentEnglishAnchors = emptyList()
        pendingSmartSync = false
        isSmartSyncActive = false
        smartSyncAttempts = 0
        isAiSyncing = false
        liveAiArabicText = null
        liveAiError = null
        isLoading = true

        if (NativeStreamSniffer.isDirectMediaUrl(activeUrl)) {
            val direct = NativeStreamSniffer.buildSniffedStream(
                streamUrl = activeUrl,
                pageUrl = activeUrl,
                requestHeaders = null,
                userAgent = STANDARD_CHROME_UA
            )
            sniffedStream = direct
            discoveredStreams = listOf(direct)
        } else {
            sniffedStream = null
            if (lastLoadedSourceServerUrl != activeUrl) {
                webViewInstance?.let { wv ->
                    resumeBackgroundWebView(wv)
                    loadUrlInWebView(wv, activeUrl, sourceServerUrl = activeUrl)
                }
            }
        }
    }

    // Parallel direct API extraction for VidZee so playable HLS links arrive immediately
    // with required headers even when the WebView embed SPA spins.
    LaunchedEffect(activeUrl, preferBuiltInPlayer, tmdbId, isTv, season, episode, currentServer.id) {
        val isTarget = isVidzeeUrl(activeUrl) || (customStreamUrl.isNullOrBlank() && currentServer.id == "vidzee")
        if (!preferBuiltInPlayer || !isTarget) return@LaunchedEffect
        val expectedUrl = activeUrl

        var effectiveTmdbId = tmdbId
        var effectiveIsTv = isTv
        var effectiveSeason = season
        var effectiveEpisode = episode

        if (effectiveTmdbId <= 0) {
            val parsed = VidzeeApiExtractor.extractTmdbInfoFromUrl(activeUrl)
            if (parsed != null) {
                effectiveTmdbId = parsed.first
                effectiveSeason = parsed.second
                effectiveEpisode = parsed.third
                effectiveIsTv = activeUrl.contains("/tv/", ignoreCase = true)
            }
        }

        if (effectiveTmdbId <= 0) return@LaunchedEffect

        val extracted = VidzeeApiExtractor.extractStreams(
            client = sharedOkHttpClient,
            tmdbId = effectiveTmdbId,
            isTv = effectiveIsTv,
            season = effectiveSeason,
            episode = effectiveEpisode,
            userAgent = STANDARD_CHROME_UA
        )
        if (currentActiveUrl == expectedUrl && extracted.isNotEmpty()) {
            val best = extracted.first()
            registerCapturedStream(best)
            extracted.drop(1).forEach { stream ->
                registerCapturedStream(stream)
            }
            if (sniffedStream == null || !nativePlaybackStarted) {
                sniffedStream = best
            }
        }
    }

    // Authoritative 35-second wall-clock per-server timer:
    // If 35 seconds elapse on the current server and the video has NOT appeared on screen, auto-switch to the next server.
    LaunchedEffect(activeUrl, autoServerEnabled) {
        if (!autoServerEnabled || !customStreamUrl.isNullOrBlank()) return@LaunchedEffect
        val startedAtMs = SystemClock.elapsedRealtime()
        currentServerAttemptStartedAtMs = startedAtMs
        while (true) {
            delay(1_000L)
            val isVideoVisible = (isUsingNativePlayer && nativePlaybackStarted) ||
                (!currentIsVidlyProActive && webFallbackRevealed && hasBridgeTime && playbackPosMs > 0L)
            if (isVideoVisible) {
                return@LaunchedEffect
            }
            val elapsedMs = (SystemClock.elapsedRealtime() - currentServerAttemptStartedAtMs).coerceAtLeast(0L)
            if (canAutoSwitchServer(elapsedMs)) {
                break
            }
        }
        // Brief grace period (up to +10s) if the player has already buffered real media bytes
        var graceMs = 0L
        while (graceMs < 10_000L && isUsingNativePlayer && !nativePlaybackStarted) {
            val buffered = exoPlayerInstance?.bufferedPosition?.coerceAtLeast(0L) ?: 0L
            if (buffered <= 1_000L) break
            delay(1_000L)
            graceMs += 1_000L
        }
        val isVideoVisibleAfterWait = (isUsingNativePlayer && nativePlaybackStarted) ||
            (!currentIsVidlyProActive && webFallbackRevealed && hasBridgeTime && playbackPosMs > 0L)
        if (!isVideoVisibleAfterWait) {
            val switched = tryAdvanceToNextServerConfirmed("⏱️ مرّت 35 ثانية دون ظهور الفيديو — انتقال تلقائي إلى:")
            if (!switched) {
                triggerHudBanner("⚠️ تم التحقق من جميع السيرفرات دون ظهور الفيديو، جرّب التبديل يدوياً")
            }
        }
    }

    // Keep background web player hidden behind a solid black screen, retry autoplay (including same-origin iframes),
    // and only switch servers after verifying that the current server yields no playback and fails a full reload retry.
    LaunchedEffect(activeUrl, preferBuiltInPlayer, isUsingNativePlayer, autoServerEnabled) {
        if (!isUsingNativePlayer) {
            var stageElapsedMs = 0L
            var announcedAllExhausted = false
            while (!isUsingNativePlayer && sniffedStream == null) {
                delay(1_500L)
                stageElapsedMs += 1_500L
                if (!isUsingNativePlayer && sniffedStream == null) {
                    // Never abandon a server if an untried captured stream is already waiting (excluding failed, audio & subtitle links; Vidly Pro prefers main/master.m3u8 first)
                    val pendingCandidate = NativeStreamSniffer
                        .filterStreamsForServer(
                            discoveredStreams.filter { it.streamUrl !in failedStreamUrlsForServer },
                            currentIsVidlyProActive
                        )
                        .maxByOrNull { NativeStreamSniffer.streamQualityScore(it.streamUrl) }
                    if (preferBuiltInPlayer && pendingCandidate != null) {
                        sniffedStream = pendingCandidate
                        break
                    }

                    // Never switch away while the embedded server is actively reporting real playback
                    val hasRealWebPlayback = !currentIsVidlyProActive && hasBridgeTime && playbackPosMs > 0L && webFallbackRevealed
                    if (!hasRealWebPlayback) {
                        // Send a real centered touch gesture to trigger click-to-play overlays inside cross-origin iframes
                        if (stageElapsedMs == 6_000L || (serverReloadRetryDone && stageElapsedMs == 16_500L)) {
                            dispatchCenterTapToWebView(webViewInstance)
                        }
                        val hasConfirmedDeadMainFrame = mainFrameFatalErrorCode != 0
                        if (!serverReloadRetryDone && (stageElapsedMs >= 12_000L || (hasConfirmedDeadMainFrame && stageElapsedMs >= 6_000L))) {
                            // Stage 1 (12s or 6s on confirmed document error): Reload with alternate mode and mirror (if known)
                            serverReloadRetryDone = true
                            mainFrameFatalErrorCode = 0
                            mainFrameFatalErrorUrl = null
                            stageElapsedMs = 0L
                            val altUrl = resolveAlternateServerUrl(activeUrl)
                            val retryUrl = if (altUrl != null && lastLoadedWebUrl == activeUrl) altUrl else activeUrl
                            webViewInstance?.let { wv ->
                                resumeBackgroundWebView(wv)
                                loadUrlInWebView(wv, retryUrl, useDirectMode = !serverDirectWebAttempt, sourceServerUrl = activeUrl)
                            }
                            triggerHudBanner(
                                if (retryUrl != activeUrl) "🔄 تجربة نطاق بديل لنفس السيرفر..."
                                else "🔄 إعادة التحقق من رابط السيرفر الحالي قبل الانتقال..."
                            )
                            continue
                        }

                        val totalServerElapsedMs = (SystemClock.elapsedRealtime() - currentServerAttemptStartedAtMs).coerceAtLeast(0L)
                        if (serverReloadRetryDone &&
                            autoServerEnabled &&
                            customStreamUrl.isNullOrBlank() &&
                            canAutoSwitchServer(totalServerElapsedMs)
                        ) {
                            // Stage 2 (strictly >= 35s): Current server failed initial load AND full reload retry
                            val switched = tryAdvanceToNextServerConfirmed("⏱️ مرّت 35 ثانية دون عمل السيرفر — انتقال تلقائي إلى:")
                            if (switched) {
                                break
                            } else if (!announcedAllExhausted) {
                                announcedAllExhausted = true
                                triggerHudBanner("⚠️ تم التحقق من جميع السيرفرات وتعذر استقبال البث تلقائياً")
                            }
                        }
                    }

                    webViewInstance?.evaluateJavascript(
                        """
                        (function() {
                            if (window.__cinemaNativeActive) return;
                            function nudgeDoc(doc) {
                                if (!doc) return;
                                doc.querySelectorAll('video').forEach(function(v) {
                                    try {
                                        v.autoplay = true;
                                        v.playsInline = true;
                                        v.muted = true;
                                        if (v.paused) { v.play().catch(function(){}); }
                                    } catch (_) {}
                                });
                            }
                            nudgeDoc(document);
                            document.querySelectorAll('iframe').forEach(function(fr) {
                                try {
                                    if (fr.contentDocument) nudgeDoc(fr.contentDocument);
                                } catch (_) {}
                            });
                            if (typeof window.__cinemaForceAutoPlay === 'function') {
                                window.__cinemaForceAutoPlay();
                            }
                        })();
                        """.trimIndent(),
                        null
                    )
                }
            }
        }
    }

    // Watchdog: escalate to alternative candidate streams / reload within the 35s server window if ExoPlayer stalls.
    LaunchedEffect(isUsingNativePlayer, nativePlaybackStarted, activePlayerStreamUrl, autoServerEnabled, hwAccelMode, streamRetryNonce) {
        val currentStreamUrl = activePlayerStreamUrl
        if (isUsingNativePlayer && !nativePlaybackStarted && !currentStreamUrl.isNullOrBlank()) {
            var stallElapsedMs = 0L
            var totalWaitMs = 0L
            var lastBufferedPosMs = exoPlayerInstance?.bufferedPosition?.coerceAtLeast(0L) ?: 0L
            while (isUsingNativePlayer && !nativePlaybackStarted && activePlayerStreamUrl == currentStreamUrl) {
                delay(2_000L)
                totalWaitMs += 2_000L
                val currentBuffered = exoPlayerInstance?.bufferedPosition?.coerceAtLeast(0L) ?: 0L
                if (currentBuffered > lastBufferedPosMs + 500L) {
                    // Stream is actively downloading/buffering — give it a moment while respecting the 35s wall-clock cap
                    lastBufferedPosMs = currentBuffered
                    stallElapsedMs = 0L
                } else {
                    stallElapsedMs += 2_000L
                }
                if (stallElapsedMs >= 10_000L || totalWaitMs >= 18_000L) {
                    if (isUsingNativePlayer && !nativePlaybackStarted && activePlayerStreamUrl == currentStreamUrl) {
                        tryNextCandidateOrFailover(
                            failedUrl = currentStreamUrl,
                            confirmBannerPrefix = "⚠️ تم التأكد من تعذر تشغيل السيرفر — انتقال تلقائي إلى:"
                        )
                    }
                    break
                }
            }
        }
    }

    // Initialize and play inside Built-in Native Media3 ExoPlayer whenever a stream is captured or HW mode changes
    LaunchedEffect(sniffedStream, preferBuiltInPlayer, hwAccelMode, streamRetryNonce) {
        val stream = sniffedStream
        if (stream != null && preferBuiltInPlayer) {
            if (currentIsVidlyProActive &&
                !NativeStreamSniffer.isAllowedDiscoveredStream(
                    streamUrl = stream.streamUrl,
                    discoveredStreams = discoveredStreams,
                    vidlyProOnly = true,
                    failedUrls = failedStreamUrlsForServer
                )
            ) {
                val nextDiscovered = NativeStreamSniffer
                    .filterStreamsForServer(
                        discoveredStreams.filter { it.streamUrl !in failedStreamUrlsForServer },
                        onlyMainMaster = true
                    )
                    .maxByOrNull { NativeStreamSniffer.streamQualityScore(it.streamUrl) }
                if (nextDiscovered == null) {
                    releaseCurrentExoPlayerSafely()
                    isUsingNativePlayer = false
                    nativePlaybackStarted = false
                    nativeIsBuffering = false
                }
                sniffedStream = nextDiscovered
                return@LaunchedEffect
            }
            // Brief 350ms window for headerless JS-hook captures so shouldInterceptRequest can supply real
            // Referer/Origin/User-Agent headers before ExoPlayer launches its first request.
            val currentHeaderLevelForStream = streamHeaderFallbackLevel[stream.streamUrl] ?: 0
            if (!stream.hasRealRequestHeaders &&
                !NativeStreamSniffer.isDirectMediaUrl(activeUrl) &&
                !nativePlaybackStarted &&
                activePlayerStreamUrl != stream.streamUrl &&
                streamRetryNonce == 0 &&
                currentHeaderLevelForStream == 0
            ) {
                delay(350L)
            }

            // Preserve exact playback position when seamlessly switching Hardware Acceleration mode on the same stream
            val existingPos = exoPlayerInstance?.currentPosition?.coerceAtLeast(0L) ?: 0L
            if (activePlayerStreamUrl == stream.streamUrl && existingPos >= 3_000L) {
                pendingModeSwitchPosMs = existingPos
            } else if (activePlayerStreamUrl != stream.streamUrl) {
                pendingModeSwitchPosMs = 0L
                mediaCodecDecoder.reset()
            }
            activePlayerStreamUrl = stream.streamUrl

            isUsingNativePlayer = true
            webFallbackRevealed = false
            nativeIsBuffering = true

            // Stop hidden WebView video/timers immediately on Vidly Pro (or once real headers exist)
            // so Chromium does not hold a competing hardware decoder or download the same 1080p stream.
            if (currentIsVidlyProActive || stream.hasRealRequestHeaders) {
                pauseBackgroundWebView(webViewInstance, blankPage = false)
            } else {
                webViewInstance?.evaluateJavascript(
                    "document.querySelectorAll('video').forEach(function(v){ v.muted = true; v.pause(); });",
                    null
                )
            }

            // Detach PlayerView surface before releasing previous ExoPlayer to prevent TV MediaCodec deadlocks
            releaseCurrentExoPlayerSafely()

            if (!SmartSecureHlsFastStartEngine.isSafeStreamUrl(stream.streamUrl)) {
                tryNextCandidateOrFailover(
                    failedUrl = stream.streamUrl,
                    confirmBannerPrefix = "🛡️ تم حظر رابط غير آمن بواسطة SSHFE — انتقال إلى:"
                )
                return@LaunchedEffect
            }

            val headerFallbackLevel = streamHeaderFallbackLevel[stream.streamUrl] ?: 0
            val cookieHeader = if (headerFallbackLevel == 0) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val cm = CookieManager.getInstance()
                        val cookieSources = SmartSecureHlsFastStartEngine.selectCookieSourceUrls(
                            streamUrl = stream.streamUrl,
                            refererUrl = stream.referer
                        )
                        cookieSources
                            .mapNotNull { url -> cm.getCookie(url)?.trim()?.takeIf { it.isNotBlank() } }
                            .flatMap { it.split(';').map(String::trim) }
                            .filter { it.contains('=') }
                            .distinctBy { it.substringBefore('=').trim().lowercase() }
                            .joinToString("; ")
                            .takeIf { it.isNotBlank() }
                    }.getOrNull()
                }
            } else {
                null
            }

            val headers = SmartSecureHlsFastStartEngine.sanitizeHeaders(
                NativeStreamSniffer.buildRequestHeaders(
                    stream = stream,
                    headerFallbackLevel = headerFallbackLevel,
                    cookieHeader = cookieHeader,
                    fallbackChromeUa = STANDARD_CHROME_UA
                )
            )
            sshfeEngine.bindClient(
                client = sharedOkHttpClient,
                streamUrl = stream.streamUrl,
                headersProvider = { headers }
            )
            val dataSourceFactory = OkHttpDataSource.Factory(sshfeOkHttpClient)
                .setDefaultRequestProperties(headers)
            val extractorsFactory = DefaultExtractorsFactory()
                .setConstantBitrateSeekingEnabled(true)
            val loadErrorPolicy = object : DefaultLoadErrorHandlingPolicy(/* minimumLoadableRetryCount = */ 4) {
                override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
                    // Before playback starts, fail fast on auth/header/not-found HTTP codes so our header ladder
                    // tests the next strategy in <1s instead of spinning for 12s on repeated doomed retries.
                    if (!nativePlaybackStarted) {
                        var cause: Throwable? = loadErrorInfo.exception
                        var depth = 0
                        while (cause != null && depth < 5) {
                            if (cause is HttpDataSource.InvalidResponseCodeException) {
                                if (cause.responseCode in setOf(400, 401, 403, 404, 405, 406, 410, 412, 415)) {
                                    return C.TIME_UNSET
                                }
                                break
                            }
                            cause = cause.cause
                            depth++
                        }
                    }
                    return super.getRetryDelayMsFor(loadErrorInfo)
                }
            }
            val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
                .setLoadErrorHandlingPolicy(loadErrorPolicy)

            // Dedicated Android MediaCodec Hardware Decoder (backed by android.media.MediaCodecList)
            // Disable async codec queueing on Vidly Pro and low-RAM devices to prevent TV SoC decoder deadlocks.
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val isLowRamDevice = activityManager?.isLowRamDevice == true ||
                (activityManager?.memoryClass ?: 256) <= 128
            val forceSoftware = hwAccelMode.preferSoftwareCodec || stream.streamUrl in streamForceSoftwareDecoder
            val renderersFactory = mediaCodecDecoder.createRenderersFactory(
                context = context,
                extensionMode = hwAccelMode.extensionMode,
                preferSoftware = forceSoftware,
                preferAdaptiveHardware = !forceSoftware,
                enableAsyncQueueing = hwAccelMode.asyncQueueing && !forceSoftware && !isLowRamDevice && !currentIsVidlyProActive,
                audioProcessor = audioCaptureProcessor
            )

            // Quality Auto ABR: fast ramp-up from 720p to 1080p while holding steady without ping-pong stalls
            val adaptiveSelectionFactory = AdaptiveTrackSelection.Factory(
                /* minDurationForQualityIncreaseMs = */ 2_000,
                /* maxDurationForQualityDecreaseMs = */ 15_000,
                /* minDurationToRetainAfterDiscardMs = */ 8_000,
                /* bandwidthFraction = */ 0.85f
            )
            val trackSelector = DefaultTrackSelector(context, adaptiveSelectionFactory).apply {
                setParameters(
                    buildUponParameters()
                        .setMaxVideoSize(videoQualityMode.maxWidth, videoQualityMode.maxHeight)
                        .setMaxVideoBitrate(Int.MAX_VALUE)
                        .setForceHighestSupportedBitrate(videoQualityMode.forceHighest)
                        .setAllowVideoMixedMimeTypeAdaptiveness(true)
                        .setAllowVideoNonSeamlessAdaptiveness(true)
                        .setAllowAudioMixedMimeTypeAdaptiveness(true)
                        .setAllowAudioMixedChannelCountAdaptiveness(true)
                        .setAllowAudioMixedSampleRateAdaptiveness(true)
                        .setConstrainAudioChannelCountToDeviceCapabilities(true)
                        .setPreferredAudioLanguages("ar", "ara", "arb", "en", "eng")
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .setPreferredTextLanguages("ar", "ara", "arb")
                        .setSelectUndeterminedTextLanguage(false)
                )
            }

            // SSHFE RAM-aware + TTFB-adaptive FastStart LoadControl:
            // Starts playback rapidly (1.1s–2.0s) while keeping a TV-safe steady-state cushion.
            val disableChunklessForItem = stream.streamUrl in streamDisableChunklessHls
            val fastStartPlan = sshfeEngine.buildFastStartPlan(
                streamUrl = stream.streamUrl,
                isLowRamDevice = isLowRamDevice,
                disableChunklessHls = disableChunklessForItem
            )
            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ fastStartPlan.minBufferMs,
                    /* maxBufferMs = */ fastStartPlan.maxBufferMs,
                    /* bufferForPlaybackMs = */ fastStartPlan.bufferForPlaybackMs,
                    /* bufferForPlaybackAfterRebufferMs = */ fastStartPlan.bufferForPlaybackAfterRebufferMs
                )
                .setTargetBufferBytes(fastStartPlan.targetBufferBytes)
                .setPrioritizeTimeOverSizeThresholds(true)
                .setBackBuffer(
                    fastStartPlan.backBufferMs,
                    /* retainBackBufferFromKeyframe = */ true
                )
                .build()

            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()

            val player = try {
                ExoPlayer.Builder(context, renderersFactory)
                    .setBandwidthMeter(sharedBandwidthMeter)
                    .setTrackSelector(trackSelector)
                    .setLoadControl(loadControl)
                    .setMediaSourceFactory(mediaSourceFactory)
                    .setAudioAttributes(audioAttributes, true)
                    .setHandleAudioBecomingNoisy(true)
                    .setWakeMode(C.WAKE_MODE_NETWORK)
                    .setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF)
                    .setUsePlatformDiagnostics(false)
                    .build()
                    .apply {
                        // Use exact/default seeking so streams with sparse keyframes never jump back toward 0:00
                        setSeekParameters(SeekParameters.DEFAULT)
                    }
            } catch (_: Throwable) {
                tryNextCandidateOrFailover(
                    failedUrl = stream.streamUrl,
                    confirmBannerPrefix = "⚠️ تعذر تهيئة المشغل لهذا الرابط — انتقال تلقائي إلى:"
                )
                return@LaunchedEffect
            }

            droppedVideoFramesCounter[0] = 0
            player.addAnalyticsListener(object : AnalyticsListener {
                override fun onVideoDecoderInitialized(
                    eventTime: AnalyticsListener.EventTime,
                    decoderName: String,
                    initializedTimestampMs: Long,
                    initializationDurationMs: Long
                ) {
                    val isHw = !isLikelySoftwareDecoder(decoderName)
                    val isAdaptive = if (isHw) MediaCodecHardwareHelper.isDecoderAdaptive(decoderName) else false
                    activeVideoDecoderName = decoderName
                    activeVideoDecoderIsHardware = isHw
                    activeVideoDecoderIsAdaptive = isAdaptive
                    mediaCodecDecoder.onDecoderInitialized(
                        decoderName = decoderName,
                        isHardware = isHw,
                        isAdaptive = isAdaptive,
                        initDurationMs = initializationDurationMs
                    )
                }

                override fun onDroppedVideoFrames(
                    eventTime: AnalyticsListener.EventTime,
                    droppedFrames: Int,
                    elapsedMs: Long
                ) {
                    // Store in a non-Compose counter so dropping 1 frame never triggers a full-screen recomposition snowball
                    droppedVideoFramesCounter[0] += droppedFrames
                    if (droppedVideoFramesCounter[0] > 40 && hwAccelMode != HardwareAccelMode.SW && activePlayerStreamUrl != null) {
                        mainHandler.post {
                            val targetUrl = activePlayerStreamUrl ?: return@post
                            if (hwAccelMode != HardwareAccelMode.SW && !streamForceSoftwareDecoder.contains(targetUrl)) {
                                streamForceSoftwareDecoder = streamForceSoftwareDecoder + targetUrl
                                hwAccelMode = HardwareAccelMode.SW // software safe mode
                                streamRetryNonce += 1
                                triggerHudBanner("⚙️ تحويل مؤقت إلى فك التشفير البرمجي لمنع التهنيج عند دقة 1080p...")
                            }
                        }
                        droppedVideoFramesCounter[0] = 0
                    }
                }

                override fun onVideoInputFormatChanged(
                    eventTime: AnalyticsListener.EventTime,
                    format: Format,
                    decoderReuseEvaluation: DecoderReuseEvaluation?
                ) {
                    if (format.width > 0 && format.height > 0) {
                        val newRes = "${format.width}×${format.height}"
                        if (newRes != activeVideoResolution) {
                            activeVideoResolution = newRes
                        }
                    }
                    if (format.height > 0 && format.height != activeVideoHeight) {
                        activeVideoHeight = format.height
                    }
                    if (format.bitrate > 0) {
                        activeVideoBitrateBps = format.bitrate
                    }
                }
            })

            val disableForcedMimeForItem = stream.streamUrl in streamDisableForcedMime
            val forceHlsForItem = stream.streamUrl in streamForceHls
            val effectiveMimeForItem = when {
                forceHlsForItem -> MimeTypes.APPLICATION_M3U8
                disableForcedMimeForItem -> null
                else -> stream.mimeType
            }
            val mediaItemBuilder = MediaItem.Builder().setUri(stream.streamUrl)
            if (!effectiveMimeForItem.isNullOrBlank()) {
                mediaItemBuilder.setMimeType(effectiveMimeForItem)
            }

            var initialReadyHandled = false
            var appliedSavedTrackQuality = false
            player.addListener(object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        val newRes = "${videoSize.width}×${videoSize.height}"
                        if (newRes != activeVideoResolution) {
                            activeVideoResolution = newRes
                        }
                        if (videoSize.height != activeVideoHeight) {
                            activeVideoHeight = videoSize.height
                        }
                    }
                }

                override fun onTracksChanged(tracks: Tracks) {
                    var foundText = false
                    var bestLang: String? = null
                    var selectedBitrate = 0
                    var hasAnyVideoTrackGroup = false
                    val extractedVideoTracks = mutableListOf<VideoQualityTrack>()
                    val extractedAudioTracks = mutableListOf<EmbeddedAudioTrack>()
                    val extractedSubtitleTracks = mutableListOf<EmbeddedSubtitleTrack>()

                    tracks.groups.forEachIndexed { groupIndex, group ->
                        if (group.type == C.TRACK_TYPE_VIDEO) {
                            if (group.length > 0) {
                                hasAnyVideoTrackGroup = true
                            }
                            for (i in 0 until group.length) {
                                val fmt = group.getTrackFormat(i)
                                val isSupported = group.isTrackSupported(i)
                                val isSelected = group.isTrackSelected(i)
                                if (isSelected && fmt.bitrate > 0) {
                                    selectedBitrate = fmt.bitrate
                                }
                                if (fmt.width > 0 || fmt.height > 0 || fmt.bitrate > 0) {
                                    extractedVideoTracks.add(
                                        VideoQualityTrack(
                                            id = "${groupIndex}_${i}_${fmt.width}x${fmt.height}_${fmt.bitrate}",
                                            groupIndex = groupIndex,
                                            trackIndex = i,
                                            width = fmt.width,
                                            height = fmt.height,
                                            bitrateBps = fmt.bitrate,
                                            frameRate = fmt.frameRate,
                                            codecs = fmt.codecs,
                                            isSelected = isSelected,
                                            isSupported = isSupported
                                        )
                                    )
                                }
                            }
                        } else if (group.type == C.TRACK_TYPE_AUDIO) {
                            for (i in 0 until group.length) {
                                val fmt = group.getTrackFormat(i)
                                val isSupported = group.isTrackSupported(i)
                                val isSelected = group.isTrackSelected(i)
                                extractedAudioTracks.add(
                                    EmbeddedAudioTrack(
                                        id = "aud_${groupIndex}_${i}_${fmt.language.orEmpty()}_${fmt.codecs.orEmpty()}_${fmt.channelCount}_${fmt.bitrate}",
                                        groupIndex = groupIndex,
                                        trackIndex = i,
                                        label = fmt.label,
                                        languageCode = fmt.language,
                                        channelCount = fmt.channelCount,
                                        sampleRate = fmt.sampleRate,
                                        bitrateBps = fmt.bitrate,
                                        codecs = fmt.codecs,
                                        mimeType = fmt.sampleMimeType,
                                        isSelected = isSelected,
                                        isSupported = isSupported
                                    )
                                )
                            }
                        } else if (group.type == C.TRACK_TYPE_TEXT) {
                            for (i in 0 until group.length) {
                                val fmt = group.getTrackFormat(i)
                                val isSupported = group.isTrackSupported(i)
                                val isSelected = group.isTrackSelected(i)
                                val embeddedSubTrack = EmbeddedSubtitleTrack(
                                    id = "sub_${groupIndex}_${i}_${fmt.language.orEmpty()}_${fmt.label.orEmpty()}_${fmt.sampleMimeType.orEmpty()}",
                                    groupIndex = groupIndex,
                                    trackIndex = i,
                                    label = fmt.label,
                                    languageCode = fmt.language,
                                    mimeType = fmt.sampleMimeType,
                                    isSelected = isSelected,
                                    isSupported = isSupported
                                )
                                extractedSubtitleTracks.add(embeddedSubTrack)
                                if (isSupported) {
                                    foundText = true
                                    val lang = when {
                                        embeddedSubTrack.isArabicTrack -> "ar"
                                        embeddedSubTrack.isEnglishTrack -> "en"
                                        else -> fmt.language
                                    }
                                    if (!lang.isNullOrBlank()) {
                                        if (bestLang == null || lang.startsWith("ar", ignoreCase = true) ||
                                            (lang.startsWith("en", ignoreCase = true) && !bestLang.startsWith("ar", ignoreCase = true))
                                        ) {
                                            bestLang = lang
                                        }
                                    }
                                }
                            }
                        }
                    }

                    availableEmbeddedAudioTracks = extractedAudioTracks
                    availableEmbeddedSubtitleTracks = extractedSubtitleTracks

                    if (selectedEmbeddedAudioTrackId != null &&
                        extractedAudioTracks.none { it.id == selectedEmbeddedAudioTrackId }
                    ) {
                        selectedEmbeddedAudioTrackId = null
                    }
                    if (selectedEmbeddedSubtitleTrackId != null &&
                        extractedSubtitleTracks.none { it.id == selectedEmbeddedSubtitleTrackId }
                    ) {
                        selectedEmbeddedSubtitleTrackId = null
                        embeddedSubtitlesEnabled = false
                        appliedAutoEmbeddedSubtitle = false
                    }

                    // Auto-select embedded audio: Arabic first, fallback to English
                    var effectiveActiveAudio = extractedAudioTracks.firstOrNull { it.isSelected }
                    if (!appliedAutoAudioLanguage && extractedAudioTracks.isNotEmpty()) {
                        val supportedAudio = extractedAudioTracks.filter { it.isSupported }
                        val preferredTrack = supportedAudio.firstOrNull { it.isArabicTrack }
                            ?: supportedAudio.firstOrNull { it.isEnglishTrack }
                        if (preferredTrack != null) {
                            appliedAutoAudioLanguage = true
                            val group = tracks.groups.getOrNull(preferredTrack.groupIndex)
                            if (group != null && group.type == C.TRACK_TYPE_AUDIO) {
                                selectedEmbeddedAudioTrackId = preferredTrack.id
                                effectiveActiveAudio = preferredTrack
                                if (!preferredTrack.isSelected) {
                                    trackSelector.setParameters(
                                        trackSelector.buildUponParameters()
                                            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                                            .setPreferredAudioLanguages("ar", "ara", "arb", "en", "eng")
                                            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                            .setOverrideForType(
                                                TrackSelectionOverride(group.mediaTrackGroup, preferredTrack.trackIndex)
                                            )
                                    )
                                    if (!preferredTrack.isArabicTrack && preferredTrack.isEnglishTrack) {
                                        triggerHudBanner("🔊 تم اختيار الصوت الإنجليزي تلقائياً (العربية غير متوفرة)")
                                    }
                                }
                            }
                        }
                    }

                    // Automatically turn off subtitles whenever active audio is Arabic
                    val activeAudioIsArabic = effectiveActiveAudio?.isArabicTrack == true
                    if (activeAudioIsArabic) {
                        if (!userManuallyEnabledSubsThisStream && !subtitlesAutoDisabledForArabicAudio) {
                            subtitlesAutoDisabledForArabicAudio = true
                            appliedAutoEmbeddedSubtitle = false
                            subtitlesEnabled = false
                            embeddedSubtitlesEnabled = false
                            selectedEmbeddedSubtitleTrackId = null
                            liveAiArabicText = null
                            embeddedCueRawText = null
                            subtitleStatusLabel = "تم إيقاف الترجمة (الصوت بالعربية)"
                            trackSelector.setParameters(
                                trackSelector.buildUponParameters()
                                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            )
                            triggerHudBanner("🔊 الصوت بالعربية — تم إيقاف الترجمة تلقائياً")
                        }
                    } else {
                        if (effectiveActiveAudio != null && subtitlesAutoDisabledForArabicAudio) {
                            subtitlesAutoDisabledForArabicAudio = false
                            appliedAutoEmbeddedSubtitle = false
                            subtitlesEnabled = true
                            subtitleStatusLabel = "تم إعادة تفعيل الترجمة"
                            trackSelector.setParameters(
                                trackSelector.buildUponParameters()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            )
                        }

                        // Priority rule: Auto-select ONLY embedded Arabic subtitles first.
                        // English (or other non-Arabic) embedded subtitles are never shown automatically;
                        // when no embedded Arabic track exists, fall back to online Arabic subtitles.
                        val embeddedArabicSub = extractedSubtitleTracks.firstOrNull { it.isSupported && it.isArabicTrack }
                        if (embeddedArabicSub != null &&
                            !appliedAutoEmbeddedSubtitle &&
                            !userSelectedOnlineSubtitleThisStream &&
                            subtitlesEnabled
                        ) {
                            val subGroup = tracks.groups.getOrNull(embeddedArabicSub.groupIndex)
                            if (subGroup != null && subGroup.type == C.TRACK_TYPE_TEXT) {
                                appliedAutoEmbeddedSubtitle = true
                                embeddedSubtitlesEnabled = true
                                selectedEmbeddedSubtitleTrackId = embeddedArabicSub.id
                                selectedSubtitleTrack = null
                                liveAiArabicText = null
                                embeddedCueRawText = null
                                subtitleStatusLabel = "ترجمة عربية مدمجة (الأولوية عن الأونلاين)"
                                trackSelector.setParameters(
                                    trackSelector.buildUponParameters()
                                        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                        .setPreferredTextLanguages("ar", "ara", "arb")
                                        .setOverrideForType(
                                            TrackSelectionOverride(subGroup.mediaTrackGroup, embeddedArabicSub.trackIndex)
                                        )
                                )
                                triggerHudBanner("💬 تم تفعيل الترجمة العربية المدمجة تلقائياً")
                            }
                        }
                    }

                    // Guard against audio-only streams: only reject when there is NO video track group at all
                    // and never reject a primary main/master.m3u8 playlist prematurely before video tracks parse.
                    val currentTrackUrl = activePlayerStreamUrl ?: sniffedStream?.streamUrl.orEmpty()
                    if (player.playbackState == Player.STATE_READY &&
                        !hasAnyVideoTrackGroup &&
                        extractedAudioTracks.isNotEmpty() &&
                        isUsingNativePlayer &&
                        !NativeStreamSniffer.isPrimaryRousavMainMaster(currentTrackUrl) &&
                        !NativeStreamSniffer.isMainMasterM3u8(currentTrackUrl)
                    ) {
                        val failedUrl = activePlayerStreamUrl ?: sniffedStream?.streamUrl
                        if (!failedUrl.isNullOrBlank()) {
                            failedStreamUrlsForServer = failedStreamUrlsForServer + failedUrl
                        }
                        triggerHudBanner("⚠️ تم استبعاد رابط الصوت — جاري تشغيل رابط الفيديو...")
                        tryNextCandidateOrFailover(failedUrl, "⚠️ استبعاد رابط الصوت — الانتقال إلى")
                        return
                    }

                    val sortedTracks = extractedVideoTracks
                        .sortedWith(
                            compareByDescending<VideoQualityTrack> { it.height }
                                .thenByDescending { it.width }
                                .thenByDescending { it.bitrateBps }
                        )
                        .distinctBy { "${it.width}x${it.height}_${it.bitrateBps / 100_000}" }
                    availableQualityTracks = sortedTracks
                    if (selectedBitrate > 0) {
                        activeVideoBitrateBps = selectedBitrate
                    }

                    // Restore previously saved exact video quality track height once per stream (never override Auto ABR)
                    val targetHeight = preferredQualityHeight
                    if (videoQualityMode != VideoQualityMode.AUTO &&
                        !appliedSavedTrackQuality &&
                        targetHeight > 0 &&
                        sortedTracks.isNotEmpty()
                    ) {
                        val supported = sortedTracks.filter { it.isSupported && it.height > 0 }
                        val matched = supported.firstOrNull { it.height == targetHeight }
                            ?: supported.filter { it.height <= targetHeight }.maxByOrNull { it.height }
                            ?: supported.minByOrNull { kotlin.math.abs(it.height - targetHeight) }
                        if (matched != null) {
                            val group = tracks.groups.getOrNull(matched.groupIndex)
                            if (group != null && group.type == C.TRACK_TYPE_VIDEO) {
                                appliedSavedTrackQuality = true
                                manualQualityTrackId = matched.id
                                trackSelector.setParameters(
                                    trackSelector.buildUponParameters()
                                        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                        .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                                        .setMaxVideoBitrate(Int.MAX_VALUE)
                                        .setForceHighestSupportedBitrate(false)
                                        .setOverrideForType(
                                            TrackSelectionOverride(group.mediaTrackGroup, matched.trackIndex)
                                        )
                                )
                            }
                        }
                    }

                    if (foundText != hasEmbeddedSubtitles) {
                        hasEmbeddedSubtitles = foundText
                    }
                    if (bestLang != embeddedSubtitleLang) {
                        embeddedSubtitleLang = bestLang
                    }
                }

                override fun onCues(cueGroup: CueGroup) {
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
                        if (nextRaw != null) {
                            val posMs = player.currentPosition.coerceAtLeast(0L)
                            embeddedCuePositionMs = posMs
                            if (nextRaw.length >= 4 && !subtitleManager.containsArabicLetters(nextRaw)) {
                                val currentList = recentEnglishAnchors
                                val last = currentList.lastOrNull()
                                recentEnglishAnchors = when {
                                    last != null && nextRaw.length > last.text.length &&
                                        nextRaw.startsWith(last.text, ignoreCase = true) ->
                                        currentList.dropLast(1) + SpokenAnchor(last.positionMs, nextRaw)
                                    last != null && last.text.equals(nextRaw, ignoreCase = true) ->
                                        currentList
                                    else ->
                                        (currentList + SpokenAnchor(posMs, nextRaw)).takeLast(6)
                                }
                            }
                        }
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    val buffering = playbackState == Player.STATE_BUFFERING
                    if (buffering != nativeIsBuffering) {
                        nativeIsBuffering = buffering
                    }
                    if (playbackState == Player.STATE_ENDED) {
                        if (isTv && !hasTriggeredAutoNext) {
                            hasTriggeredAutoNext = true
                            episode += 1
                            triggerHudBanner("⏭️ انتهت الحلقة — الانتقال تلقائياً إلى الحلقة $episode")
                        }
                    }
                    if (playbackState == Player.STATE_READY) {
                        val currentUrl = activePlayerStreamUrl ?: sniffedStream?.streamUrl.orEmpty()
                        if (!NativeStreamSniffer.isPrimaryRousavMainMaster(currentUrl)) {
                            val waitingPrimaryRousav = discoveredStreams.firstOrNull {
                                NativeStreamSniffer.isPrimaryRousavMainMaster(it.streamUrl) &&
                                    it.streamUrl !in failedStreamUrlsForServer &&
                                    NativeStreamSniffer.isAllowedDiscoveredStream(it.streamUrl, discoveredStreams, currentIsVidlyProActive, failedStreamUrlsForServer)
                            }
                            if (waitingPrimaryRousav != null) {
                                nativePlaybackStarted = false
                                sniffedStream = waitingPrimaryRousav
                                return
                            }
                        }
                        if (!NativeStreamSniffer.isMainMasterM3u8(currentUrl)) {
                            val waitingMainMaster = discoveredStreams.firstOrNull {
                                NativeStreamSniffer.isMainMasterM3u8(it.streamUrl) &&
                                    it.streamUrl !in failedStreamUrlsForServer &&
                                    NativeStreamSniffer.isAllowedDiscoveredStream(it.streamUrl, discoveredStreams, currentIsVidlyProActive, failedStreamUrlsForServer)
                            }
                            if (waitingMainMaster != null) {
                                nativePlaybackStarted = false
                                sniffedStream = waitingMainMaster
                                return
                            }
                        }
                        if (!NativeStreamSniffer.isMasterM3u8(currentUrl) && !NativeStreamSniffer.isMainMasterM3u8(currentUrl)) {
                            val waitingMaster = discoveredStreams.firstOrNull {
                                NativeStreamSniffer.isMasterM3u8(it.streamUrl) &&
                                    it.streamUrl !in failedStreamUrlsForServer &&
                                    NativeStreamSniffer.isAllowedDiscoveredStream(it.streamUrl, discoveredStreams, currentIsVidlyProActive, failedStreamUrlsForServer)
                            }
                            if (waitingMaster != null) {
                                nativePlaybackStarted = false
                                sniffedStream = waitingMaster
                                return
                            }
                        }
                        if (!nativePlaybackStarted) {
                            nativePlaybackStarted = true
                            // Fully unload the hidden embed WebView once ExoPlayer is confirmed ready
                            // so cross-origin iframes cannot keep buffering or fighting for HW decoders.
                            pauseBackgroundWebView(
                                webViewInstance,
                                blankPage = false
                            )
                        }
                        val dur = player.duration.coerceAtLeast(0L)
                        if (dur != nativeDurationMs) {
                            nativeDurationMs = dur
                        }
                        if (isLoading) {
                            isLoading = false
                        }
                        autoSwitchAttempts = 0
                        if (pendingModeSwitchPosMs >= 3_000L) {
                            val targetPos = if (dur > 0L) pendingModeSwitchPosMs.coerceAtMost(dur) else pendingModeSwitchPosMs
                            player.seekTo(targetPos)
                            playbackPosMs = targetPos
                            hasAppliedInitialSeek = true
                            pendingModeSwitchPosMs = 0L
                            player.playWhenReady = true
                            player.play()
                            initialReadyHandled = true
                        } else if (!hasAppliedInitialSeek && initialPositionMs >= 3_000L) {
                            val canResume = dur <= 0L || initialPositionMs < (dur * 0.95f).toLong()
                            if (canResume) {
                                player.seekTo(initialPositionMs)
                                playbackPosMs = initialPositionMs
                                triggerHudBanner("▶️ متابعة المشاهدة من ${formatDurationMs(initialPositionMs)}")
                            }
                            hasAppliedInitialSeek = true
                        }
                        if (!initialReadyHandled) {
                            initialReadyHandled = true
                            player.playWhenReady = true
                            player.play()
                        }
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    isVideoPlaying = isPlaying
                    if (isPlaying) {
                        nativePlaybackStarted = true
                    } else if (tmdbId > 0) {
                        val pos = player.currentPosition.coerceAtLeast(0L)
                        if (pos >= 3_000L && kotlin.math.abs(pos - lastSavedPositionMs) >= 1_000L) {
                            lastSavedPositionMs = pos
                            onSaveProgress(season, episode, pos, player.duration.coerceAtLeast(0L), currentServer.id)
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    val code = error.errorCode
                    val intendedPos = (pendingSeekTargetMs ?: player.currentPosition.coerceAtLeast(0L))
                        .coerceAtLeast(playbackPosMs)

                    // Recover inline if a seek temporarily landed past a live/range window instead of jumping back to 0:00
                    if (code == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW ||
                        code == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
                    ) {
                        val dur = player.duration
                        val safeTarget = if (dur > 0L) intendedPos.coerceIn(0L, (dur - 2_000L).coerceAtLeast(0L)) else 0L
                        pendingSeekTargetMs = safeTarget.takeIf { it > 0L }
                        pendingSeekSetAtMs = SystemClock.elapsedRealtime()
                        player.seekTo(safeTarget)
                        player.prepare()
                        player.playWhenReady = true
                        player.play()
                        return
                    }

                    // Preserve the user's current/sought timestamp if another stream on the same server recovers
                    if (intendedPos >= 3_000L) {
                        pendingModeSwitchPosMs = intendedPos
                    }
                    pendingSeekTargetMs = null
                    pendingSeekRetried = false

                    val failedUrl = stream.streamUrl
                    val currentStreamSnapshot = stream
                    if (!failedUrl.isNullOrBlank()) {
                        // Find underlying HTTP status code if present
                        var cause: Throwable? = error.cause
                        var httpStatusCode: Int? = null
                        var depth = 0
                        while (cause != null && depth < 8) {
                            if (cause is HttpDataSource.InvalidResponseCodeException) {
                                httpStatusCode = cause.responseCode
                                break
                            }
                            cause = cause.cause
                            depth++
                        }

                        fun findNextDistinctHeaderLevel(fromLevel: Int, maxLevel: Int): Int? {
                            val currentMap = NativeStreamSniffer.buildRequestHeaders(
                                stream = currentStreamSnapshot,
                                headerFallbackLevel = fromLevel,
                                cookieHeader = if (fromLevel == 0) cookieHeader else null,
                                fallbackChromeUa = STANDARD_CHROME_UA
                            )
                            for (candidate in (fromLevel + 1)..maxLevel) {
                                val nextMap = NativeStreamSniffer.buildRequestHeaders(
                                    stream = currentStreamSnapshot,
                                    headerFallbackLevel = candidate,
                                    cookieHeader = null,
                                    fallbackChromeUa = STANDARD_CHROME_UA
                                )
                                if (nextMap != currentMap) {
                                    return candidate
                                }
                            }
                            return null
                        }

                        val currentHeaderLevel = streamHeaderFallbackLevel[failedUrl] ?: 0
                        val isDefinitiveNotFound = httpStatusCode == 404 || httpStatusCode == 410
                        val isHeaderSensitiveError = !isDefinitiveNotFound && (
                            httpStatusCode in setOf(400, 401, 403, 405, 406, 412, 415, 418, 429, 451, 500, 502, 503, 520, 521, 522, 524) ||
                                code == PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE
                            )

                        // 1. Retry with next distinct header strategy (Referer-only, Fetch-Metadata Origin, self-origin, bare)
                        if (isHeaderSensitiveError) {
                            val nextLevel = findNextDistinctHeaderLevel(
                                fromLevel = currentHeaderLevel,
                                maxLevel = NativeStreamSniffer.MAX_HEADER_FALLBACK_LEVEL
                            )
                            if (nextLevel != null) {
                                sessionCookieJar.clear()
                                streamHeaderFallbackLevel = streamHeaderFallbackLevel + (failedUrl to nextLevel)
                                nativePlaybackStarted = false
                                nativeIsBuffering = true
                                streamRetryNonce += 1
                                triggerHudBanner("🔄 إعادة تشغيل الرابط بترويسة بديلة...")
                                return
                            }
                        }

                        // 2. Recover container/manifest format mismatches (chunkless HLS -> auto-detect -> force HLS -> anti-bot header retry)
                        val isParsingError = code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                            code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
                            code == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ||
                            code == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED
                        if (isParsingError && !isDefinitiveNotFound) {
                            if (effectiveMimeForItem == MimeTypes.APPLICATION_M3U8 && failedUrl !in streamDisableChunklessHls) {
                                streamDisableChunklessHls = streamDisableChunklessHls + failedUrl
                                nativePlaybackStarted = false
                                nativeIsBuffering = true
                                streamRetryNonce += 1
                                triggerHudBanner("🔄 إعادة قراءة قائمة البث بوضع متوافق...")
                                return
                            }
                            if (failedUrl !in streamDisableForcedMime && !currentStreamSnapshot.mimeType.isNullOrBlank()) {
                                streamDisableForcedMime = streamDisableForcedMime + failedUrl
                                nativePlaybackStarted = false
                                nativeIsBuffering = true
                                streamRetryNonce += 1
                                triggerHudBanner("🔄 إعادة فحص صيغة رابط البث...")
                                return
                            }
                            if (effectiveMimeForItem != MimeTypes.APPLICATION_M3U8 && failedUrl !in streamForceHls) {
                                streamForceHls = streamForceHls + failedUrl
                                streamDisableChunklessHls = streamDisableChunklessHls + failedUrl
                                nativePlaybackStarted = false
                                nativeIsBuffering = true
                                streamRetryNonce += 1
                                triggerHudBanner("🔄 تجربة تشغيل الرابط كبث HLS...")
                                return
                            }
                            // Some CDNs return HTTP 200 HTML challenge pages when Origin/Cookie/UA is rejected
                            val nextChallengeLevel = findNextDistinctHeaderLevel(
                                fromLevel = currentHeaderLevel,
                                maxLevel = 2
                            )
                            if (nextChallengeLevel != null) {
                                sessionCookieJar.clear()
                                streamHeaderFallbackLevel = streamHeaderFallbackLevel + (failedUrl to nextChallengeLevel)
                                streamDisableForcedMime = streamDisableForcedMime - failedUrl
                                streamForceHls = streamForceHls - failedUrl
                                nativePlaybackStarted = false
                                nativeIsBuffering = true
                                streamRetryNonce += 1
                                triggerHudBanner("🔄 إعادة التحقق من الرابط بترويسة بديلة...")
                                return
                            }
                        }

                        // 3. Retry with software decoder when HW codec rejects stream profile/level
                        val isDecoderError = code == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                            code == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                            code == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
                            code == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES
                        if (isDecoderError &&
                            !hwAccelMode.preferSoftwareCodec &&
                            failedUrl !in streamForceSoftwareDecoder
                        ) {
                            streamForceSoftwareDecoder = streamForceSoftwareDecoder + failedUrl
                            nativePlaybackStarted = false
                            nativeIsBuffering = true
                            streamRetryNonce += 1
                            triggerHudBanner("🔄 إعادة تشغيل الرابط بترميز متوافق...")
                            return
                        }
                    }

                    // Before abandoning the server, exhaust all untried captured streams and retry/reload once.
                    tryNextCandidateOrFailover(
                        failedUrl = failedUrl,
                        confirmBannerPrefix = "⚠️ تم التأكد من عدم عمل رابط السيرفر — انتقال تلقائي إلى:"
                    )
                }
            })

            val mediaItem = mediaItemBuilder.build()
            val mediaSource = when {
                effectiveMimeForItem == MimeTypes.APPLICATION_M3U8 ->
                    HlsMediaSource.Factory(dataSourceFactory)
                        .setAllowChunklessPreparation(fastStartPlan.allowChunklessPreparation)
                        .setLoadErrorHandlingPolicy(loadErrorPolicy)
                        .createMediaSource(mediaItem)
                effectiveMimeForItem == MimeTypes.VIDEO_MP4 ||
                    effectiveMimeForItem == MimeTypes.VIDEO_MATROSKA ||
                    effectiveMimeForItem == MimeTypes.VIDEO_WEBM ->
                    ProgressiveMediaSource.Factory(dataSourceFactory, extractorsFactory)
                        .setContinueLoadingCheckIntervalBytes(512 * 1024)
                        .setLoadErrorHandlingPolicy(loadErrorPolicy)
                        .createMediaSource(mediaItem)
                else ->
                    mediaSourceFactory.createMediaSource(mediaItem)
            }

            val started = runCatching {
                player.setMediaSource(mediaSource)
                player.playWhenReady = true
                player.prepare()
            }.isSuccess
            if (started) {
                exoPlayerInstance = player
                nativePlayerView?.player = player
            } else {
                runCatching {
                    player.stop()
                    player.clearMediaItems()
                    player.clearVideoSurface()
                    player.release()
                }
                tryNextCandidateOrFailover(
                    failedUrl = stream.streamUrl,
                    confirmBannerPrefix = "⚠️ تعذر بدء تشغيل الرابط — انتقال تلقائي إلى:"
                )
                return@LaunchedEffect
            }
        } else if (!preferBuiltInPlayer) {
            preferBuiltInPlayer = true
            webFallbackRevealed = false
        }
    }

    // After ExoPlayer is playing steadily, blank the hidden WebView page so cross-origin iframes
    // stop competing for network bandwidth, CPU/GPU, and hardware video decoders during 1440x1080/2K playback.
    LaunchedEffect(nativePlaybackStarted, isUsingNativePlayer, activePlayerStreamUrl) {
        if (nativePlaybackStarted && isUsingNativePlayer) {
            val isMaster = NativeStreamSniffer.isMasterM3u8(activePlayerStreamUrl.orEmpty())
            delay(if (isMaster) 2_000L else 6_000L)
            if (nativePlaybackStarted && isUsingNativePlayer) {
                pauseBackgroundWebView(webViewInstance, blankPage = true)
            }
        }
    }

    // Debounce buffering overlay so brief micro-buffers never flash a harsh cover over active video
    LaunchedEffect(nativeIsBuffering, isUsingNativePlayer) {
        if (nativeIsBuffering && isUsingNativePlayer) {
            delay(450L)
            showBufferingOverlay = true
        } else {
            showBufferingOverlay = false
        }
    }

    // Poll ExoPlayer with zero unnecessary full-screen recompositions while controls are hidden
    LaunchedEffect(isUsingNativePlayer, exoPlayerInstance, season, episode, currentServer.id) {
        var lastEmittedPosMs = -1L
        while (isUsingNativePlayer && exoPlayerInstance != null) {
            val player = exoPlayerInstance
            if (player != null) {
                val pos = player.currentPosition.coerceAtLeast(0L)
                if (audioCaptureProcessor.captureEnabled) {
                    audioCaptureProcessor.updatePlaybackAnchor(pos, player.isPlaying)
                }
                val dur = player.duration
                if (dur > 0L && dur != nativeDurationMs) {
                    nativeDurationMs = dur
                }
                if (!hasBridgeTime) {
                    hasBridgeTime = true
                }
                val activeCueText = if (subtitlesEnabled && subtitleCues.isNotEmpty()) {
                    SubtitleParser.findActiveCue(subtitleCues, (pos + subtitleOffsetMs).coerceAtLeast(0L))?.text
                } else {
                    null
                }
                if (activeCueText != activeOnlineCueText) {
                    activeOnlineCueText = activeCueText
                }
                val activeSeekTarget = pendingSeekTargetMs
                val seekAgeMs = if (activeSeekTarget != null) SystemClock.elapsedRealtime() - pendingSeekSetAtMs else Long.MAX_VALUE
                if (activeSeekTarget != null) {
                    val arrivedNearTarget = kotlin.math.abs(pos - activeSeekTarget) <= 3_500L
                    val snappedBackToStart = activeSeekTarget >= 10_000L &&
                        pos < 3_000L &&
                        player.playbackState == Player.STATE_READY &&
                        !player.isLoading &&
                        seekAgeMs >= 900L

                    if (arrivedNearTarget) {
                        pendingSeekTargetMs = null
                        pendingSeekRetried = false
                    } else if (snappedBackToStart) {
                        if (!pendingSeekRetried) {
                            // Retry once in case the server dropped the first byte-range seek handshake
                            pendingSeekRetried = true
                            pendingSeekSetAtMs = SystemClock.elapsedRealtime()
                            player.seekTo(activeSeekTarget)
                            playbackPosMs = activeSeekTarget
                        } else {
                            pendingSeekTargetMs = null
                            pendingSeekRetried = false
                            playbackPosMs = pos
                            triggerHudBanner("⚠️ هذا السيرفر لا يدعم التقديم على هذا الرابط — جرّب سيرفراً آخر")
                        }
                    } else if (seekAgeMs >= 4_500L) {
                        pendingSeekTargetMs = null
                        pendingSeekRetried = false
                    }
                }

                val holdPendingSeekUi = pendingSeekTargetMs != null &&
                    (SystemClock.elapsedRealtime() - pendingSeekSetAtMs) < 4_500L

                if (!holdPendingSeekUi) {
                    if (showControls && (lastEmittedPosMs < 0L || kotlin.math.abs(pos - lastEmittedPosMs) >= 400L)) {
                        playbackPosMs = pos
                        lastEmittedPosMs = pos
                    } else if (lastEmittedPosMs < 0L) {
                        playbackPosMs = pos
                        lastEmittedPosMs = pos
                    }
                }
                if (tmdbId > 0 && pos >= 3_000L && kotlin.math.abs(pos - lastSavedPositionMs) >= 20_000L) {
                    lastSavedPositionMs = pos
                    onSaveProgress(season, episode, pos, nativeDurationMs, currentServer.id)
                }
                if (isTv && !hasTriggeredAutoNext && nativeDurationMs > 5000L && pos >= nativeDurationMs - 1500L) {
                    hasTriggeredAutoNext = true
                    episode += 1
                    triggerHudBanner("⏭️ انتهت الحلقة — الانتقال تلقائياً إلى الحلقة $episode")
                }
            }
            val pollDelayMs = when {
                showControls -> 250L
                subtitlesEnabled && subtitleCues.isNotEmpty() -> 350L
                else -> 750L
            }
            delay(pollDelayMs)
        }
    }

    fun applyZoomToPlayerView(pv: PlayerView, mode: VideoZoomMode) {
        pv.resizeMode = mode.resizeMode
        val surface = pv.videoSurfaceView ?: pv
        surface.scaleX = mode.scaleFactor
        surface.scaleY = mode.scaleFactor
    }

    fun cycleVideoZoom() {
        zoomMode = zoomMode.next()
        nativePlayerView?.let { applyZoomToPlayerView(it, zoomMode) }
        triggerHudBanner("🔍 زوم الفيديو: ${zoomMode.labelAr}")
    }

    fun switchServer(delta: Int) {
        val total = orderedServers.size
        val currentPos = exoPlayerInstance?.currentPosition?.coerceAtLeast(0L) ?: playbackPosMs
        if (tmdbId > 0 && currentPos >= 3_000L) {
            onSaveProgress(season, episode, currentPos, nativeDurationMs, currentServer.id)
        }
        serverIndex = (serverIndex + delta + total) % total
        autoSwitchAttempts = 0
        resetServerVerificationState()
        currentServerAttemptStartedAtMs = SystemClock.elapsedRealtime()
        val newServer = orderedServers[serverIndex]
        triggerHudBanner("📺 سيرفر [${serverIndex + 1}/$total]: ${newServer.name}")
        isLoading = true
        hasBridgeTime = false
        isUsingNativePlayer = false
        nativePlaybackStarted = false
        nativeIsBuffering = false
        showBufferingOverlay = false
        webFallbackRevealed = false
        sniffedStream = null
        mediaCodecDecoder.reset()
        resumeBackgroundWebView(webViewInstance)
    }

    fun cycleHdrPreset() {
        hdrPreset = hdrPreset.next()
        if (!isUsingNativePlayer) {
            webViewInstance?.let { HdrColorEngine.applyToWebView(it, hdrPreset) }
        }
        nativePlayerView?.let { pv -> HdrColorEngine.applyToView(pv.videoSurfaceView ?: pv, hdrPreset) }
        triggerHudBanner("🎨 نمط التباين والألوان (GPU): ${hdrPreset.titleAr}")
    }

    fun cycleHardwareAccel() {
        val nextMode = hwAccelMode.next()
        val currentPos = exoPlayerInstance?.currentPosition?.coerceAtLeast(0L) ?: playbackPosMs
        if (isUsingNativePlayer && currentPos >= 3_000L) {
            pendingModeSwitchPosMs = currentPos
        }
        mediaCodecDecoder.reset()
        activeVideoDecoderName = null
        activeVideoDecoderIsHardware = null
        activeVideoDecoderIsAdaptive = false
        droppedVideoFramesCounter[0] = 0
        hwAccelMode = nextMode
        onSaveHwAccelMode(nextMode.name)
        triggerHudBanner("⚡ محرك الترميز: ${nextMode.labelAr}")
    }

    fun applyQualityMode(mode: VideoQualityMode) {
        videoQualityMode = mode
        preferredQualityHeight = 0
        manualQualityTrackId = null
        onSaveVideoQualityMode(mode.name)
        onSavePreferredQualityHeight(0)
        val selector = exoPlayerInstance?.trackSelector as? DefaultTrackSelector
        selector?.setParameters(
            selector.buildUponParameters()
                .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                .setMaxVideoSize(mode.maxWidth, mode.maxHeight)
                .setMaxVideoBitrate(Int.MAX_VALUE)
                .setForceHighestSupportedBitrate(mode.forceHighest)
        )
        triggerHudBanner("📶 تم حفظ الجودة: ${mode.labelAr}")
    }

    fun applySpecificQualityTrack(track: VideoQualityTrack?) {
        val player = exoPlayerInstance
        val selector = player?.trackSelector as? DefaultTrackSelector
        if (track == null) {
            videoQualityMode = VideoQualityMode.AUTO
            preferredQualityHeight = 0
            manualQualityTrackId = null
            onSaveVideoQualityMode(VideoQualityMode.AUTO.name)
            onSavePreferredQualityHeight(0)
            selector?.setParameters(
                selector.buildUponParameters()
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .setMaxVideoSize(VideoQualityMode.AUTO.maxWidth, VideoQualityMode.AUTO.maxHeight)
                    .setMaxVideoBitrate(Int.MAX_VALUE)
                    .setForceHighestSupportedBitrate(VideoQualityMode.AUTO.forceHighest)
            )
            triggerHudBanner("📶 تم حفظ الجودة التلقائية (Auto ABR)")
            return
        }
        val group = player?.currentTracks?.groups?.getOrNull(track.groupIndex)
        if (group != null && group.type == C.TRACK_TYPE_VIDEO && selector != null) {
            manualQualityTrackId = track.id
            if (track.height > 0) {
                preferredQualityHeight = track.height
                onSavePreferredQualityHeight(track.height)
            }
            val mappedMode = when {
                track.height >= 2000 || track.width >= 3500 -> VideoQualityMode.HIGHEST
                track.height >= 1400 || track.width >= 2500 -> VideoQualityMode.QHD_1440
                track.height >= 1000 || track.width >= 1800 -> VideoQualityMode.HD_1080
                track.height >= 680 || track.width >= 1200 -> VideoQualityMode.HD_720
                track.height >= 460 || track.width >= 800 -> VideoQualityMode.SD_480
                else -> videoQualityMode
            }
            videoQualityMode = mappedMode
            onSaveVideoQualityMode(mappedMode.name)
            selector.setParameters(
                selector.buildUponParameters()
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                    .setMaxVideoBitrate(Int.MAX_VALUE)
                    .setForceHighestSupportedBitrate(false)
                    .setOverrideForType(
                        TrackSelectionOverride(group.mediaTrackGroup, track.trackIndex)
                    )
            )
            triggerHudBanner("📶 تم حفظ الجودة: ${track.tierLabel}")
        }
    }

    fun switchToDiscoveredStream(stream: SniffedStream) {
        if (currentIsVidlyProActive &&
            !NativeStreamSniffer.isAllowedDiscoveredStream(
                streamUrl = stream.streamUrl,
                discoveredStreams = discoveredStreams,
                vidlyProOnly = true,
                failedUrls = failedStreamUrlsForServer
            )
        ) {
            showStreamQualityModal = false
            triggerHudBanner("⚠️ في Vidly Pro يتم تشغيل روابط البث المكتشفة فقط")
            return
        }
        if (sniffedStream?.streamUrl == stream.streamUrl) {
            showStreamQualityModal = false
            return
        }
        val currentPos = exoPlayerInstance?.currentPosition?.coerceAtLeast(0L) ?: playbackPosMs
        if (isUsingNativePlayer && currentPos >= 3_000L) {
            pendingModeSwitchPosMs = currentPos
        }
        availableQualityTracks = emptyList()
        manualQualityTrackId = null
        availableEmbeddedAudioTracks = emptyList()
        availableEmbeddedSubtitleTracks = emptyList()
        selectedEmbeddedAudioTrackId = null
        selectedEmbeddedSubtitleTrackId = null
        embeddedSubtitlesEnabled = false
        appliedAutoAudioLanguage = false
        appliedAutoEmbeddedSubtitle = false
        userSelectedOnlineSubtitleThisStream = false
        userManuallyEnabledSubsThisStream = false
        if (subtitlesAutoDisabledForArabicAudio) {
            subtitlesEnabled = true
            subtitlesAutoDisabledForArabicAudio = false
        }
        (exoPlayerInstance?.trackSelector as? DefaultTrackSelector)?.let { selector ->
            selector.setParameters(
                selector.buildUponParameters()
                    .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setPreferredAudioLanguages("ar", "ara", "arb", "en", "eng")
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            )
        }
        activeVideoBitrateBps = 0
        activeVideoResolution = null
        activeVideoHeight = 0
        nativePlaybackStarted = false
        sniffedStream = stream
        showStreamQualityModal = false
        val proto = formatStreamProtocolBadge(stream.streamUrl, stream.mimeType)
        triggerHudBanner("📡 تم التبديل إلى بث $proto")
    }

    fun selectEmbeddedAudioTrack(track: EmbeddedAudioTrack?) {
        val player = exoPlayerInstance
        val selector = player?.trackSelector as? DefaultTrackSelector
        if (track == null) {
            selectedEmbeddedAudioTrackId = null
            appliedAutoAudioLanguage = false
            appliedAutoEmbeddedSubtitle = false
            userSelectedOnlineSubtitleThisStream = false
            userManuallyEnabledSubsThisStream = false
            selector?.setParameters(
                selector.buildUponParameters()
                    .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                    .setPreferredAudioLanguages("ar", "ara", "arb", "en", "eng")
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            )
            triggerHudBanner("🔊 الصوت تلقائي (العربية أولاً ثم الإنجليزية)")
            return
        }
        val group = player?.currentTracks?.groups?.getOrNull(track.groupIndex)
        if (group != null && group.type == C.TRACK_TYPE_AUDIO && selector != null) {
            selectedEmbeddedAudioTrackId = track.id
            appliedAutoAudioLanguage = true
            var paramsBuilder = selector.buildUponParameters()
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                .setOverrideForType(
                    TrackSelectionOverride(group.mediaTrackGroup, track.trackIndex)
                )

            if (track.isArabicTrack) {
                userManuallyEnabledSubsThisStream = false
                appliedAutoEmbeddedSubtitle = false
                subtitlesAutoDisabledForArabicAudio = true
                subtitlesEnabled = false
                embeddedSubtitlesEnabled = false
                selectedEmbeddedSubtitleTrackId = null
                liveAiArabicText = null
                embeddedCueRawText = null
                subtitleStatusLabel = "تم إيقاف الترجمة (الصوت بالعربية)"
                paramsBuilder = paramsBuilder
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                selector.setParameters(paramsBuilder)
                triggerHudBanner("🔊 الصوت بالعربية — تم إيقاف الترجمة تلقائياً")
            } else {
                if (subtitlesAutoDisabledForArabicAudio) {
                    subtitlesAutoDisabledForArabicAudio = false
                    appliedAutoEmbeddedSubtitle = false
                    subtitlesEnabled = true
                    paramsBuilder = paramsBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)

                    val embeddedArabicSub = availableEmbeddedSubtitleTracks.firstOrNull { it.isSupported && it.isArabicTrack }
                    val subGroup = embeddedArabicSub?.let { player.currentTracks.groups.getOrNull(it.groupIndex) }
                    if (embeddedArabicSub != null && subGroup != null && subGroup.type == C.TRACK_TYPE_TEXT && !userSelectedOnlineSubtitleThisStream) {
                        appliedAutoEmbeddedSubtitle = true
                        embeddedSubtitlesEnabled = true
                        selectedEmbeddedSubtitleTrackId = embeddedArabicSub.id
                        selectedSubtitleTrack = null
                        liveAiArabicText = null
                        embeddedCueRawText = null
                        subtitleStatusLabel = "ترجمة عربية مدمجة (الأولوية عن الأونلاين)"
                        paramsBuilder = paramsBuilder
                            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                            .setPreferredTextLanguages("ar", "ara", "arb")
                            .setOverrideForType(
                                TrackSelectionOverride(subGroup.mediaTrackGroup, embeddedArabicSub.trackIndex)
                            )
                    } else {
                        subtitleStatusLabel = "تم إعادة تفعيل الترجمة العربية"
                    }
                }
                selector.setParameters(paramsBuilder)
                triggerHudBanner("🔊 تم اختيار الصوت: ${track.displayTitle}")
            }
        }
    }

    fun selectEmbeddedSubtitleTrack(track: EmbeddedSubtitleTrack?) {
        val player = exoPlayerInstance
        val selector = player?.trackSelector as? DefaultTrackSelector
        if (track == null) {
            appliedAutoEmbeddedSubtitle = true
            embeddedSubtitlesEnabled = false
            selectedEmbeddedSubtitleTrackId = null
            embeddedCueRawText = null
            liveAiArabicText = null
            selector?.setParameters(
                selector.buildUponParameters()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            )
            triggerHudBanner("💬 تم إيقاف الترجمة المدمجة")
            return
        }
        val group = player?.currentTracks?.groups?.getOrNull(track.groupIndex)
        if (group != null && group.type == C.TRACK_TYPE_TEXT && selector != null) {
            appliedAutoEmbeddedSubtitle = true
            userSelectedOnlineSubtitleThisStream = false
            userManuallyEnabledSubsThisStream = true
            subtitlesAutoDisabledForArabicAudio = false
            subtitlesEnabled = true
            embeddedSubtitlesEnabled = true
            selectedEmbeddedSubtitleTrackId = track.id
            selectedSubtitleTrack = null
            embeddedCueRawText = null
            liveAiArabicText = null
            subtitleStatusLabel = "ترجمة مدمجة: ${track.displayTitle}"
            selector.setParameters(
                selector.buildUponParameters()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .setOverrideForType(
                        TrackSelectionOverride(group.mediaTrackGroup, track.trackIndex)
                    )
            )
            triggerHudBanner("💬 ترجمة مدمجة: ${track.displayTitle}")
        }
    }

    fun cycleVideoQuality() {
        applyQualityMode(videoQualityMode.next())
    }

    fun toggleServerAuto() {
        autoServerEnabled = !autoServerEnabled
        triggerHudBanner(
            if (autoServerEnabled) {
                "🔄 التبديل التلقائي للسيرفر (Server Auto): مفعّل"
            } else {
                "🔒 التبديل التلقائي للسيرفر (Server Auto): متوقف"
            }
        )
    }

    fun toggleBuiltInVsWebMode() {
        preferBuiltInPlayer = true
        if (sniffedStream != null) {
            webFallbackRevealed = false
            triggerHudBanner("🎬 المشغل المدمج مفعل")
        } else {
            resumeBackgroundWebView(webViewInstance)
            webViewInstance?.reload()
            triggerHudBanner("🎬 المشغل المدمج مفعل")
        }
    }

    fun seekNativeTo(targetMs: Long, bannerLabel: String? = null) {
        val player = exoPlayerInstance ?: return
        if (!isUsingNativePlayer) return
        val knownDur = player.duration.takeIf { it > 0L } ?: nativeDurationMs.takeIf { it > 0L }
        val target = if (knownDur != null && knownDur > 0L) {
            targetMs.coerceIn(0L, (knownDur - 500L).coerceAtLeast(0L))
        } else {
            targetMs.coerceAtLeast(0L)
        }
        pendingSeekTargetMs = target
        pendingSeekSetAtMs = SystemClock.elapsedRealtime()
        pendingSeekRetried = false
        audioCaptureProcessor.updatePlaybackAnchor(target, player.isPlaying)
        audioCaptureProcessor.clear()
        recentEnglishAnchors = emptyList()
        pendingSmartSync = false
        isSmartSyncActive = false
        smartSyncAttempts = 0
        isAiSyncing = false
        playbackPosMs = target
        player.seekTo(target)
        if (player.playbackState == Player.STATE_ENDED) {
            player.playWhenReady = true
            player.play()
        }
        if (!bannerLabel.isNullOrBlank()) {
            triggerHudBanner(bannerLabel)
        }
    }

    fun seekNativeBy(deltaMs: Long) {
        val player = exoPlayerInstance ?: return
        if (!isUsingNativePlayer) return
        val basePos = pendingSeekTargetMs ?: player.currentPosition.coerceAtLeast(0L)
        seekNativeTo(basePos + deltaMs, bannerLabel = null)
    }

    fun togglePlayPause() {
        if (isUsingNativePlayer) {
            val player = exoPlayerInstance ?: return
            val willPlay = !player.isPlaying
            if (willPlay) player.play() else player.pause()
            isVideoPlaying = willPlay
        } else {
            isVideoPlaying = !isVideoPlaying
            webViewInstance?.evaluateJavascript(
                "(function(){ const v=document.querySelector('video'); if(v){ if(v.paused) v.play(); else v.pause(); } })();",
                null
            )
        }
    }

    // Reset track list when episode/title changes
    LaunchedEffect(tmdbId, isTv, season, episode) {
        availableSubtitleTracks = emptyList()
        activeVideoResolution = null
        activeVideoHeight = 0
        selectedSubtitleTrack = null
        subtitlesEnabled = true
        embeddedSubtitlesEnabled = false
        selectedEmbeddedSubtitleTrackId = null
        selectedEmbeddedAudioTrackId = null
        appliedAutoAudioLanguage = false
        appliedAutoEmbeddedSubtitle = false
        userSelectedOnlineSubtitleThisStream = false
        userManuallyEnabledSubsThisStream = false
        subtitlesAutoDisabledForArabicAudio = false
        liveAiArabicText = null
        liveAiError = null
        embeddedCueRawText = null
        previousEmbeddedCueRawText = null
        recentEnglishAnchors = emptyList()
        audioCaptureProcessor.clear()
        pendingSmartSync = false
        isSmartSyncActive = false
        smartSyncAttempts = 0
        isAiSyncing = false
        isAiPickingBestSubtitle = false
        skipNextTrackReloadKey = null
        userForcedAiTranslation = false
    }

    // Load Mandatory / Selected Arabic Subtitles automatically (fast native Arabic first; Gemini AI on fallback or explicit AI selection)
    LaunchedEffect(tmdbId, isTv, season, episode, subtitleReloadTrigger, selectedSubtitleTrack, userForcedAiTranslation) {
        if (tmdbId <= 0) {
            subtitleState = SubtitleLoadState.Unavailable("بث مخصص بدون معرف ترجمة")
            subtitleStatusLabel = "بث مخصص بدون معرف ترجمة"
            return@LaunchedEffect
        }
        val currentSelected = selectedSubtitleTrack
        if (currentSelected != null) {
            val currentKey = "${currentSelected.id}|${currentSelected.url}"
            if (skipNextTrackReloadKey == currentKey) {
                skipNextTrackReloadKey = null
                return@LaunchedEffect
            }
        }
        if (currentSelected?.isEmbeddedStream != true) {
            subtitleCues = emptyList()
            activeOnlineCueText = null
        }
        val positionProvider = {
            (exoPlayerInstance?.currentPosition ?: playbackPosMs).coerceAtLeast(initialPositionMs)
        }
        val flow = if (currentSelected != null) {
            subtitleManager.loadSpecificSubtitleTrack(
                tmdbId = tmdbId,
                isTv = isTv,
                season = season,
                episode = episode,
                track = currentSelected,
                priorityPositionProvider = positionProvider
            )
        } else {
            subtitleManager.loadMandatoryArabicSubtitles(
                tmdbId = tmdbId,
                isTv = isTv,
                season = season,
                episode = episode,
                forceRefresh = subtitleReloadTrigger > 0,
                preferAiTranslation = userForcedAiTranslation,
                priorityPositionProvider = positionProvider,
                movieTitle = title,
                videoDurationMs = nativeDurationMs,
                videoHeight = activeVideoHeight,
                streamUrlHint = activePlayerStreamUrl ?: sniffedStream?.streamUrl,
                spokenAnchors = recentEnglishAnchors
            )
        }
        flow.collect { state ->
            subtitleState = state
            val embeddedPriorityActive = embeddedSubtitlesEnabled &&
                selectedEmbeddedSubtitleTrackId != null &&
                selectedSubtitleTrack == null
            when (state) {
                is SubtitleLoadState.Loading -> {
                    if (!embeddedPriorityActive && !subtitlesAutoDisabledForArabicAudio) {
                        subtitleStatusLabel = "جاري جلب الترجمة العربية..."
                    }
                }
                is SubtitleLoadState.Translating -> {
                    subtitleCues = state.partialCues
                    if (!embeddedPriorityActive && !subtitlesAutoDisabledForArabicAudio) {
                        subtitleStatusLabel = "ترجمة ذكية AI (${state.translatedCount}/${state.totalCount})..."
                    }
                }
                is SubtitleLoadState.Ready -> {
                    subtitleCues = state.cues
                    if (!embeddedPriorityActive && !subtitlesAutoDisabledForArabicAudio) {
                        subtitleStatusLabel = state.sourceLabel
                    }
                }
                is SubtitleLoadState.Unavailable -> {
                    if (!embeddedPriorityActive && !subtitlesAutoDisabledForArabicAudio) {
                        subtitleStatusLabel = state.reason
                        if (currentSelected != null && !currentSelected.isEmbeddedStream) {
                            triggerHudBanner("⚠️ ${state.reason}")
                        }
                    }
                }
            }
        }
    }

    // Real-time AI spoken dialogue translation for embedded video stream captions (100% locked to audio)
    LaunchedEffect(
        embeddedCueRawText,
        aiSmartSubtitlesEnabled,
        subtitlesEnabled,
        selectedSubtitleTrack,
        embeddedSubtitlesEnabled,
        selectedEmbeddedSubtitleTrackId,
        subtitleCues.isEmpty()
    ) {
        val raw = embeddedCueRawText
        if (!subtitlesEnabled || raw.isNullOrBlank()) {
            liveAiArabicText = null
            return@LaunchedEffect
        }
        if (embeddedSubtitlesEnabled && selectedEmbeddedSubtitleTrackId != null) {
            liveAiArabicText = null
            subtitleStatusLabel = "ترجمة مدمجة متزامنة مع الصوت"
            return@LaunchedEffect
        }
        if (subtitleManager.containsArabicLetters(raw)) {
            liveAiArabicText = raw
            liveAiError = null
            subtitleStatusLabel = "ترجمة مدمجة متزامنة مع الصوت (100%)"
            return@LaunchedEffect
        }
        val isExplicitLiveAi = selectedSubtitleTrack?.isEmbeddedStream == true
        // Never overwrite an already-loaded full-context online/AI Arabic SRT with isolated single-line live translations.
        // Live embedded AI runs ONLY when explicitly selected or when no SRT cues are available.
        val useLiveAi = isExplicitLiveAi || (aiSmartSubtitlesEnabled && subtitleCues.isEmpty())
        if (!useLiveAi) {
            liveAiArabicText = null
            return@LaunchedEffect
        }
        // Only override an explicit human SRT selection when the user specifically chose Live AI
        if (selectedSubtitleTrack != null && !isExplicitLiveAi) {
            return@LaunchedEffect
        }
        // Show cached Arabic instantly; otherwise clear stale subtitle from the previous spoken line
        val cached = subtitleManager.getCachedLiveTranslation(raw)
        if (!cached.isNullOrBlank()) {
            liveAiArabicText = cached
            liveAiError = null
            subtitleStatusLabel = "ترجمة ذكية AI متزامنة مع الصوت"
            return@LaunchedEffect
        }
        liveAiArabicText = null

        val result = subtitleManager.translateLiveLineToArabic(
            rawLine = raw,
            previousLine = previousEmbeddedCueRawText
        )
        if (result.isSuccess) {
            val translated = result.getOrNull()
            if (!translated.isNullOrBlank()) {
                liveAiArabicText = translated
                liveAiError = null
                subtitleStatusLabel = "ترجمة ذكية AI متزامنة مع الصوت"
            }
        } else {
            liveAiArabicText = null
            val formattedErr = NetworkErrorFormatter.format(
                result.exceptionOrNull(),
                "تعذرت الترجمة الفورية بالذكاء الاصطناعي"
            )
            liveAiError = formattedErr
            if (isExplicitLiveAi) {
                subtitleStatusLabel = formattedErr
            }
        }
    }

    // Populate available online & embedded subtitle tracks when Subtitle Picker opens
    LaunchedEffect(showSubtitlePicker, tmdbId, isTv, season, episode, hasEmbeddedSubtitles, embeddedSubtitleLang) {
        if (showSubtitlePicker) {
            isLoadingSubtitleList = true
            availableSubtitleTracks = subtitleManager.getAvailableSubtitleTracks(
                tmdbId = tmdbId,
                isTv = isTv,
                season = season,
                episode = episode,
                hasEmbeddedStreamSubtitles = hasEmbeddedSubtitles,
                embeddedStreamLang = embeddedSubtitleLang,
                videoHeight = activeVideoHeight,
                streamUrlHint = activePlayerStreamUrl ?: sniffedStream?.streamUrl
            )
            isLoadingSubtitleList = false
        }
    }

    // Fallback playback timer when in WebView mode without postMessage time updates (idle during native playback)
    LaunchedEffect(isLoading, isVideoPlaying, hasBridgeTime, isUsingNativePlayer) {
        if (!isUsingNativePlayer && !isLoading && isVideoPlaying && !hasBridgeTime) {
            while (true) {
                delay(250)
                playbackPosMs += 250L
            }
        }
    }

    // Re-apply GPU HDR filter whenever preset or active views update
    LaunchedEffect(hdrPreset, webViewInstance, nativePlayerView, isUsingNativePlayer) {
        if (!isUsingNativePlayer) {
            webViewInstance?.let { HdrColorEngine.applyToWebView(it, hdrPreset) }
        }
        nativePlayerView?.let { pv -> HdrColorEngine.applyToView(pv.videoSurfaceView ?: pv, hdrPreset) }
    }

    LaunchedEffect(showRemoteBanner, remoteBannerText) {
        if (showRemoteBanner) {
            delay(3200)
            showRemoteBanner = false
        }
    }

    LaunchedEffect(
        showControls,
        showServerPicker,
        showSubtitlePicker,
        showAudioSubtitlesModal,
        showStreamQualityModal,
        interactionTick
    ) {
        if (showControls && !showServerPicker && !showSubtitlePicker && !showAudioSubtitlesModal && !showStreamQualityModal) {
            delay(8000)
            showControls = false
        }
    }

    LaunchedEffect(showControls, isUsingNativePlayer) {
        if (showControls && isUsingNativePlayer) {
            exoPlayerInstance?.let { player ->
                playbackPosMs = player.currentPosition.coerceAtLeast(0L)
            }
        }
        if (showControls) {
            delay(80)
            if (isUsingNativePlayer) {
                runCatching { seekbarFocusRequester.requestFocus() }
            } else {
                runCatching { controlsEntryFocusRequester.requestFocus() }
            }
        } else {
            runCatching { playerFocusRequester.requestFocus() }
        }
    }

    val activeSubtitleText = if (isUsingNativePlayer) {
        activeOnlineCueText
    } else {
        remember(subtitleCues, playbackPosMs, subtitleOffsetMs) {
            val effectiveMs = (playbackPosMs + subtitleOffsetMs).coerceAtLeast(0L)
            SubtitleParser.findActiveCue(subtitleCues, effectiveMs)?.text
        }
    }

    // Choose the sharpest dialogue-locked Arabic line:
    // 1. Native embedded Arabic from the stream (0ms drift)
    // 2. Explicit Live Embedded AI translation chosen by the user
    // 3. Full-context online Arabic / batch AI-translated SRT
    // 4. Fallback Live Embedded AI translation only when no SRT cues are loaded yet
    val displayedSubtitleText: String? = remember(
        subtitlesEnabled,
        selectedSubtitleTrack,
        embeddedSubtitlesEnabled,
        selectedEmbeddedSubtitleTrackId,
        hasEmbeddedSubtitles,
        embeddedCueRawText,
        liveAiArabicText,
        aiSmartSubtitlesEnabled,
        activeSubtitleText,
        subtitleCues.isEmpty()
    ) {
        if (!subtitlesEnabled) return@remember null
        val rawEmbedded = embeddedCueRawText
        val currentTrack = selectedSubtitleTrack
        val isExplicitOnlineTrack = currentTrack != null && !currentTrack.isEmbeddedStream
        when {
            isExplicitOnlineTrack ->
                activeSubtitleText?.takeIf { it.isNotBlank() }
            embeddedSubtitlesEnabled && selectedEmbeddedSubtitleTrackId != null ->
                rawEmbedded?.takeIf { it.isNotBlank() && subtitleManager.containsArabicLetters(it) }
                    ?: activeSubtitleText?.takeIf { it.isNotBlank() }
            selectedSubtitleTrack?.isEmbeddedStream == true ->
                liveAiArabicText?.takeIf { it.isNotBlank() }
            hasEmbeddedSubtitles && !rawEmbedded.isNullOrBlank() && subtitleManager.containsArabicLetters(rawEmbedded) ->
                rawEmbedded
            !activeSubtitleText.isNullOrBlank() ->
                activeSubtitleText
            aiSmartSubtitlesEnabled && selectedSubtitleTrack == null && subtitleCues.isEmpty() && !liveAiArabicText.isNullOrBlank() ->
                liveAiArabicText
            else -> null
        }
    }

    val latestEnglishAnchors by rememberUpdatedState(recentEnglishAnchors)
    val latestSubtitleCues by rememberUpdatedState(subtitleCues)
    val latestSubtitleOffsetMs by rememberUpdatedState(subtitleOffsetMs)

    LaunchedEffect(pendingSmartSync, smartSyncStartedAtMs) {
        if (!pendingSmartSync) {
            audioCaptureProcessor.captureEnabled = false
            isAiSyncing = false
            return@LaunchedEffect
        }
        audioCaptureProcessor.clear()
        audioCaptureProcessor.captureEnabled = true
        try {
            val deadlineMs = smartSyncStartedAtMs + 45_000L
            var lastTextSignature = ""
            var lastAudioAttemptAtMs = 0L
            var lastAudioEndPosMs = -1L
            var attempts = 0
            var lastFailureNote = "لم يُلتقط حوار واضح للمطابقة — جرّب الضغط أثناء كلام واضح"

            while (pendingSmartSync && SystemClock.elapsedRealtime() < deadlineMs) {
                val cuesSnapshot = latestSubtitleCues
                if (cuesSnapshot.isEmpty()) {
                    pendingSmartSync = false
                    isAiSyncing = false
                    return@LaunchedEffect
                }

                // 1. If we already have 2+ embedded English text lines, try instant text sequence alignment first
                val strongTextAnchors = latestEnglishAnchors.filter { it.text.length >= 10 }
                if (strongTextAnchors.size >= 2) {
                    val textSlice = latestEnglishAnchors.takeLast(5)
                    val sig = textSlice.joinToString("|") { "${it.positionMs}:${it.text}" }
                    if (sig != lastTextSignature) {
                        lastTextSignature = sig
                        isAiSyncing = true
                        val textAligned = subtitleManager.computeMultiLineSmartSyncOffsetMs(
                            spokenAnchors = textSlice,
                            cues = cuesSnapshot,
                            currentOffsetMs = latestSubtitleOffsetMs
                        )
                        isAiSyncing = false
                        if (!pendingSmartSync) return@LaunchedEffect
                        if (textAligned != null) {
                            subtitleOffsetMs = textAligned
                            pendingSmartSync = false
                            isSmartSyncActive = true
                            smartSyncAttempts = 0
                            subtitleStatusLabel = "ترجمة متزامنة مع الصوت (${formatOffsetSec(textAligned)})"
                            triggerHudBanner("✅ تمت مطابقة الصوت مع الترجمة (${formatOffsetSec(textAligned)})")
                            return@LaunchedEffect
                        }
                    }
                }

                // 2. Direct ExoPlayer PCM audio alignment (works on ALL native streams even without embedded subtitles!)
                val now = SystemClock.elapsedRealtime()
                val canTryAudio = isUsingNativePlayer && (lastAudioAttemptAtMs == 0L || now - lastAudioAttemptAtMs >= 4_500L)
                if (canTryAudio) {
                    val clip = audioCaptureProcessor.snapshotClip(maxDurationSec = 12, minDurationMs = 5_000L)
                    if (clip != null) {
                        val clipEndPosMs = clip.clipStartPosMs + clip.durationMs
                        val isNewAudio = lastAudioEndPosMs < 0L || kotlin.math.abs(clipEndPosMs - lastAudioEndPosMs) >= 3_500L
                        if (isNewAudio && clip.rmsEnergy >= 100.0) {
                            lastAudioAttemptAtMs = now
                            lastAudioEndPosMs = clipEndPosMs
                            attempts += 1
                            smartSyncAttempts = attempts
                            isAiSyncing = true
                            triggerHudBanner("🎧 جاري مطابقة الصوت الفعلي مع توقيت الترجمة...")

                            val audioResult = subtitleManager.alignAudioClipToSubtitles(
                                clip = clip,
                                cues = cuesSnapshot,
                                currentOffsetMs = latestSubtitleOffsetMs
                            )
                            isAiSyncing = false
                            if (!pendingSmartSync) return@LaunchedEffect

                            if (audioResult.offsetMs != null) {
                                subtitleOffsetMs = audioResult.offsetMs
                                pendingSmartSync = false
                                isSmartSyncActive = true
                                smartSyncAttempts = 0
                                subtitleStatusLabel = "ترجمة متزامنة مع الصوت (${formatOffsetSec(audioResult.offsetMs)})"
                                triggerHudBanner("✅ تمت مطابقة الصوت مع الترجمة (${formatOffsetSec(audioResult.offsetMs)})")
                                return@LaunchedEffect
                            }

                            lastFailureNote = audioResult.statusNoteAr
                            if (attempts >= 3) {
                                pendingSmartSync = false
                                triggerHudBanner("⚠️ $lastFailureNote")
                                return@LaunchedEffect
                            } else {
                                triggerHudBanner("🎧 جاري الاستماع لجملة أخرى لتأكيد التوقيت...")
                            }
                        } else if (isNewAudio && clip.rmsEnergy < 100.0) {
                            lastFailureNote = "المقطع الحالي صامت أو منخفض الصوت — انتظر لحظة حوار"
                        }
                    }
                }

                delay(450L)
            }

            if (pendingSmartSync) {
                pendingSmartSync = false
                isAiSyncing = false
                triggerHudBanner("⚠️ $lastFailureNote")
            }
        } finally {
            audioCaptureProcessor.captureEnabled = false
        }
    }

    fun enableSilentEnglishCueCaptureForSync(): Boolean {
        val player = exoPlayerInstance ?: return false
        val selector = player.trackSelector as? DefaultTrackSelector ?: return false
        val captureTrack = availableEmbeddedSubtitleTracks.firstOrNull { it.isSupported && it.isEnglishTrack }
            ?: availableEmbeddedSubtitleTracks.firstOrNull { it.isSupported && !it.isArabicTrack }
            ?: return false
        val trackGroup = player.currentTracks.groups.getOrNull(captureTrack.groupIndex) ?: return false
        if (trackGroup.type != C.TRACK_TYPE_TEXT) return false

        selector.setParameters(
            selector.buildUponParameters()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(
                    TrackSelectionOverride(trackGroup.mediaTrackGroup, captureTrack.trackIndex)
                )
        )
        return true
    }

    fun triggerSmartAiSubtitleSync() {
        liveAiError = null
        subtitlesEnabled = true
        userManuallyEnabledSubsThisStream = true
        subtitlesAutoDisabledForArabicAudio = false

        val activeEmbeddedArabic = embeddedSubtitlesEnabled &&
            selectedEmbeddedSubtitleTrackId != null &&
            (availableEmbeddedSubtitleTracks.firstOrNull { it.id == selectedEmbeddedSubtitleTrackId }?.isArabicTrack == true ||
                (!embeddedCueRawText.isNullOrBlank() && subtitleManager.containsArabicLetters(embeddedCueRawText.orEmpty())))

        // Case 1: Embedded Arabic track is already active -> already 100% synced
        if (activeEmbeddedArabic) {
            pendingSmartSync = false
            isAiSyncing = false
            isSmartSyncActive = true
            triggerHudBanner("✅ الترجمة العربية المدمجة متزامنة 100% مع الكلام")
            return
        }

        val syncableEmbeddedTrack = availableEmbeddedSubtitleTracks.firstOrNull { it.isSupported && it.isEnglishTrack }
            ?: availableEmbeddedSubtitleTracks.firstOrNull { it.isSupported && !it.isArabicTrack }

        // Case 2: Any native stream with Arabic SRT loaded -> match actual AUDIO (+ optional silent English cue backup) with subtitle timing!
        if (isUsingNativePlayer && subtitleCues.isNotEmpty()) {
            if (pendingSmartSync || isAiSyncing) {
                pendingSmartSync = false
                isAiSyncing = false
                triggerHudBanner("⏹️ تم إلغاء مطابقة التوقيت")
                return
            }
            if (syncableEmbeddedTrack != null) {
                enableSilentEnglishCueCaptureForSync()
            }
            embeddedSubtitlesEnabled = false
            selectedEmbeddedSubtitleTrackId = null
            aiSmartSubtitlesEnabled = true
            isSmartSyncActive = false
            smartSyncAttempts = 0
            smartSyncStartedAtMs = SystemClock.elapsedRealtime()
            pendingSmartSync = true
            triggerHudBanner("🎧 جاري الاستماع للصوت لمطابقة توقيت الترجمة العربية...")
            return
        }

        // Case 3: Embedded English/non-Arabic track present + NO Arabic SRT loaded -> Live Embedded AI
        if (syncableEmbeddedTrack != null && subtitleCues.isEmpty()) {
            if (selectedSubtitleTrack?.isEmbeddedStream == true) {
                selectedSubtitleTrack = null
                liveAiArabicText = null
                pendingSmartSync = false
                isSmartSyncActive = false
                subtitleReloadTrigger++
                triggerHudBanner("💬 تم التبديل إلى الترجمة العادية")
                return
            }
            enableSilentEnglishCueCaptureForSync()
            embeddedSubtitlesEnabled = false
            selectedEmbeddedSubtitleTrackId = null
            userSelectedOnlineSubtitleThisStream = false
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
            triggerHudBanner("✨ تم تفعيل الترجمة الذكية المباشرة من الكلام الإنجليزي")
            return
        }

        // Case 4: No embedded subtitle track & no native SRT loaded -> toggle full-context Gemini AI batch translation
        val isAiTranslationExplicitlyActive =
            userForcedAiTranslation || selectedSubtitleTrack?.id == SubtitleManager.AI_SMART_UNIVERSAL_ID

        if (!aiSmartSubtitlesEnabled || !isAiTranslationExplicitlyActive) {
            aiSmartSubtitlesEnabled = true
            embeddedSubtitlesEnabled = false
            selectedEmbeddedSubtitleTrackId = null
            selectedSubtitleTrack = null
            userSelectedOnlineSubtitleThisStream = true
            userForcedAiTranslation = true
            pendingSmartSync = false
            isSmartSyncActive = false
            subtitleReloadTrigger++
            triggerHudBanner("✨ جاري تشغيل الترجمة الذكية AI (Gemini)...")
        } else {
            aiSmartSubtitlesEnabled = false
            userForcedAiTranslation = false
            pendingSmartSync = false
            isSmartSyncActive = false
            liveAiArabicText = null
            subtitleReloadTrigger++
            triggerHudBanner("💬 تم التبديل إلى الترجمة العادية")
        }
    }

    BackHandler {
        when {
            customView != null -> customView = null
            showControls -> showControls = false
            else -> onBack()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBlack)
            .focusRequester(playerFocusRequester)
            .focusable(enabled = !showControls)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    val code = keyEvent.nativeKeyEvent.keyCode
                    if (showControls) {
                        interactionTick++
                    }

                    // Global hardware remote shortcuts
                    when (code) {
                        KeyEvent.KEYCODE_CHANNEL_UP,
                        KeyEvent.KEYCODE_MEDIA_NEXT,
                        KeyEvent.KEYCODE_PROG_GREEN,
                        KeyEvent.KEYCODE_BUTTON_R1 -> {
                            switchServer(1)
                            return@onPreviewKeyEvent true
                        }

                        KeyEvent.KEYCODE_CHANNEL_DOWN,
                        KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                        KeyEvent.KEYCODE_PROG_RED,
                        KeyEvent.KEYCODE_BUTTON_L1 -> {
                            switchServer(-1)
                            return@onPreviewKeyEvent true
                        }

                        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                            if (isUsingNativePlayer) seekNativeBy(10_000L) else switchServer(1)
                            return@onPreviewKeyEvent true
                        }

                        KeyEvent.KEYCODE_MEDIA_REWIND -> {
                            if (isUsingNativePlayer) seekNativeBy(-10_000L) else switchServer(-1)
                            return@onPreviewKeyEvent true
                        }

                        KeyEvent.KEYCODE_PROG_BLUE,
                        KeyEvent.KEYCODE_H,
                        KeyEvent.KEYCODE_0 -> {
                            cycleHdrPreset()
                            return@onPreviewKeyEvent true
                        }

                        KeyEvent.KEYCODE_CAPTIONS -> {
                            subtitleReloadTrigger++
                            triggerHudBanner("💬 تحديث الترجمة العربية الإجبارية...")
                            return@onPreviewKeyEvent true
                        }

                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                        KeyEvent.KEYCODE_MEDIA_PLAY,
                        KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                            togglePlayPause()
                            showControls = true
                            return@onPreviewKeyEvent true
                        }
                    }

                    // When controls overlay is hidden: OK opens controls + focuses controls, Left advances / Right rewinds matching RTL seekbar
                    if (!showControls) {
                        when (code) {
                            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                if (isUsingNativePlayer) {
                                    seekNativeBy(-10_000L)
                                    return@onPreviewKeyEvent true
                                }
                            }
                            KeyEvent.KEYCODE_DPAD_LEFT -> {
                                if (isUsingNativePlayer) {
                                    seekNativeBy(10_000L)
                                    return@onPreviewKeyEvent true
                                }
                            }
                            KeyEvent.KEYCODE_DPAD_CENTER,
                            KeyEvent.KEYCODE_ENTER,
                            KeyEvent.KEYCODE_BUTTON_A -> {
                                showControls = true
                                return@onPreviewKeyEvent true
                            }
                            KeyEvent.KEYCODE_DPAD_UP,
                            KeyEvent.KEYCODE_DPAD_DOWN -> {
                                showControls = true
                                return@onPreviewKeyEvent true
                            }
                        }
                    }
                }
                false
            }
            .pointerInput(Unit) {
                detectTapGestures {
                    showControls = !showControls
                }
            }
            .testTag("player_screen_container")
    ) {

        // 1. INTEGRATED WEB VIEW ENGINE (hidden behind solid black screen; uses full-viewport iframe wrapper like Vidly Pro with Direct/Iframe retry for all servers)
        androidx.compose.runtime.key(webViewRecreateKey) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .alpha(0f),
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    visibility = if (isUsingNativePlayer || NativeStreamSniffer.isDirectMediaUrl(activeUrl)) View.GONE else View.VISIBLE
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    isFocusable = false
                    isFocusableInTouchMode = false
                    descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        @Suppress("DEPRECATION")
                        databaseEnabled = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
                        mediaPlaybackRequiresUserGesture = false
                        javaScriptCanOpenWindowsAutomatically = false
                        setSupportMultipleWindows(false)
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        userAgentString = STANDARD_CHROME_UA
                        allowContentAccess = true
                        allowFileAccess = true
                        setSupportZoom(false)
                        builtInZoomControls = false
                        displayZoomControls = false
                    }

                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    addJavascriptInterface(
                        PlayerJsBridge(
                            onTimeUpdate = { timeMs, playing ->
                                if (!isUsingNativePlayer && !currentIsVidlyProActive) {
                                    hasBridgeTime = true
                                    playbackPosMs = timeMs
                                    isVideoPlaying = playing
                                }
                            },
                            onStreamUrlDetected = { detectedUrl ->
                                if (!NativeStreamSniffer.isAudioOnlyUrl(detectedUrl) &&
                                    !NativeStreamSniffer.isSubtitlePlaylistUrl(detectedUrl) &&
                                    NativeStreamSniffer.isDirectMediaUrl(detectedUrl)
                                ) {
                                    val effectivePageUrl = lastLoadedWebUrl ?: currentActiveUrl
                                    val captured = NativeStreamSniffer.buildSniffedStream(
                                        streamUrl = detectedUrl,
                                        pageUrl = effectivePageUrl,
                                        requestHeaders = null,
                                        userAgent = STANDARD_CHROME_UA
                                    )
                                    mainHandler.post {
                                        registerCapturedStream(captured)
                                    }
                                }
                            }
                        ),
                        "AndroidPlayerBridge"
                    )

                    HdrColorEngine.applyToWebView(this, hdrPreset)

                    webChromeClient = object : WebChromeClient() {
                        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                            if (currentIsVidlyProActive) {
                                callback?.onCustomViewHidden()
                                return
                            }
                            customView = view
                        }

                        override fun onHideCustomView() {
                            customView = null
                        }

                        override fun onPermissionRequest(request: PermissionRequest?) {
                            if (request != null) {
                                val protectedMedia = request.resources.filter {
                                    it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                                }
                                if (protectedMedia.isNotEmpty()) {
                                    request.grant(protectedMedia.toTypedArray())
                                    return
                                }
                            }
                            request?.deny()
                        }

                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            if (newProgress > 65 && (!preferBuiltInPlayer || webFallbackRevealed)) {
                                isLoading = false
                            }
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                            mainHandler.post {
                                runCatching {
                                    (view?.parent as? ViewGroup)?.removeView(view)
                                    view?.destroy()
                                }
                                if (webViewInstance === view) {
                                    webViewInstance = null
                                }
                                if (!isUsingNativePlayer) {
                                    // Recreate WebView on the SAME server without skipping before the 35-second window
                                    lastLoadedWebUrl = null
                                    lastLoadedSourceServerUrl = null
                                    backgroundWebViewBlanked[0] = false
                                    webViewRecreateKey += 1
                                    triggerHudBanner("🔄 تم استرداد مشغل الصفحة على نفس السيرفر...")
                                }
                            }
                            return true
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            if (!isUsingNativePlayer) {
                                isLoading = true
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            super.onReceivedError(view, request, error)
                            if (isUsingNativePlayer || hasBridgeTime || request == null || error == null) return
                            val reqUrl = request.url?.toString().orEmpty()
                            val expectedUrl = currentActiveUrl
                            val accept = request.requestHeaders?.entries
                                ?.firstOrNull { it.key.equals("Accept", ignoreCase = true) }
                                ?.value?.lowercase().orEmpty()
                            if (accept.contains("application/json") || accept.contains("image/") ||
                                accept.contains("text/css") || accept.contains("javascript")
                            ) return
                            val matchesServerDocument = request.isForMainFrame ||
                                isExactServerDocumentUrl(reqUrl, expectedUrl) ||
                                (lastLoadedWebUrl != null && isExactServerDocumentUrl(reqUrl, lastLoadedWebUrl!!))
                            if (!matchesServerDocument) return
                            val code = error.errorCode
                            val isFatalLinkError = code == WebViewClient.ERROR_HOST_LOOKUP ||
                                code == WebViewClient.ERROR_CONNECT ||
                                code == WebViewClient.ERROR_FILE_NOT_FOUND ||
                                code == WebViewClient.ERROR_TIMEOUT ||
                                code == WebViewClient.ERROR_FAILED_SSL_HANDSHAKE
                            if (isFatalLinkError) {
                                mainHandler.post {
                                    if (!isUsingNativePlayer && !hasBridgeTime &&
                                        currentActiveUrl == expectedUrl
                                    ) {
                                        mainFrameFatalErrorCode = code
                                        mainFrameFatalErrorUrl = reqUrl
                                    }
                                }
                            }
                        }

                        override fun onReceivedHttpError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            errorResponse: WebResourceResponse?
                        ) {
                            super.onReceivedHttpError(view, request, errorResponse)
                            if (isUsingNativePlayer || hasBridgeTime || request == null || errorResponse == null) return
                            val reqUrl = request.url?.toString().orEmpty()
                            val expectedUrl = currentActiveUrl
                            val accept = request.requestHeaders?.entries
                                ?.firstOrNull { it.key.equals("Accept", ignoreCase = true) }
                                ?.value?.lowercase().orEmpty()
                            if (accept.contains("application/json") || accept.contains("image/") ||
                                accept.contains("text/css") || accept.contains("javascript")
                            ) return
                            val matchesServerDocument = request.isForMainFrame ||
                                isExactServerDocumentUrl(reqUrl, expectedUrl) ||
                                (lastLoadedWebUrl != null && isExactServerDocumentUrl(reqUrl, lastLoadedWebUrl!!))
                            if (!matchesServerDocument) return
                            // Only treat definitive dead-link HTTP codes on the exact document URL as fatal; exclude 403/503
                            val status = errorResponse.statusCode
                            if (status == 404 || status == 410 || status == 502 || status == 504) {
                                mainHandler.post {
                                    if (!isUsingNativePlayer && !hasBridgeTime &&
                                        currentActiveUrl == expectedUrl
                                    ) {
                                        mainFrameFatalErrorCode = status
                                        mainFrameFatalErrorUrl = reqUrl
                                    }
                                }
                            }
                        }

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val reqUrl = request?.url?.toString() ?: return null
                            // Intercept real video HLS (.m3u8) / DASH (.mpd) / MP4 streams, strictly rejecting audio-only URLs
                            if (!NativeStreamSniffer.isAudioOnlyUrl(reqUrl) && NativeStreamSniffer.shouldSniffRequest(reqUrl, request.method, request.requestHeaders)) {
                                val effectivePageUrl = lastLoadedWebUrl ?: currentActiveUrl
                                val captured = NativeStreamSniffer.buildSniffedStream(
                                    streamUrl = reqUrl,
                                    pageUrl = effectivePageUrl,
                                    requestHeaders = request.requestHeaders,
                                    userAgent = STANDARD_CHROME_UA
                                )
                                mainHandler.post {
                                    registerCapturedStream(captured)
                                }
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (isUsingNativePlayer && nativePlaybackStarted) {
                                pauseBackgroundWebView(view)
                                return
                            }
                            runCatching { CookieManager.getInstance().flush() }
                            if (!preferBuiltInPlayer || webFallbackRevealed) {
                                isLoading = false
                            }
                            // Universal clean iframe-aware autoplay nudge + ad cleanup + time bridge for ALL servers
                            // (no destructive opacity:0/visibility:hidden CSS on <video> since the WebView itself uses alpha(0f)).
                            view?.evaluateJavascript(
                                """
                                (function() {
                                    window.open = function() { return null; };
                                    window.alert = function() {};
                                    window.confirm = function() { return true; };
                                    window.__cinemaNativeActive = false;

                                    var badSelectors = [
                                        'iframe[src*="doubleclick"]',
                                        'iframe[src*="googlesyndication"]',
                                        'iframe[src*="adservice"]',
                                        'iframe[src*="popads"]',
                                        'iframe[src*="adsterra"]'
                                    ];
                                    badSelectors.forEach(function(sel) {
                                        document.querySelectorAll(sel).forEach(function(el) { el.remove(); });
                                    });

                                    if (!window.__cinemaPostMsgAttached) {
                                        window.__cinemaPostMsgAttached = true;
                                        window.addEventListener('message', function(e) {
                                            try {
                                                var payload = typeof e.data === 'string' ? e.data : JSON.stringify(e.data);
                                                if (payload && (payload.indexOf('currentTime') !== -1 || payload.indexOf('time') !== -1)) {
                                                    AndroidPlayerBridge.reportPostMessage(payload);
                                                }
                                            } catch (_) {}
                                        });
                                    }

                                    function reportIfMediaUrl(raw, baseWin) {
                                        try {
                                            if (!raw || typeof raw !== 'string') return;
                                            var trimmed = raw.trim();
                                            if (!trimmed) return;
                                            var resolved = trimmed;
                                            if (trimmed.indexOf('http://') !== 0 && trimmed.indexOf('https://') !== 0) {
                                                var baseHref = (baseWin && baseWin.location && baseWin.location.href) ? baseWin.location.href : window.location.href;
                                                if (!baseHref || baseHref.indexOf('http') !== 0) return;
                                                resolved = new URL(trimmed, baseHref).href;
                                            }
                                            if (resolved.indexOf('http://') !== 0 && resolved.indexOf('https://') !== 0) return;
                                            var lower = resolved.toLowerCase();
                                            if (lower.indexOf('.m3u8') !== -1 ||
                                                lower.indexOf('.mpd') !== -1 ||
                                                lower.indexOf('.mp4') !== -1 ||
                                                lower.indexOf('.mkv') !== -1 ||
                                                lower.indexOf('.webm') !== -1 ||
                                                lower.indexOf('/master.txt') !== -1 ||
                                                lower.indexOf('/hls.txt') !== -1 ||
                                                lower.indexOf('/playlist.txt') !== -1 ||
                                                lower.indexOf('/index.txt') !== -1 ||
                                                lower.indexOf('format=hls') !== -1 ||
                                                lower.indexOf('mime=video') !== -1 ||
                                                lower.indexOf('/playlist') !== -1
                                            ) {
                                                AndroidPlayerBridge.reportStreamUrl(resolved);
                                            }
                                        } catch (_) {}
                                    }

                                    function hookNetworkInDoc(win) {
                                        try {
                                            if (!win || win.__cinemaNetHooked) return;
                                            win.__cinemaNetHooked = true;
                                            if (typeof win.fetch === 'function') {
                                                var origFetch = win.fetch;
                                                win.fetch = function(input) {
                                                    try {
                                                        var u = typeof input === 'string' ? input : (input && input.url ? input.url : '');
                                                        reportIfMediaUrl(u, win);
                                                    } catch (_) {}
                                                    return origFetch.apply(this, arguments);
                                                };
                                            }
                                            if (win.XMLHttpRequest && win.XMLHttpRequest.prototype && win.XMLHttpRequest.prototype.open) {
                                                var origOpen = win.XMLHttpRequest.prototype.open;
                                                win.XMLHttpRequest.prototype.open = function(method, url) {
                                                    try {
                                                        reportIfMediaUrl(typeof url === 'string' ? url : String(url || ''), win);
                                                    } catch (_) {}
                                                    return origOpen.apply(this, arguments);
                                                };
                                            }
                                        } catch (_) {}
                                    }

                                    function ensureFullSizeVideoCss(doc) {
                                        try {
                                            if (!doc || !doc.head || doc.getElementById('__cinema_fullsize_css')) return;
                                            var st = doc.createElement('style');
                                            st.id = '__cinema_fullsize_css';
                                            st.textContent = 'video{width:100%!important;height:100%!important;max-width:100vw!important;max-height:100vh!important;object-fit:contain!important;}';
                                            doc.head.appendChild(st);
                                        } catch (_) {}
                                    }

                                    hookNetworkInDoc(window);
                                    ensureFullSizeVideoCss(document);

                                    function findAnyVideo(doc) {
                                        if (!doc) return null;
                                        var v = doc.querySelector('video');
                                        if (v) return v;
                                        var frames = doc.querySelectorAll('iframe');
                                        for (var i = 0; i < frames.length; i++) {
                                            try {
                                                if (frames[i].contentDocument) {
                                                    var inner = findAnyVideo(frames[i].contentDocument);
                                                    if (inner) return inner;
                                                }
                                            } catch (_) {}
                                        }
                                        return null;
                                    }

                                    if (!window.__cinemaTimePoller) {
                                        window.__cinemaTimePoller = setInterval(function() {
                                            if (window.__cinemaNativeActive) return;
                                            var v = findAnyVideo(document);
                                            if (v && !isNaN(v.currentTime)) {
                                                var vWin = (v.ownerDocument && v.ownerDocument.defaultView) ? v.ownerDocument.defaultView : window;
                                                AndroidPlayerBridge.reportPlayback(v.currentTime, !v.paused);
                                                reportIfMediaUrl(v.currentSrc || v.src || '', vWin);
                                            }
                                        }, 450);
                                    }

                                    function nudgeDoc(doc) {
                                        if (!doc || window.__cinemaNativeActive) return;
                                        ensureFullSizeVideoCss(doc);
                                        var dWin = doc.defaultView || window;
                                        var hasPlayingVideo = false;
                                        doc.querySelectorAll('video').forEach(function(v) {
                                            try {
                                                reportIfMediaUrl(v.currentSrc || v.src || '', dWin);
                                                v.querySelectorAll('source').forEach(function(s) {
                                                    reportIfMediaUrl(s.src || '', dWin);
                                                });
                                                v.setAttribute('autoplay', 'autoplay');
                                                v.setAttribute('playsinline', '');
                                                v.setAttribute('muted', '');
                                                v.autoplay = true;
                                                v.playsInline = true;
                                                v.muted = true;
                                                if (!v.paused && v.currentTime > 0) {
                                                    hasPlayingVideo = true;
                                                } else if (v.paused) {
                                                    var p = v.play();
                                                    if (p && typeof p.catch === 'function') p.catch(function(){});
                                                }
                                            } catch (_) {}
                                        });
                                        if (hasPlayingVideo) return;
                                        var playSelectors = [
                                            '.play-btn', '.jw-display-icon-container', '.jw-icon-playback',
                                            '[aria-label*="Play" i]', '[aria-label*="تشغيل"]',
                                            'div[role="button"][aria-label*="play" i]',
                                            'button[class*="play" i]', '[data-testid*="play" i]',
                                            'button.vjs-big-play-button', '#play-button',
                                            '.plyr__control--overlaid', '[data-plyr="play"]',
                                            '.center-play', '.vjs-play-control'
                                        ];
                                        playSelectors.forEach(function(sel) {
                                            doc.querySelectorAll(sel).forEach(function(b) {
                                                try { b.click(); } catch (_) {}
                                            });
                                        });
                                    }

                                    function scanPerfResources(win) {
                                        try {
                                            if (!win || !win.performance || typeof win.performance.getEntriesByType !== 'function') return;
                                            var entries = win.performance.getEntriesByType('resource');
                                            for (var i = 0; i < entries.length; i++) {
                                                if (entries[i] && entries[i].name) {
                                                    reportIfMediaUrl(entries[i].name, win);
                                                }
                                            }
                                        } catch (_) {}
                                    }

                                    function nudgeAll() {
                                        if (window.__cinemaNativeActive) return;
                                        hookNetworkInDoc(window);
                                        scanPerfResources(window);
                                        nudgeDoc(document);
                                        document.querySelectorAll('iframe').forEach(function(fr) {
                                            try {
                                                if (!fr.__cinemaLoadHooked) {
                                                    fr.__cinemaLoadHooked = true;
                                                    fr.addEventListener('load', function() {
                                                        setTimeout(nudgeAll, 250);
                                                    });
                                                }
                                                if (fr.contentWindow) {
                                                    hookNetworkInDoc(fr.contentWindow);
                                                    scanPerfResources(fr.contentWindow);
                                                }
                                                if (fr.contentDocument) nudgeDoc(fr.contentDocument);
                                            } catch (_) {}
                                        });
                                    }

                                    window.__cinemaForceAutoPlay = nudgeAll;
                                    nudgeAll();
                                    setTimeout(nudgeAll, 800);
                                    setTimeout(nudgeAll, 2000);
                                    setTimeout(nudgeAll, 3500);
                                    if (!window.__cinemaAutoPlayLoop) {
                                        window.__cinemaAutoPlayLoop = setInterval(nudgeAll, 1500);
                                    }
                                })();
                                """.trimIndent(),
                                null
                            )
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val reqUrl = request?.url?.toString() ?: return false
                            val host = request.url.host?.lowercase() ?: ""
                            val lowerUrl = reqUrl.lowercase()

                            if (lowerUrl.startsWith("intent:") || lowerUrl.startsWith("market:") ||
                                lowerUrl.startsWith("play.google.com") || lowerUrl.startsWith("tg:") ||
                                lowerUrl.startsWith("whatsapp:") || lowerUrl.startsWith("javascript:") ||
                                lowerUrl.startsWith("file:")
                            ) {
                                return true
                            }

                            val blockedAdPatterns = listOf(
                                "doubleclick", "googlesyndication", "googleadservices", "adservice",
                                "popads", "popcash", "popunder", "propellerads", "propeller",
                                "adserver", "histats", "yandex", "mc.yandex", "adsterra", "monetag",
                                "exoclick", "juicyads", "adnxs", "taboola", "outbrain", "mgid",
                                "bidvertiser", "clickadu"
                            )
                            if (blockedAdPatterns.any { host.contains(it) || lowerUrl.contains(it) }) {
                                return true
                            }

                            // Allow legitimate http/https main-frame and mirror/player redirects; popups are blocked by setSupportMultipleWindows(false)
                            return !(lowerUrl.startsWith("http://") || lowerUrl.startsWith("https://"))
                        }
                    }

                    if (!NativeStreamSniffer.isDirectMediaUrl(activeUrl)) {
                        loadUrlInWebView(this, activeUrl)
                    }
                    webViewInstance = this
                }
            },
            update = { wv ->
                val targetVis = if (isUsingNativePlayer) View.GONE else View.VISIBLE
                if (wv.visibility != targetVis) {
                    wv.visibility = targetVis
                }
                if (!NativeStreamSniffer.isDirectMediaUrl(activeUrl) && lastLoadedSourceServerUrl != activeUrl && !isUsingNativePlayer) {
                    isLoading = true
                    resumeBackgroundWebView(wv)
                    loadUrlInWebView(wv, activeUrl, sourceServerUrl = activeUrl)
                }
            }
        )
        }

        // 2. BUILT-IN NATIVE VIDEO PLAYER (Media3 ExoPlayer with TextureView + GPU HDR)
        if (isUsingNativePlayer) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .testTag("native_exoplayer_view"),
                factory = { ctx ->
                    val tempParent = android.widget.FrameLayout(ctx)
                    val inflated = LayoutInflater.from(ctx)
                        .inflate(R.layout.exo_texture_player_view, tempParent, false) as PlayerView
                    inflated.apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        player = exoPlayerInstance
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        subtitleView?.visibility = View.GONE
                        keepScreenOn = true
                        isFocusable = false
                        isFocusableInTouchMode = false
                        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                        val targetSurface = videoSurfaceView ?: this
                        HdrColorEngine.applyToView(targetSurface, hdrPreset)
                        applyZoomToPlayerView(this, zoomMode)
                        tag = Pair(hdrPreset, zoomMode)
                        nativePlayerView = this
                    }
                },
                update = { pv ->
                    if (pv.player !== exoPlayerInstance) {
                        pv.player = exoPlayerInstance
                    }
                    val currentTag = Pair(hdrPreset, zoomMode)
                    if (pv.tag != currentTag) {
                        val targetSurface = pv.videoSurfaceView ?: pv
                        HdrColorEngine.applyToView(targetSurface, hdrPreset)
                        applyZoomToPlayerView(pv, zoomMode)
                        pv.tag = currentTag
                    }
                }
            )
        }

        // Custom HTML5 Fullscreen view (never shown for Vidly Pro — discovered streams only)
        if (!isUsingNativePlayer && !isVidlyProActive && customView != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { customView!! }
            )
        }

        // ONLINE ARABIC SUBTITLES OVERLAY (Enlarged +1 step to 34sp, without black box)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .graphicsLayer {}
                .padding(
                    start = 32.dp,
                    end = 32.dp,
                    bottom = if (showControls) 128.dp else 36.dp
                ),
            contentAlignment = Alignment.Center
        ) {
            if (subtitlesEnabled && !displayedSubtitleText.isNullOrBlank()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = displayedSubtitleText,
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
                            text = displayedSubtitleText,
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

        // Subtle online subtitle fetch/translation indicator only while loading (top-right NATIVE PLAYER & GPU HDR boxes hidden)
        if (subtitleState is SubtitleLoadState.Loading || subtitleState is SubtitleLoadState.Translating) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 14.dp, end = 20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(CinemaDark.copy(alpha = 0.85f))
                    .border(1.dp, CinemaGold.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = subtitleStatusLabel,
                    color = TextWhite,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // TV REMOTE HUD BANNER
        AnimatedVisibility(
            visible = showRemoteBanner,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(CinemaDark.copy(alpha = 0.95f))
                    .border(2.dp, CinemaGold, RoundedCornerShape(12.dp))
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isUsingNativePlayer) Icons.Default.SmartDisplay else Icons.Default.Tv,
                        contentDescription = null,
                        tint = CinemaGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = remoteBannerText,
                        color = TextWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        // Solid Black Cover & Debounced Buffering Overlay
        if (!isUsingNativePlayer || isLoading || showBufferingOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (!isUsingNativePlayer || isLoading) Color.Black else Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = CinemaGold, strokeWidth = 3.5.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = when {
                            isUsingNativePlayer -> "جاري تشغيل البث في المشغل"
                            autoServerEnabled -> "جاري استقبال البث تلقائيآ من السيرفر"
                            else -> "جاري استقبال البث من السيرفر"
                        },
                        color = TextWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // TV / Touch Controller Overlay
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(CinemaBlack.copy(alpha = 0.96f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    var isBackFocused by remember { mutableStateOf(false) }
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isBackFocused) CinemaGold else CinemaDark.copy(alpha = 0.8f))
                            .border(1.dp, if (isBackFocused) FocusBorderGlow else Color.Transparent, RoundedCornerShape(8.dp))
                            .onFocusChanged { isBackFocused = it.isFocused }
                            .testTag("player_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = if (isBackFocused) CinemaBlack else Color.White
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = TextWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isTv) {
                                Text(
                                    text = "الموسم $season • الحلقة $episode",
                                    color = CinemaGold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "• $subtitleStatusLabel",
                                color = CinemaCyan,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    var isZoomFocused by remember { mutableStateOf(false) }
                    Button(
                        onClick = { cycleVideoZoom() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isZoomFocused) CinemaGold else CinemaSurfaceVariant,
                            contentColor = if (isZoomFocused) CinemaBlack else CinemaCyan
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .onFocusChanged { isZoomFocused = it.isFocused }
                            .border(1.5.dp, if (isZoomFocused) FocusBorderGlow else Color.Transparent, RoundedCornerShape(8.dp))
                            .testTag("btn_video_zoom")
                    ) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "زوم الفيديو", modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("زوم ${zoomMode.badge}", fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    var isHwFocused by remember { mutableStateOf(false) }
                    Button(
                        onClick = { cycleHardwareAccel() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isHwFocused) CinemaGold else CinemaSurfaceVariant,
                            contentColor = if (isHwFocused) CinemaBlack else if (hwAccelMode == HardwareAccelMode.SW) TextWhite else CinemaCyan
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .onFocusChanged { isHwFocused = it.isFocused }
                            .border(
                                width = 1.5.dp,
                                color = if (isHwFocused) FocusBorderGlow else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .testTag("btn_hw_accel")
                    ) {
                        Icon(Icons.Default.Speed, contentDescription = "MediaCodec Hardware Decoder", modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(hwAccelMode.badge, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    val currentQualityBadge = run {
                        val parsedW = activeVideoResolution
                            ?.substringBefore('×', "")
                            ?.substringBefore('x', "")
                            ?.trim()
                            ?.toIntOrNull() ?: 0
                        val parsedH = activeVideoResolution
                            ?.substringAfter('×', "")
                            ?.substringAfter('x', "")
                            ?.trim()
                            ?.toIntOrNull() ?: activeVideoHeight
                        formatQualityBadge(parsedW, parsedH)
                            ?: availableQualityTracks.firstOrNull { it.isSelected && it.badge != "AUTO" }?.badge
                    }
                    val qualityButtonLabel = when {
                        manualQualityTrackId != null && !currentQualityBadge.isNullOrBlank() -> currentQualityBadge
                        videoQualityMode == VideoQualityMode.AUTO && !currentQualityBadge.isNullOrBlank() -> "Auto $currentQualityBadge"
                        videoQualityMode == VideoQualityMode.AUTO -> "Auto"
                        !currentQualityBadge.isNullOrBlank() -> "${videoQualityMode.badge} • $currentQualityBadge"
                        else -> videoQualityMode.badge
                    }
                    var isQualityFocused by remember { mutableStateOf(false) }
                    Button(
                        onClick = { showStreamQualityModal = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isQualityFocused) CinemaGold else CinemaSurfaceVariant,
                            contentColor = if (isQualityFocused) CinemaBlack else if (manualQualityTrackId == null && videoQualityMode == VideoQualityMode.AUTO) CinemaCyan else CinemaGold
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .focusRequester(qualityButtonFocusRequester)
                            .onFocusChanged { isQualityFocused = it.isFocused }
                            .border(
                                1.5.dp,
                                if (isQualityFocused) FocusBorderGlow else if (manualQualityTrackId == null && videoQualityMode == VideoQualityMode.AUTO) CinemaCyan.copy(alpha = 0.6f) else CinemaGold.copy(alpha = 0.5f),
                                RoundedCornerShape(8.dp)
                            )
                            .testTag("btn_video_quality")
                    ) {
                        Icon(Icons.Default.HighQuality, contentDescription = "البث والجودات", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(qualityButtonLabel, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    var isHdrFocused by remember { mutableStateOf(false) }
                    Button(
                        onClick = { cycleHdrPreset() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isHdrFocused) CinemaGold else CinemaSurfaceVariant,
                            contentColor = if (isHdrFocused) CinemaBlack else CinemaGold
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .onFocusChanged { isHdrFocused = it.isFocused }
                            .border(1.5.dp, if (isHdrFocused) FocusBorderGlow else Color.Transparent, RoundedCornerShape(8.dp))
                            .testTag("btn_hdr_preset")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("GPU ${hdrPreset.badge}", fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    var isInfoFocused by remember { mutableStateOf(false) }
                    IconButton(
                        onClick = { showExtractorInfo = true },
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isInfoFocused) CinemaGold else CinemaDark.copy(alpha = 0.8f))
                            .border(1.dp, if (isInfoFocused) FocusBorderGlow else Color.Transparent, RoundedCornerShape(8.dp))
                            .onFocusChanged { isInfoFocused = it.isFocused }
                            .testTag("player_info_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Link Extractor Info",
                            tint = if (isInfoFocused) CinemaBlack else CinemaGold
                        )
                    }
                }

                // BOTTOM CONTROLS
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, CinemaBlack.copy(alpha = 0.96f))
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    // Built-in Native Player Seekbar + Play/Pause/Rewind/Forward (always RTL: right-to-left)
                    if (isUsingNativePlayer) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                var isRewFocused by remember { mutableStateOf(false) }
                                IconButton(
                                    onClick = { seekNativeBy(-10_000L) },
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isRewFocused) CinemaGold else Color.Transparent)
                                        .border(1.dp, if (isRewFocused) FocusBorderGlow else Color.Transparent, RoundedCornerShape(8.dp))
                                        .onFocusChanged { isRewFocused = it.isFocused }
                                ) {
                                    Icon(
                                        Icons.Default.FastRewind,
                                        contentDescription = "Rewind 10s",
                                        tint = if (isRewFocused) CinemaBlack else TextWhite,
                                        modifier = Modifier.graphicsLayer { scaleX = -1f }
                                    )
                                }

                                var isPlayFocused by remember { mutableStateOf(false) }
                                IconButton(
                                    onClick = { togglePlayPause() },
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isPlayFocused) CinemaGold else CinemaRed)
                                        .border(1.5.dp, if (isPlayFocused) FocusBorderGlow else Color.Transparent, RoundedCornerShape(8.dp))
                                        .onFocusChanged { isPlayFocused = it.isFocused }
                                ) {
                                    Icon(
                                        imageVector = if (isVideoPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Play/Pause",
                                        tint = if (isPlayFocused) CinemaBlack else Color.White
                                    )
                                }

                                var isFwdFocused by remember { mutableStateOf(false) }
                                IconButton(
                                    onClick = { seekNativeBy(10_000L) },
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isFwdFocused) CinemaGold else Color.Transparent)
                                        .border(1.dp, if (isFwdFocused) FocusBorderGlow else Color.Transparent, RoundedCornerShape(8.dp))
                                        .onFocusChanged { isFwdFocused = it.isFocused }
                                ) {
                                    Icon(
                                        Icons.Default.FastForward,
                                        contentDescription = "Forward 10s",
                                        tint = if (isFwdFocused) CinemaBlack else TextWhite,
                                        modifier = Modifier.graphicsLayer { scaleX = -1f }
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                val maxDur = nativeDurationMs.coerceAtLeast(1L)
                                var isSeekbarFocused by remember { mutableStateOf(false) }
                                var dragFraction by remember { mutableStateOf<Float?>(null) }
                                val currentFraction = (dragFraction ?: (playbackPosMs.toFloat() / maxDur.toFloat())).coerceIn(0f, 1f)
                                val displayPosMs = dragFraction?.let { (it * maxDur).toLong() } ?: playbackPosMs
                                val thumbInsetPx = with(LocalDensity.current) { 10.dp.toPx() }
                                val latestMaxDur by rememberUpdatedState(maxDur)
                                val latestThumbInsetPx by rememberUpdatedState(thumbInsetPx)
                                val latestSeekTo by rememberUpdatedState<((Long) -> Unit)> { target ->
                                    seekNativeTo(target)
                                }
                                val trackHeightDp = if (isSeekbarFocused) 5.dp else 3.dp
                                val thumbRadiusDp = if (isSeekbarFocused) 7.dp else 5.dp

                                Text(
                                    text = formatDurationMs(displayPosMs),
                                    color = CinemaGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .padding(horizontal = 8.dp)
                                        .focusRequester(seekbarFocusRequester)
                                        .onFocusChanged { isSeekbarFocused = it.isFocused || it.hasFocus }
                                        .onPreviewKeyEvent { keyEvent ->
                                            if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                                when (keyEvent.nativeKeyEvent.keyCode) {
                                                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                                        seekNativeBy(-10_000L)
                                                        interactionTick++
                                                        true
                                                    }
                                                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                                                        seekNativeBy(10_000L)
                                                        interactionTick++
                                                        true
                                                    }
                                                    KeyEvent.KEYCODE_DPAD_UP -> {
                                                        runCatching { qualityButtonFocusRequester.requestFocus() }
                                                        interactionTick++
                                                        true
                                                    }
                                                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                                                        val focused = runCatching { controlsEntryFocusRequester.requestFocus() }.isSuccess
                                                        interactionTick++
                                                        focused
                                                    }
                                                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                                                        togglePlayPause()
                                                        interactionTick++
                                                        true
                                                    }
                                                    else -> false
                                                }
                                            } else {
                                                false
                                            }
                                        }
                                        .focusable()
                                        .pointerInput(Unit) {
                                            detectTapGestures { offset ->
                                                val inset = latestThumbInsetPx
                                                val usableWidth = (size.width - inset * 2f).coerceAtLeast(1f)
                                                val rawFrac = ((offset.x - inset) / usableWidth).coerceIn(0f, 1f)
                                                val fraction = 1f - rawFrac
                                                val target = (fraction * latestMaxDur).toLong()
                                                latestSeekTo(target)
                                                interactionTick++
                                            }
                                        }
                                        .pointerInput(Unit) {
                                            detectHorizontalDragGestures(
                                                onDragStart = { offset ->
                                                    val inset = latestThumbInsetPx
                                                    val usableWidth = (size.width - inset * 2f).coerceAtLeast(1f)
                                                    val rawFrac = ((offset.x - inset) / usableWidth).coerceIn(0f, 1f)
                                                    dragFraction = 1f - rawFrac
                                                    interactionTick++
                                                },
                                                onHorizontalDrag = { change, _ ->
                                                    change.consume()
                                                    val inset = latestThumbInsetPx
                                                    val usableWidth = (size.width - inset * 2f).coerceAtLeast(1f)
                                                    val rawFrac = ((change.position.x - inset) / usableWidth).coerceIn(0f, 1f)
                                                    dragFraction = 1f - rawFrac
                                                    interactionTick++
                                                },
                                                onDragEnd = {
                                                    dragFraction?.let { frac ->
                                                        val target = (frac * latestMaxDur).toLong()
                                                        latestSeekTo(target)
                                                    }
                                                    dragFraction = null
                                                    interactionTick++
                                                },
                                                onDragCancel = {
                                                    dragFraction = null
                                                }
                                            )
                                        }
                                        .testTag("player_seekbar_line")
                                ) {
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(24.dp)
                                    ) {
                                        val centerY = size.height / 2f
                                        val startX = thumbInsetPx
                                        val usableWidth = (size.width - thumbInsetPx * 2f).coerceAtLeast(1f)
                                        val trackHeightPx = trackHeightDp.toPx()
                                        val trackTop = centerY - trackHeightPx / 2f
                                        val corner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)
                                        val activeWidth = (usableWidth * currentFraction).coerceIn(0f, usableWidth)
                                        val thumbX = startX + usableWidth - activeWidth
                                        val thumbRadiusPx = thumbRadiusDp.toPx()

                                        // Tight subtle glow around the thin line when focused on TV D-Pad
                                        if (isSeekbarFocused) {
                                            val glowPad = 3.dp.toPx()
                                            drawRoundRect(
                                                color = FocusBorderGlow.copy(alpha = 0.35f),
                                                topLeft = Offset(startX - glowPad, trackTop - glowPad),
                                                size = Size(usableWidth + glowPad * 2f, trackHeightPx + glowPad * 2f),
                                                cornerRadius = CornerRadius((trackHeightPx + glowPad * 2f) / 2f)
                                            )
                                        }

                                        // Inactive slim background track
                                        drawRoundRect(
                                            color = Color.White.copy(alpha = if (isSeekbarFocused) 0.38f else 0.25f),
                                            topLeft = Offset(startX, trackTop),
                                            size = Size(usableWidth, trackHeightPx),
                                            cornerRadius = corner
                                        )

                                        // Active slim progress track (always right-to-left)
                                        if (activeWidth > 0f) {
                                            drawRoundRect(
                                                color = if (isSeekbarFocused) CinemaGold else CinemaRed,
                                                topLeft = Offset(thumbX, trackTop),
                                                size = Size(activeWidth, trackHeightPx),
                                                cornerRadius = corner
                                            )
                                        }

                                        // Crisp focus halo around the thumb
                                        if (isSeekbarFocused) {
                                            drawCircle(
                                                color = FocusBorderGlow.copy(alpha = 0.45f),
                                                radius = thumbRadiusPx + 3.dp.toPx(),
                                                center = Offset(thumbX, centerY)
                                            )
                                        }

                                        // Slim circular thumb
                                        drawCircle(
                                            color = if (isSeekbarFocused) Color.White else CinemaGold,
                                            radius = thumbRadiusPx,
                                            center = Offset(thumbX, centerY)
                                        )
                                    }
                                }

                                Text(
                                    text = formatDurationMs(nativeDurationMs),
                                    color = TextGray,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    // Bottom bar: Reload + Mandatory Arabic Subtitle Sync + Integrated Servers Box + Episodes
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            var isReloadFocused by remember { mutableStateOf(false) }
                            OutlinedButton(
                                onClick = {
                                    if (isUsingNativePlayer) {
                                        exoPlayerInstance?.seekTo(0L)
                                        exoPlayerInstance?.prepare()
                                        exoPlayerInstance?.play()
                                    } else {
                                        resetServerVerificationState()
                                        isLoading = true
                                        sniffedStream = null
                                        webViewInstance?.let { loadUrlInWebView(it, activeUrl) }
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (isReloadFocused) CinemaGold else Color.Transparent,
                                    contentColor = if (isReloadFocused) CinemaBlack else TextWhite
                                ),
                                modifier = Modifier
                                    .onFocusChanged { isReloadFocused = it.isFocused }
                                    .border(
                                        1.5.dp,
                                        if (isReloadFocused) FocusBorderGlow else TextGray.copy(alpha = 0.4f),
                                        RoundedCornerShape(8.dp)
                                    )
                            ) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = if (isReloadFocused) CinemaBlack else CinemaGold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("إعادة تحميل", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }

                            // Prominent Subtitle Picker Button + Sync Controls
                            var isSubPickFocused by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSubPickFocused) CinemaGold else CinemaSurfaceVariant)
                                    .border(
                                        width = if (isSubPickFocused) 2.dp else 1.dp,
                                        color = if (isSubPickFocused) FocusBorderGlow else CinemaCyan.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .onFocusChanged { isSubPickFocused = it.isFocused }
                                    .clickable { showSubtitlePicker = true }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                    .testTag("btn_pick_subtitle"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Subtitles,
                                        contentDescription = "اختر الترجمة",
                                        tint = if (isSubPickFocused) CinemaBlack else CinemaGold,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (subtitlesEnabled) "الترجمة" else "الترجمة (متوقفة)",
                                        color = if (isSubPickFocused) CinemaBlack else TextWhite,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Embedded Audio & Subtitles Button
                            var isAudioSubsFocused by remember { mutableStateOf(false) }
                            val embeddedTotalCount = availableEmbeddedAudioTracks.size + availableEmbeddedSubtitleTracks.size
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            isAudioSubsFocused -> CinemaGold
                                            embeddedSubtitlesEnabled && selectedEmbeddedSubtitleTrackId != null -> CinemaCyan.copy(alpha = 0.2f)
                                            else -> CinemaSurfaceVariant
                                        }
                                    )
                                    .border(
                                        width = if (isAudioSubsFocused) 2.dp else 1.dp,
                                        color = when {
                                            isAudioSubsFocused -> FocusBorderGlow
                                            embeddedSubtitlesEnabled && selectedEmbeddedSubtitleTrackId != null -> CinemaCyan
                                            else -> CinemaGold.copy(alpha = 0.65f)
                                        },
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .onFocusChanged { isAudioSubsFocused = it.isFocused }
                                    .clickable { showAudioSubtitlesModal = true }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                    .testTag("btn_audio_subtitles"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Audiotrack,
                                        contentDescription = "الصوت والترجمات المدمجة",
                                        tint = if (isAudioSubsFocused) CinemaBlack else CinemaGold,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (embeddedTotalCount > 0) {
                                            "صوت وترجمة ($embeddedTotalCount)"
                                        } else {
                                            "صوت وترجمة"
                                        },
                                        color = if (isAudioSubsFocused) CinemaBlack else TextWhite,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }

                            // Smart AI Subtitle Sync / Live Dialogue Translation Button
                            var isAiSubFocused by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            isAiSubFocused -> CinemaGold
                                            aiSmartSubtitlesEnabled -> CinemaCyan.copy(alpha = 0.22f)
                                            else -> CinemaSurfaceVariant
                                        }
                                    )
                                    .border(
                                        width = if (isAiSubFocused) 2.dp else 1.dp,
                                        color = when {
                                            isAiSubFocused -> FocusBorderGlow
                                            aiSmartSubtitlesEnabled -> CinemaCyan
                                            else -> TextGray.copy(alpha = 0.4f)
                                        },
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .onFocusChanged { isAiSubFocused = it.isFocused }
                                    .clickable { triggerSmartAiSubtitleSync() }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                    .testTag("btn_ai_smart_sub"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "ترجمة ذكية بالذكاء الاصطناعي",
                                        tint = when {
                                            isAiSubFocused -> CinemaBlack
                                            aiSmartSubtitlesEnabled -> CinemaCyan
                                            else -> TextGray
                                        },
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = when {
                                            isAiSyncing || pendingSmartSync -> "مزامنة..."
                                            isSmartSyncActive -> "AI متزامنة"
                                            aiSmartSubtitlesEnabled -> "AI ذكية"
                                            else -> "AI متوقفة"
                                        },
                                        color = when {
                                            isAiSubFocused -> CinemaBlack
                                            aiSmartSubtitlesEnabled -> CinemaCyan
                                            else -> TextWhite
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CinemaSurface)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (subtitleOffsetMs == 0L) "تزامن:" else formatOffsetSec(subtitleOffsetMs),
                                    color = if (subtitleOffsetMs == 0L) TextGray else CinemaGold,
                                    fontSize = 10.sp,
                                    fontWeight = if (subtitleOffsetMs == 0L) FontWeight.Normal else FontWeight.Bold
                                )

                                var isSubMinusFocused by remember { mutableStateOf(false) }
                                Text(
                                    text = "-1ث",
                                    color = if (isSubMinusFocused) CinemaBlack else TextWhite,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isSubMinusFocused) CinemaGold else CinemaSurfaceVariant)
                                        .border(1.dp, if (isSubMinusFocused) FocusBorderGlow else Color.Transparent, RoundedCornerShape(4.dp))
                                        .onFocusChanged { isSubMinusFocused = it.isFocused }
                                        .clickable {
                                            subtitleOffsetMs -= 1000L
                                            triggerHudBanner("💬 إزاحة الترجمة: ${formatOffsetSec(subtitleOffsetMs)}")
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )

                                var isSubPlusFocused by remember { mutableStateOf(false) }
                                Text(
                                    text = "+1ث",
                                    color = if (isSubPlusFocused) CinemaBlack else TextWhite,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isSubPlusFocused) CinemaGold else CinemaSurfaceVariant)
                                        .border(1.dp, if (isSubPlusFocused) FocusBorderGlow else Color.Transparent, RoundedCornerShape(4.dp))
                                        .onFocusChanged { isSubPlusFocused = it.isFocused }
                                        .clickable {
                                            subtitleOffsetMs += 1000L
                                            triggerHudBanner("💬 إزاحة الترجمة: ${formatOffsetSec(subtitleOffsetMs)}")
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )

                                var isSubReloadFocused by remember { mutableStateOf(false) }
                                Text(
                                    text = "تحديث",
                                    color = if (isSubReloadFocused) CinemaBlack else CinemaGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isSubReloadFocused) CinemaGold else CinemaSurfaceVariant)
                                        .border(1.dp, if (isSubReloadFocused) FocusBorderGlow else Color.Transparent, RoundedCornerShape(4.dp))
                                        .onFocusChanged { isSubReloadFocused = it.isFocused }
                                        .clickable {
                                            selectedSubtitleTrack = null
                                            userSelectedOnlineSubtitleThisStream = true
                                            userManuallyEnabledSubsThisStream = true
                                            subtitlesAutoDisabledForArabicAudio = false
                                            embeddedSubtitlesEnabled = false
                                            selectedEmbeddedSubtitleTrackId = null
                                            subtitlesEnabled = true
                                            liveAiError = null
                                            hasAutoAlignedCurrentStream = false
                                            subtitleReloadTrigger++
                                            triggerHudBanner("💬 إعادة جلب الترجمة الذكية...")
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }

                            // Dedicated Integrated Servers Box beside Subtitles for smooth D-Pad navigation
                            var isServersBoxFocused by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .focusRequester(controlsEntryFocusRequester)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isServersBoxFocused) CinemaRed else CinemaSurfaceVariant
                                    )
                                    .border(
                                        width = if (isServersBoxFocused) 2.dp else 1.dp,
                                        color = if (isServersBoxFocused) FocusBorderGlow else CinemaGold.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .onFocusChanged { isServersBoxFocused = it.isFocused }
                                    .clickable { showServerPicker = true }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                    .testTag("btn_show_servers_box"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Dns,
                                        contentDescription = "عرض السيرفرات",
                                        tint = if (isServersBoxFocused) Color.White else CinemaGold,
                                        modifier = Modifier.size(15.dp)
                                    )
                                        val serverNumLabel = currentServer.name.substringAfter("(").substringBefore(")").trim().ifBlank { "سيرفر ${serverIndex + 1}" }
                                        Text(
                                            text = "السيرفرات: $serverNumLabel (${serverIndex + 1}/${orderedServers.size})",
                                            color = if (isServersBoxFocused) Color.White else TextWhite,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                }
                            }
                        }

                        if (isTv) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (episode > 1) {
                                    var isPrevEpFocused by remember { mutableStateOf(false) }
                                    Button(
                                        onClick = { episode -= 1 },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isPrevEpFocused) CinemaGold else CinemaSurface,
                                            contentColor = if (isPrevEpFocused) CinemaBlack else Color.White
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .onFocusChanged { isPrevEpFocused = it.isFocused }
                                            .border(1.5.dp, if (isPrevEpFocused) FocusBorderGlow else Color.Transparent, RoundedCornerShape(8.dp))
                                    ) {
                                        Icon(Icons.Default.SkipPrevious, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("الحلقة ${episode - 1}", fontSize = 11.sp)
                                    }
                                }

                                var isNextEpFocused by remember { mutableStateOf(false) }
                                Button(
                                    onClick = { episode += 1 },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isNextEpFocused) CinemaGold else CinemaSurface,
                                        contentColor = if (isNextEpFocused) CinemaBlack else Color.White
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .onFocusChanged { isNextEpFocused = it.isFocused }
                                        .border(1.5.dp, if (isNextEpFocused) FocusBorderGlow else Color.Transparent, RoundedCornerShape(8.dp))
                                ) {
                                    Text("الحلقة ${episode + 1}", fontSize = 11.sp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(Icons.Default.SkipNext, contentDescription = null, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }
        }



        if (showServerPicker) {
            ServerPickerModal(
                selectedServer = currentServer,
                servers = orderedServers,
                favoriteServerId = favoriteServerId,
                onSelectServer = { server ->
                    serverIndex = orderedServers.indexOfFirst { it.id == server.id }.coerceAtLeast(0)
                    autoSwitchAttempts = 0
                    resetServerVerificationState()
                    currentServerAttemptStartedAtMs = SystemClock.elapsedRealtime()
                    isLoading = true
                    hasBridgeTime = false
                    isUsingNativePlayer = false
                    nativePlaybackStarted = false
                    nativeIsBuffering = false
                    showBufferingOverlay = false
                    webFallbackRevealed = false
                    sniffedStream = null
                    resumeBackgroundWebView(webViewInstance)
                    Toast.makeText(context, "تم اختيار سيرفر: ${server.name}", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { showServerPicker = false }
            )
        }

        if (showSubtitlePicker) {
            SubtitlePickerModal(
                tracks = availableSubtitleTracks,
                selectedTrack = selectedSubtitleTrack,
                subtitlesEnabled = subtitlesEnabled,
                isLoadingTracks = isLoadingSubtitleList,
                isAiPickingBest = isAiPickingBestSubtitle,
                onAiPickBestSubtitle = if (tmdbId > 0) {
                    {
                        if (!isAiPickingBestSubtitle) {
                            isAiPickingBestSubtitle = true
                            triggerHudBanner("✨ جاري تحليل الترجمات لاختيار الأقرب للفيلم...")
                            playerCoroutineScope.launch {
                                val result = subtitleManager.pickClosestSubtitleWithAi(
                                    tmdbId = tmdbId,
                                    isTv = isTv,
                                    season = season,
                                    episode = episode,
                                    movieTitle = title,
                                    videoDurationMs = nativeDurationMs,
                                    videoHeight = activeVideoHeight,
                                    streamUrlHint = activePlayerStreamUrl ?: sniffedStream?.streamUrl,
                                    spokenAnchors = recentEnglishAnchors
                                )
                                isAiPickingBestSubtitle = false
                                if (result != null) {
                                    subtitleCues = result.cues
                                    subtitleOffsetMs = 0L
                                    userSelectedOnlineSubtitleThisStream = true
                                    userManuallyEnabledSubsThisStream = true
                                    subtitlesAutoDisabledForArabicAudio = false
                                    subtitlesEnabled = true
                                    embeddedSubtitlesEnabled = false
                                    selectedEmbeddedSubtitleTrackId = null
                                    embeddedCueRawText = null
                                    activeOnlineCueText = null
                                    liveAiArabicText = null
                                    liveAiError = null
                                    userForcedAiTranslation = false
                                    isSmartSyncActive = false
                                    pendingSmartSync = false
                                    val selector = exoPlayerInstance?.trackSelector as? DefaultTrackSelector
                                    if (selector != null) {
                                        selector.setParameters(
                                            selector.buildUponParameters()
                                                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                        )
                                    }
                                    skipNextTrackReloadKey = "${result.track.id}|${result.track.url}"
                                    selectedSubtitleTrack = result.track
                                    availableSubtitleTracks = availableSubtitleTracks.map { item ->
                                        if (item.url == result.track.url) {
                                            item.copy(
                                                isAiBestMatch = true,
                                                aiMatchReason = result.reasonAr
                                            )
                                        } else {
                                            item.copy(isAiBestMatch = false, aiMatchReason = null)
                                        }
                                    }
                                    val status = if (result.usedAi) {
                                        "ترجمة عربية الأقرب للفيلم (AI) • ${result.reasonAr}"
                                    } else {
                                        "ترجمة عربية مطابقة • ${result.reasonAr}"
                                    }
                                    subtitleStatusLabel = status
                                    showSubtitlePicker = false
                                    triggerHudBanner("✅ $status")
                                } else {
                                    triggerHudBanner("⚠️ لم تتوفر ترجمة عربية متاحة — جرّب الترجمة الذكية AI")
                                }
                            }
                        }
                    }
                } else {
                    null
                },
                onSelectTrack = { track ->
                    if (track.isEmbeddedStream) {
                        val embeddedArabic = availableEmbeddedSubtitleTracks.firstOrNull { it.isSupported && it.isArabicTrack }
                        if (embeddedArabic != null) {
                            selectEmbeddedSubtitleTrack(embeddedArabic)
                        } else {
                            userSelectedOnlineSubtitleThisStream = false
                            userManuallyEnabledSubsThisStream = true
                            subtitlesAutoDisabledForArabicAudio = false
                            subtitlesEnabled = true
                            aiSmartSubtitlesEnabled = true
                            embeddedSubtitlesEnabled = false
                            selectedEmbeddedSubtitleTrackId = null
                            selectedSubtitleTrack = track
                            liveAiError = null
                            // Ensure ExoPlayer keeps decoding embedded text cues for live AI translation
                            val player = exoPlayerInstance
                            val selector = player?.trackSelector as? DefaultTrackSelector
                            val englishEmbedded = availableEmbeddedSubtitleTracks.firstOrNull { it.isSupported && it.isEnglishTrack }
                            val engGroup = englishEmbedded?.let { player?.currentTracks?.groups?.getOrNull(it.groupIndex) }
                            if (selector != null) {
                                var params = selector.buildUponParameters()
                                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                if (englishEmbedded != null && engGroup != null && engGroup.type == C.TRACK_TYPE_TEXT) {
                                    params = params.setOverrideForType(
                                        TrackSelectionOverride(engGroup.mediaTrackGroup, englishEmbedded.trackIndex)
                                    )
                                }
                                selector.setParameters(params)
                            }
                            triggerHudBanner("💬 ترجمة عربية ذكية AI متزامنة مع الصوت")
                        }
                    } else {
                        val isSameTrack = selectedSubtitleTrack?.url == track.url &&
                            selectedSubtitleTrack?.id == track.id
                        userSelectedOnlineSubtitleThisStream = true
                        userManuallyEnabledSubsThisStream = true
                        subtitlesAutoDisabledForArabicAudio = false
                        subtitlesEnabled = true
                        embeddedSubtitlesEnabled = false
                        selectedEmbeddedSubtitleTrackId = null
                        embeddedCueRawText = null
                        activeOnlineCueText = null
                        liveAiArabicText = null
                        liveAiError = null
                        subtitleOffsetMs = 0L
                        pendingSmartSync = false
                        isSmartSyncActive = false
                        userForcedAiTranslation = false
                        val selector = exoPlayerInstance?.trackSelector as? DefaultTrackSelector
                        if (selector != null) {
                            selector.setParameters(
                                selector.buildUponParameters()
                                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            )
                        }
                        selectedSubtitleTrack = track
                        if (isSameTrack) {
                            subtitleReloadTrigger++
                        }
                        triggerHudBanner("💬 جاري تحميل الترجمة: ${track.fileName.ifBlank { "عربي أونلاين" }}")
                    }
                },
                onDisableSubtitles = {
                    appliedAutoEmbeddedSubtitle = true
                    userSelectedOnlineSubtitleThisStream = false
                    userManuallyEnabledSubsThisStream = false
                    subtitlesAutoDisabledForArabicAudio = false
                    subtitlesEnabled = false
                    embeddedSubtitlesEnabled = false
                    selectedEmbeddedSubtitleTrackId = null
                    triggerHudBanner("💬 تم إيقاف الترجمة")
                },
                onDismiss = { showSubtitlePicker = false }
            )
        }

        if (showAudioSubtitlesModal) {
            AudioSubtitlesModal(
                audioTracks = availableEmbeddedAudioTracks,
                subtitleTracks = availableEmbeddedSubtitleTracks,
                selectedAudioTrackId = selectedEmbeddedAudioTrackId,
                selectedSubtitleTrackId = selectedEmbeddedSubtitleTrackId,
                embeddedSubtitlesEnabled = embeddedSubtitlesEnabled,
                isUsingNativePlayer = isUsingNativePlayer,
                onSelectAudioTrack = { track -> selectEmbeddedAudioTrack(track) },
                onSelectSubtitleTrack = { track -> selectEmbeddedSubtitleTrack(track) },
                onOpenOnlineSubtitles = { showSubtitlePicker = true },
                onDismiss = { showAudioSubtitlesModal = false }
            )
        }

        if (showStreamQualityModal) {
            StreamQualityModal(
                serverName = currentServer.name,
                activeStream = sniffedStream,
                discoveredStreams = discoveredStreams,
                activeResolution = activeVideoResolution,
                activeBitrateBps = activeVideoBitrateBps,
                activeDecoderName = activeVideoDecoderName,
                activeDecoderIsHardware = activeVideoDecoderIsHardware,
                isUsingNativePlayer = isUsingNativePlayer,
                qualityMode = videoQualityMode,
                qualityTracks = availableQualityTracks,
                manualTrackSelectedId = manualQualityTrackId,
                onlyMainMaster = isVidlyProActive,
                onSelectQualityMode = { mode -> applyQualityMode(mode) },
                onSelectQualityTrack = { track -> applySpecificQualityTrack(track) },
                onSelectStream = { stream -> switchToDiscoveredStream(stream) },
                onCopyStreamUrl = { url ->
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Stream URL", url))
                    Toast.makeText(context, "تم نسخ رابط البث", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { showStreamQualityModal = false }
            )
        }

        if (showExtractorInfo) {
            val shownUrl = sniffedStream?.streamUrl ?: activeUrl
            Dialog(onDismissRequest = { showExtractorInfo = false }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(CinemaDark)
                        .border(1.dp, CinemaGold.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        .padding(20.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Dns,
                                contentDescription = null,
                                tint = CinemaGold,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "حالة المشغل المدمج والترجمة و HDR",
                                color = TextWhite,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "محرك التشغيل: ${if (isUsingNativePlayer) "المشغل المدمج الأصلي (Media3 ExoPlayer)" else "المشغل المدمج"}",
                            color = CinemaGold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        val serverNumLabelInfo = currentServer.name.substringAfter('(').substringBefore(')').trim().ifBlank { "سيرفر ${serverIndex + 1}" }
                        Text(
                            text = "السيرفر: $serverNumLabelInfo",
                            color = TextWhite,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "الترجمة العربية: $subtitleStatusLabel (${subtitleCues.size} سطر)",
                            color = CinemaCyan,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "الترجمة الذكية AI: ${if (aiSmartSubtitlesEnabled) "مفعّلة (لجميع السيرفرات)" else "متوقفة"} • نمط الذكاء: ${if (hasEmbeddedSubtitles) "تزامن صوتي فوري 100%" else "ذكاء اصطناعي فائق التزامن (Gemini)"}",
                            color = TextWhite,
                            fontSize = 12.sp
                        )
                        if (subtitleOffsetMs != 0L) {
                            Text(
                                text = "إزاحة التزامن: ${formatOffsetSec(subtitleOffsetMs)}",
                                color = CinemaGold,
                                fontSize = 12.sp
                            )
                        }
                        if (!liveAiError.isNullOrBlank()) {
                            Text(
                                text = "ملاحظة الترجمة الفورية: $liveAiError",
                                color = CinemaRed,
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val sshfeTelemetry by sshfeEngine.telemetry.collectAsStateWithLifecycle()
                        Text(
                            text = "محرك SSHFE: ${sshfeTelemetry.statusLabelAr} • ${sshfeTelemetry.networkTier.labelAr}",
                            color = CinemaGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (sshfeTelemetry.active) {
                            Text(
                                text = "تفاصيل SSHFE: ${sshfeTelemetry.manifestTypeLabel} • ${sshfeTelemetry.encryptionLabel} • تمهيد مسبق: ${sshfeTelemetry.prewarmedCount}" +
                                    if (sshfeTelemetry.blockedUnsafeRequests > 0) " • محظور: ${sshfeTelemetry.blockedUnsafeRequests}" else "",
                                color = TextGray,
                                fontSize = 11.sp
                            )
                        }
                        val decoderStatus = mediaCodecDecoder.snapshot()
                        Text(
                            text = "محرك فك الترميز: ${hwAccelMode.labelAr}",
                            color = CinemaCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "حالة MediaCodec Hardware Decoder: ${decoderStatus.statusLabelAr}",
                            color = CinemaCyan,
                            fontSize = 11.sp
                        )
                        if (!activeVideoDecoderName.isNullOrBlank()) {
                            val typeLabel = when {
                                activeVideoDecoderIsHardware == true && activeVideoDecoderIsAdaptive -> "عتاد تكيفي (Adaptive HW)"
                                activeVideoDecoderIsHardware == true -> "عتاد قياسي (Hardware)"
                                activeVideoDecoderIsHardware == false -> "معالجة برمجية (Software)"
                                else -> "غير محدد"
                            }
                            Text(
                                text = "مفكّك MediaCodec الفعلي: $activeVideoDecoderName • $typeLabel",
                                color = if (activeVideoDecoderIsHardware == true) CinemaCyan else CinemaGold,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val currentDroppedFrames = droppedVideoFramesCounter[0]
                            val initNote = if (decoderStatus.initDurationMs > 0L) " • تهيئة: ${decoderStatus.initDurationMs}ms" else ""
                            val maxResNote = decoderStatus.maxResolutionLabel?.let { " • أقصى دقة: $it" }.orEmpty()
                            Text(
                                text = "الإطارات المتساقطة: $currentDroppedFrames$initNote$maxResNote",
                                color = if (currentDroppedFrames > 15) CinemaRed else TextGray,
                                fontSize = 11.sp
                            )
                        }
                        if (deviceHardwareCodecs.isNotEmpty()) {
                            Text(
                                text = "عتاد MediaCodec المدعوم: " + deviceHardwareCodecs.joinToString(" • ") {
                                    val adaptiveTag = if (it.isAdaptive) " ★ Adaptive" else ""
                                    val resTag = it.maxResolutionLabel?.let { res -> " $res" }.orEmpty()
                                    "${it.formatLabel} (${it.decoderName}$adaptiveTag$resTag)"
                                },
                                color = TextGray,
                                fontSize = 10.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "معالجة ألوان GPU: ${hdrPreset.titleAr}",
                            color = TextWhite,
                            fontSize = 12.sp
                        )
                        if (!activeVideoResolution.isNullOrBlank()) {
                            Text(
                                text = "الدقة الفعلية: $activeVideoResolution" +
                                    if (activeVideoBitrateBps > 0) " • ${formatBitrateMbps(activeVideoBitrateBps)}" else "",
                                color = CinemaGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (availableQualityTracks.isNotEmpty()) {
                            val listSummary = availableQualityTracks.joinToString(" • ") { it.badge }
                            Text(
                                text = "الجودات المتاحة في البث (${availableQualityTracks.size}): $listSummary",
                                color = CinemaCyan,
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (discoveredStreams.isNotEmpty()) {
                            Text(
                                text = "عدد روابط البث المكتشفة: ${NativeStreamSniffer.filterStreamsForServer(discoveredStreams, isVidlyProActive).size}",
                                color = TextGray,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = shownUrl,
                            color = TextGray,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(CinemaSurface)
                                .padding(8.dp)
                                .fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Stream URL", shownUrl))
                                    Toast.makeText(context, "تم نسخ الرابط", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaSurfaceVariant),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("نسخ الرابط", fontSize = 12.sp)
                            }

                            Button(
                                onClick = { showExtractorInfo = false },
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("إغلاق", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val finalPos = exoPlayerInstance?.currentPosition?.coerceAtLeast(0L) ?: playbackPosMs
            val finalDur = exoPlayerInstance?.duration?.coerceAtLeast(0L) ?: nativeDurationMs
            if (tmdbId > 0 && finalPos >= 3_000L) {
                onSaveProgress(season, episode, finalPos, finalDur, currentServer.id)
            }
            runCatching { CookieManager.getInstance().flush() }
            releaseCurrentExoPlayerSafely()
            runCatching {
                val wv = webViewInstance
                wv?.resumeTimers()
                (wv?.parent as? ViewGroup)?.removeView(wv)
                wv?.stopLoading()
                wv?.destroy()
            }
            webViewInstance = null
            runCatching {
                sshfeEngine.reset()
                sharedOkHttpClient.connectionPool.evictAll()
            }
        }
    }
}

private fun formatDurationMs(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

private fun formatOffsetSec(offsetMs: Long): String {
    val sec = offsetMs / 1000.0
    val sign = if (sec > 0) "+" else ""
    return String.format(Locale.US, "%s%.1fث", sign, sec)
}
