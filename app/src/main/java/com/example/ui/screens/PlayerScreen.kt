package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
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
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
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
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.extractor.NativeStreamSniffer
import com.example.data.extractor.SniffedStream
import com.example.data.model.StreamServer
import com.example.player.MediaCodecHardwareHelper
import com.example.data.subtitles.RemoteSubtitleTrack
import com.example.data.subtitles.SubtitleCue
import com.example.data.subtitles.SubtitleLoadState
import com.example.data.subtitles.SubtitleManager
import com.example.data.subtitles.SubtitleParser
import com.example.ui.components.InnerSourcesModal
import com.example.ui.components.PageSubServer
import com.example.ui.components.ServerPickerModal
import com.example.ui.components.SubtitlePickerModal
import com.example.ui.components.VideoTrackOption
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val WEB_TV_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

private const val STANDARD_CHROME_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

private fun isVidlyProUrl(url: String): Boolean {
    return url.contains("vidly.pro/", ignoreCase = true)
}

private fun buildVidlyIframeHtml(streamUrl: String): String {
    val safeUrl = streamUrl.replace("\"", "&quot;")
    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
          <style>
            html, body {
              margin: 0;
              padding: 0;
              width: 100%;
              height: 100%;
              overflow: hidden;
              background: #000000;
            }
            iframe {
              border: 0;
              width: 100%;
              height: 100%;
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
            allowfullscreen
            allow="autoplay; encrypted-media; picture-in-picture"
          ></iframe>
        </body>
        </html>
    """.trimIndent()
}

private val INNER_SERVER_SCANNER_JS = """
(function() {
    window.__cinemaInnerServerMap = window.__cinemaInnerServerMap || {};
    window.__cinemaInnerServerSeq = window.__cinemaInnerServerSeq || 0;
    var kwRegex = /(server|srv|source|mirror|provider|host|backup|vidplay|megacloud|upcloud|filemoon|streamtape|voe|dood|mixdrop|vidcloud|hdvid|embed|alpha|beta|gamma|delta|pro|sub|dub|سيرفر|مصدر|مشغل|احتياطي|جودة)/i;
    var excludeRegex = /(play|pause|mute|unmute|volume|fullscreen|pip|picture|settings|close|exit|back|next|prev|forward|rewind|skip|share|download|like|dislike|report|comment|login|sign|home|search|season|episode|ep\s*\d|حلقة|موسم|رجوع|إغلاق|مشاركة|تحميل|إعدادات|ترجمة|subtitle|caption|cc\b)/i;
    var results = [];
    var seen = {};
    var seenIds = {};

    function isInsideServerContainer(el) {
        var cur = el;
        for (var i = 0; i < 4 && cur; i++) {
            var hint = ((cur.className || '') + ' ' + (cur.id || '') + ' ' + (cur.getAttribute && (cur.getAttribute('aria-label') || cur.getAttribute('data-role') || '') || '')).toString();
            if (/(server|source|mirror|provider|player-list|servers|sources|host|tabs)/i.test(hint)) return true;
            cur = cur.parentElement;
        }
        return false;
    }

    function isElementVisible(el) {
        if (!el) return false;
        var tag = (el.tagName || '').toLowerCase();
        if (tag === 'option') {
            var p = el.parentElement;
            return !p || isElementVisible(p);
        }
        try {
            var rect = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
            if (rect && rect.width > 0 && rect.height > 0) return true;
        } catch (_) {}
        return el.offsetParent !== null;
    }

    function extractDirectMediaUrl(el) {
        if (!el || !el.getAttribute) return '';
        var attrs = ['data-file', 'data-stream', 'data-src', 'data-url', 'data-link', 'data-hls', 'href'];
        for (var i = 0; i < attrs.length; i++) {
            var v = (el.getAttribute(attrs[i]) || '').trim();
            if (/^https?:\/\//i.test(v) && /(\.m3u8|\.mpd|\.mp4|\.mkv|\.webm|format=hls|mime=video|\/master\.txt)/i.test(v)) {
                return v;
            }
        }
        return '';
    }

    function scanDoc(doc) {
        if (!doc) return;
        var selector = '[data-server], [data-source], [data-mirror], [data-embed], [data-provider], [data-hash], [data-url], [data-src], [data-link], [data-file], [data-stream], .server-item, .server-btn, [role="tab"], [role="option"], [role="menuitem"], select option, button, [role="button"], a[data-server], a[data-embed], li';
        var nodes = [];
        try { nodes = doc.querySelectorAll(selector); } catch (_) { return; }
        for (var i = 0; i < nodes.length && results.length < 18; i++) {
            try {
                var el = nodes[i];
                if (!el || (el.children && el.children.length > 6)) continue;
                if (!isElementVisible(el)) continue;
                var tag = (el.tagName || '').toLowerCase();
                var rawText = (el.innerText || el.textContent || el.getAttribute('title') || el.getAttribute('aria-label') || '').replace(/\s+/g, ' ').trim();
                if (!rawText || rawText.length < 2 || rawText.length > 36) continue;
                var directUrl = extractDirectMediaUrl(el);
                var hasDataAttr = !!directUrl || (el.hasAttribute && (
                    el.hasAttribute('data-server') || el.hasAttribute('data-source') ||
                    el.hasAttribute('data-mirror') || el.hasAttribute('data-embed') ||
                    el.hasAttribute('data-provider') || el.hasAttribute('data-url') ||
                    el.hasAttribute('data-src') || el.hasAttribute('data-link')
                ));
                var inContainer = isInsideServerContainer(el);
                if (tag === 'option') {
                    var parentHint = el.parentElement ? ((el.parentElement.name || '') + ' ' + (el.parentElement.id || '') + ' ' + (el.parentElement.className || '') + ' ' + (el.parentElement.getAttribute('aria-label') || '')) : '';
                    if (!/(server|source|mirror|provider|host|سيرفر|مصدر)/i.test(parentHint) && !kwRegex.test(rawText)) continue;
                } else if (tag === 'li' && !hasDataAttr && !inContainer) {
                    continue;
                }
                if (!hasDataAttr && !inContainer && !kwRegex.test(rawText)) continue;
                if (!hasDataAttr && excludeRegex.test(rawText) && !/(server|srv|سيرفر|مصدر)/i.test(rawText)) continue;
                var key = rawText.toLowerCase();
                if (seen[key]) continue;
                seen[key] = true;
                var existingId = el.getAttribute ? el.getAttribute('data-cinema-srv-id') : null;
                var id = (existingId && !seenIds[existingId]) ? existingId : ('srv_' + (window.__cinemaInnerServerSeq++));
                while (seenIds[id]) { id = 'srv_' + (window.__cinemaInnerServerSeq++); }
                seenIds[id] = true;
                try { el.setAttribute('data-cinema-srv-id', id); } catch (_) {}
                window.__cinemaInnerServerMap[id] = el;
                var cls = (el.className || '').toString().toLowerCase();
                var isActive = (tag === 'option' && el.selected) ||
                    (el.getAttribute && el.getAttribute('aria-selected') === 'true') ||
                    cls.indexOf('active') !== -1 || cls.indexOf('selected') !== -1 || cls.indexOf('current') !== -1;
                results.push({ id: id, label: rawText, active: !!isActive, directUrl: directUrl });
            } catch (_) {}
        }
    }

    scanDoc(document);
    document.querySelectorAll('iframe').forEach(function(fr) {
        try { if (fr.contentDocument) scanDoc(fr.contentDocument); } catch (_) {}
    });

    function triggerRealClick(el) {
        if (!el) return false;
        var win = (el.ownerDocument && el.ownerDocument.defaultView) ? el.ownerDocument.defaultView : window;
        var tag = (el.tagName || '').toLowerCase();
        if (tag === 'option' && el.parentElement && (el.parentElement.tagName || '').toLowerCase() === 'select') {
            try {
                var sel = el.parentElement;
                sel.value = el.value;
                el.selected = true;
                sel.dispatchEvent(new win.Event('input', { bubbles: true }));
                sel.dispatchEvent(new win.Event('change', { bubbles: true }));
                return true;
            } catch (_) { return false; }
        }
        try { el.scrollIntoView({ block: 'nearest' }); } catch (_) {}
        try { if (typeof el.focus === 'function') el.focus(); } catch (_) {}
        var evOpts = { bubbles: true, cancelable: true, view: win };
        try {
            if (typeof win.PointerEvent === 'function') {
                el.dispatchEvent(new win.PointerEvent('pointerdown', evOpts));
                el.dispatchEvent(new win.PointerEvent('pointerup', evOpts));
            }
        } catch (_) {}
        try {
            el.dispatchEvent(new win.MouseEvent('mousedown', evOpts));
            el.dispatchEvent(new win.MouseEvent('mouseup', evOpts));
        } catch (_) {}
        try {
            el.click();
            return true;
        } catch (_) {
            try {
                el.dispatchEvent(new win.MouseEvent('click', evOpts));
                return true;
            } catch (__) {
                return false;
            }
        }
    }

    window.__cinemaClickInnerServer = function(targetId, targetLabel) {
        var el = window.__cinemaInnerServerMap && window.__cinemaInnerServerMap[targetId];
        if (el && el.isConnected === false) {
            el = null;
        }
        if (!el && targetId) {
            el = document.querySelector('[data-cinema-srv-id="' + targetId + '"]');
        }
        if (!el && targetId) {
            document.querySelectorAll('iframe').forEach(function(fr) {
                try {
                    if (!el && fr.contentDocument) {
                        el = fr.contentDocument.querySelector('[data-cinema-srv-id="' + targetId + '"]');
                    }
                } catch (_) {}
            });
        }
        if (!el && targetLabel) {
            var wanted = targetLabel.replace(/\s+/g, ' ').trim().toLowerCase();
            function findByLabel(doc) {
                if (!doc || el) return;
                var nodes = [];
                try {
                    nodes = doc.querySelectorAll('[data-server], [data-source], [data-mirror], [data-embed], [data-provider], [data-hash], [data-url], [data-src], [data-link], .server-item, .server-btn, [role="tab"], [role="option"], [role="menuitem"], select option, button, [role="button"], a[data-server], a[data-embed], li');
                } catch (_) { return; }
                for (var i = 0; i < nodes.length; i++) {
                    var n = nodes[i];
                    if (n.isConnected === false) continue;
                    var txt = (n.innerText || n.textContent || n.getAttribute('title') || n.getAttribute('aria-label') || '').replace(/\s+/g, ' ').trim().toLowerCase();
                    if (txt && txt === wanted) {
                        el = n;
                        return;
                    }
                }
            }
            findByLabel(document);
            if (!el) {
                document.querySelectorAll('iframe').forEach(function(fr) {
                    try { if (!el && fr.contentDocument) findByLabel(fr.contentDocument); } catch (_) {}
                });
            }
        }
        if (el) {
            return triggerRealClick(el);
        }
        return false;
    };

    try {
        if (results.length > 0 && window.AndroidPlayerBridge && window.AndroidPlayerBridge.reportInnerServers) {
            window.AndroidPlayerBridge.reportInnerServers(JSON.stringify(results));
        }
    } catch (_) {}
})();
""".trimIndent()

private val NETWORK_STREAM_HOOK_JS = """
(function() {
    var mediaUrlRegex = /https?:\/\/[^\s"'<>\\]+?\.(?:m3u8|mpd|mp4|mkv|webm)(?:\?[^\s"'<>\\]*)?/gi;
    var reported = window.__cinemaReportedUrls || {};
    window.__cinemaReportedUrls = reported;

    function reportUrl(rawUrl, refUrl) {
        if (!rawUrl || typeof rawUrl !== 'string') return;
        var clean = rawUrl.replace(/\\\//g, '/').replace(/\\u0026/g, '&').trim();
        if (!/^https?:\/\//i.test(clean)) return;
        if (/(doubleclick|googlesyndication|popads|adservice|analytics|vtt|srt|\.jpg|\.png|\.webp|\.js|\.css)/i.test(clean)) return;
        if (reported[clean]) return;
        reported[clean] = true;
        try {
            if (window.AndroidPlayerBridge && window.AndroidPlayerBridge.reportDiscoveredStream) {
                window.AndroidPlayerBridge.reportDiscoveredStream(clean, refUrl || location.href);
            }
        } catch (_) {}
    }

    function scanTextForStreams(text, refUrl) {
        if (!text || typeof text !== 'string' || text.length > 250000) return;
        var normalized = text.replace(/\\\//g, '/').replace(/\\u0026/g, '&');
        var matches = normalized.match(mediaUrlRegex);
        if (!matches) return;
        for (var i = 0; i < matches.length && i < 12; i++) {
            reportUrl(matches[i], refUrl);
        }
    }

    function hookWindow(win) {
        if (!win || win.__cinemaNetHooked) return;
        win.__cinemaNetHooked = true;
        var refHref = '';
        try { refHref = win.location.href; } catch (_) {}

        try {
            if (typeof win.fetch === 'function') {
                var origFetch = win.fetch;
                win.fetch = function(input, init) {
                    var reqUrl = (typeof input === 'string') ? input : (input && input.url ? input.url : '');
                    if (reqUrl && /(\.m3u8|\.mpd|\.mp4|\.mkv|\.webm|format=hls)/i.test(reqUrl)) {
                        reportUrl(reqUrl, refHref);
                    }
                    var p = origFetch.apply(this, arguments);
                    try {
                        p.then(function(resp) {
                            try {
                                if (resp && resp.clone) {
                                    var ct = (resp.headers && resp.headers.get && resp.headers.get('content-type') || '').toLowerCase();
                                    if (ct.indexOf('mpegurl') !== -1 || ct.indexOf('dash+xml') !== -1) {
                                        reportUrl(resp.url || reqUrl, refHref);
                                    } else if (ct.indexOf('json') !== -1 || ct.indexOf('text/') !== -1) {
                                        resp.clone().text().then(function(t) { scanTextForStreams(t, refHref); }).catch(function(){});
                                    }
                                }
                            } catch (_) {}
                        }).catch(function(){});
                    } catch (_) {}
                    return p;
                };
            }
        } catch (_) {}

        try {
            if (win.XMLHttpRequest && win.XMLHttpRequest.prototype) {
                var origOpen = win.XMLHttpRequest.prototype.open;
                var origSend = win.XMLHttpRequest.prototype.send;
                win.XMLHttpRequest.prototype.open = function(method, url) {
                    try {
                        this.__cinemaUrl = typeof url === 'string' ? url : String(url || '');
                        if (this.__cinemaUrl && /(\.m3u8|\.mpd|\.mp4|\.mkv|\.webm|format=hls)/i.test(this.__cinemaUrl)) {
                            reportUrl(this.__cinemaUrl, refHref);
                        }
                    } catch (_) {}
                    return origOpen.apply(this, arguments);
                };
                win.XMLHttpRequest.prototype.send = function() {
                    try {
                        var xhr = this;
                        xhr.addEventListener('load', function() {
                            try {
                                var ct = (xhr.getResponseHeader && xhr.getResponseHeader('content-type') || '').toLowerCase();
                                if (ct.indexOf('mpegurl') !== -1 || ct.indexOf('dash+xml') !== -1) {
                                    reportUrl(xhr.responseURL || xhr.__cinemaUrl, refHref);
                                } else if ((xhr.responseType === '' || xhr.responseType === 'text') && xhr.responseText) {
                                    scanTextForStreams(xhr.responseText, refHref);
                                }
                            } catch (_) {}
                        });
                    } catch (_) {}
                    return origSend.apply(this, arguments);
                };
            }
        } catch (_) {}

        try {
            if (win.performance && win.performance.getEntriesByType) {
                var entries = win.performance.getEntriesByType('resource') || [];
                for (var i = 0; i < entries.length; i++) {
                    var name = entries[i] && entries[i].name;
                    if (name && /(\.m3u8|\.mpd|\.mp4|\.mkv|\.webm|format=hls)/i.test(name)) {
                        reportUrl(name, refHref);
                    }
                }
            }
        } catch (_) {}

        try {
            if (win.document) {
                win.document.querySelectorAll('video, source').forEach(function(el) {
                    var src = el.currentSrc || el.src || el.getAttribute('src') || '';
                    if (src && /^https?:\/\//i.test(src) && /(\.m3u8|\.mpd|\.mp4|\.mkv|\.webm|format=hls)/i.test(src)) {
                        reportUrl(src, refHref);
                    }
                });
            }
        } catch (_) {}
    }

    hookWindow(window);
    document.querySelectorAll('iframe').forEach(function(fr) {
        try { if (fr.contentWindow) hookWindow(fr.contentWindow); } catch (_) {}
    });
})();
""".trimIndent()

private class PlayerJsBridge(
    private val onTimeUpdate: (timeMs: Long, isPlaying: Boolean) -> Unit,
    private val onInnerServersFound: (List<PageSubServer>) -> Unit = {},
    private val onStreamDiscovered: (streamUrl: String, referer: String) -> Unit = { _, _ -> }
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

    @JavascriptInterface
    fun reportInnerServers(rawJson: String) {
        runCatching {
            val arr = JSONArray(rawJson)
            val seenIds = mutableSetOf<String>()
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val label = obj.optString("label").trim()
                    val directUrl = obj.optString("directUrl").trim().takeIf { it.isNotBlank() }
                    if (id.isNotBlank() && label.isNotBlank() && seenIds.add(id)) {
                        add(
                            PageSubServer(
                                id = id,
                                label = label,
                                isActive = obj.optBoolean("active", false),
                                directUrl = directUrl
                            )
                        )
                    }
                }
            }
            if (list.isNotEmpty()) {
                onInnerServersFound(list)
            }
        }
    }

    @JavascriptInterface
    fun reportDiscoveredStream(streamUrl: String, referer: String) {
        runCatching {
            val clean = streamUrl.trim()
            if (clean.startsWith("http://", true) || clean.startsWith("https://", true)) {
                onStreamDiscovered(clean, referer.trim())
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
    HD_1080("1080p FHD", "1080p", 1920, 1080, false),
    HD_720("720p HD", "720p", 1280, 720, false),
    SD_480("480p SD", "480p", 854, 480, false);

    fun next(): VideoQualityMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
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
        labelAr = "تسريع عتاد فائق (HW+)",
        badge = "HW+",
        extensionMode = DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON,
        asyncQueueing = true,
        preferSoftwareCodec = false
    ),
    HW(
        labelAr = "تسريع عتاد قياسي (HW)",
        badge = "HW",
        extensionMode = DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF,
        asyncQueueing = false,
        preferSoftwareCodec = false
    ),
    SW(
        labelAr = "معالجة برمجية احتياطية (SW)",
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
    val isVidlyServer = if (!customStreamUrl.isNullOrBlank()) {
        isVidlyProUrl(customStreamUrl)
    } else {
        currentServer.id == "vidly"
    }
    val latestIsVidly by rememberUpdatedState(isVidlyServer)

    var season by remember { mutableIntStateOf(initialSeason) }
    var episode by remember { mutableIntStateOf(initialEpisode) }
    var showServerPicker by remember { mutableStateOf(false) }
    var showInnerSourcesPicker by remember { mutableStateOf(false) }
    var showExtractorInfo by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(true) }
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var lastLoadedWebUrl by remember { mutableStateOf<String?>(null) }
    var customView by remember { mutableStateOf<View?>(null) }

    // Integrated Built-in ExoPlayer vs Web TV Mode State
    var preferBuiltInPlayer by remember { mutableStateOf(true) }
    var sniffedStream by remember { mutableStateOf<SniffedStream?>(null) }
    var isUsingNativePlayer by remember { mutableStateOf(false) }
    var webFallbackRevealed by remember { mutableStateOf(false) }
    var exoPlayerInstance by remember { mutableStateOf<ExoPlayer?>(null) }
    var nativePlayerView by remember { mutableStateOf<PlayerView?>(null) }
    var nativeDurationMs by remember { mutableLongStateOf(0L) }
    var nativeIsBuffering by remember { mutableStateOf(false) }
    var showBufferingOverlay by remember { mutableStateOf(false) }
    var nativePlaybackStarted by remember { mutableStateOf(false) }
    var activeVideoResolution by remember { mutableStateOf<String?>(null) }
    var activeVideoDecoderName by remember { mutableStateOf<String?>(null) }
    var activeVideoDecoderIsHardware by remember { mutableStateOf<Boolean?>(null) }
    val droppedVideoFramesCounter = remember { IntArray(1) }
    val backgroundWebViewBlanked = remember { BooleanArray(1) }
    val isPlayerActive = remember { BooleanArray(1) { true } }
    val deviceHardwareCodecs = remember { MediaCodecHardwareHelper.queryDeviceHardwareCodecs() }
    var pendingModeSwitchPosMs by remember { mutableLongStateOf(0L) }
    var activePlayerStreamUrl by remember { mutableStateOf<String?>(null) }
    val sharedOkHttpClient = remember {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .build()
    }

    // Hardware Acceleration Mode State (Default: HW+ with hardware-first MediaCodec + async queueing)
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

    // Quality & Server Auto State (both default to ON for fast stream reception on any server)
    var videoQualityMode by remember { mutableStateOf(VideoQualityMode.AUTO) }
    var autoServerEnabled by remember { mutableStateOf(true) }

    // Internal Sub-Servers, Captured Mirrors & Stream Variants discovered inside the current server
    var capturedStreams by remember { mutableStateOf<List<SniffedStream>>(emptyList()) }
    var innerVideoTracks by remember { mutableStateOf<List<VideoTrackOption>>(emptyList()) }
    var selectedVideoTrackId by remember { mutableStateOf<String?>(null) }
    var pageSubServers by remember { mutableStateOf<List<PageSubServer>>(emptyList()) }
    var activePageSubServerId by remember { mutableStateOf<String?>(null) }
    var pendingSubServerClickId by remember { mutableStateOf<String?>(null) }
    var pendingSubServerClickLabel by remember { mutableStateOf<String?>(null) }
    var innerSourceSelectionActive by remember { mutableStateOf(false) }
    var innerStreamNonce by remember { mutableIntStateOf(0) }
    var previousStreamUrlBeforeSubSwitch by remember { mutableStateOf<String?>(null) }
    var subSwitchRequestedAtMs by remember { mutableLongStateOf(0L) }

    // Ensure window hardware acceleration is explicitly enabled for smooth video rendering
    LaunchedEffect(context) {
        context.findHostActivity()?.window?.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
    }

    // Continue Watching Resume & Save State
    var hasAppliedInitialSeek by remember(tmdbId, initialSeason, initialEpisode, initialPositionMs) {
        mutableStateOf(false)
    }
    var lastSavedPositionMs by remember { mutableLongStateOf(0L) }

    // Automatic Server Failover State
    var autoSwitchAttempts by remember(tmdbId, season, episode, customStreamUrl) { mutableIntStateOf(0) }
    var hasTriggeredAutoNext by remember(tmdbId, season, episode) { mutableStateOf(false) }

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
    var availableSubtitleTracks by remember { mutableStateOf<List<RemoteSubtitleTrack>>(emptyList()) }
    var isLoadingSubtitleList by remember { mutableStateOf(false) }
    var selectedSubtitleTrack by remember { mutableStateOf<RemoteSubtitleTrack?>(null) }
    var subtitlesEnabled by remember { mutableStateOf(true) }
    var aiSmartSubtitlesEnabled by remember { mutableStateOf(true) }
    var hasEmbeddedSubtitles by remember { mutableStateOf(false) }
    var embeddedSubtitleLang by remember { mutableStateOf<String?>(null) }
    var embeddedCueRawText by remember { mutableStateOf<String?>(null) }
    var embeddedCuePositionMs by remember { mutableLongStateOf(0L) }
    var liveAiArabicText by remember { mutableStateOf<String?>(null) }
    var liveAiError by remember { mutableStateOf<String?>(null) }
    var isAiSyncing by remember { mutableStateOf(false) }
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

    fun loadUrlInWebView(wv: WebView, url: String) {
        lastLoadedWebUrl = url
        if (isVidlyProUrl(url)) {
            wv.loadDataWithBaseURL(
                "https://vidly.pro/",
                buildVidlyIframeHtml(url),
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
            // Do not call wv.pauseTimers(): it freezes JS timers globally across the entire WebView process
            // and breaks React/Next.js/Promise callbacks needed by internal sub-servers.
        }
    }

    fun resumeBackgroundWebView(wv: WebView?) {
        wv ?: return
        runCatching {
            wv.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            wv.visibility = View.VISIBLE
            wv.resumeTimers()
            wv.onResume()
            if (backgroundWebViewBlanked[0]) {
                backgroundWebViewBlanked[0] = false
                lastLoadedWebUrl = null
            } else {
                wv.evaluateJavascript(
                    """
                    (function() {
                        window.__cinemaNativeActive = false;
                        document.querySelectorAll('video').forEach(function(v) {
                            try {
                                v.autoplay = true;
                                v.muted = true;
                                v.style.removeProperty('opacity');
                                v.style.removeProperty('visibility');
                            } catch (_) {}
                        });
                    })();
                    """.trimIndent(),
                    null
                )
            }
        }
    }

    fun dispatchSubServerClickWithRetry(
        wv: WebView,
        clickId: String,
        clickLabel: String,
        attempt: Int = 0
    ) {
        if (!isPlayerActive[0] || wv !== webViewInstance || backgroundWebViewBlanked[0]) return
        val safeId = clickId.replace("\\", "\\\\").replace("'", "\\'").replace("\n", " ")
        val safeLabel = clickLabel.replace("\\", "\\\\").replace("'", "\\'").replace("\n", " ")
        runCatching {
            wv.evaluateJavascript(INNER_SERVER_SCANNER_JS) {
                if (!isPlayerActive[0] || wv !== webViewInstance || backgroundWebViewBlanked[0]) return@evaluateJavascript
                runCatching {
                    wv.evaluateJavascript(
                        "(function(){ return (typeof window.__cinemaClickInnerServer === 'function') ? !!window.__cinemaClickInnerServer('$safeId', '$safeLabel') : false; })()"
                    ) { result ->
                        val clicked = result?.trim() == "true"
                        if (clicked) {
                            if (pendingSubServerClickId == clickId) {
                                pendingSubServerClickId = null
                                pendingSubServerClickLabel = null
                            }
                            runCatching {
                                wv.evaluateJavascript(
                                    """
                                    (function() {
                                        window.__cinemaNativeActive = false;
                                        function wake(doc) {
                                            if (!doc) return;
                                            doc.querySelectorAll('video').forEach(function(v) {
                                                try {
                                                    v.autoplay = true;
                                                    v.muted = true;
                                                    v.style.removeProperty('opacity');
                                                    v.style.removeProperty('visibility');
                                                    if (v.paused && v.play) { v.play().catch(function(){}); }
                                                } catch (_) {}
                                            });
                                        }
                                        wake(document);
                                        document.querySelectorAll('iframe').forEach(function(fr) {
                                            try { if (fr.contentDocument) wake(fr.contentDocument); } catch (_) {}
                                        });
                                        if (typeof window.__cinemaForceAutoPlay === 'function') {
                                            window.__cinemaForceAutoPlay();
                                        }
                                    })();
                                    """.trimIndent(),
                                    null
                                )
                            }
                        } else if (attempt < 5) {
                            mainHandler.postDelayed({
                                dispatchSubServerClickWithRetry(wv, clickId, clickLabel, attempt + 1)
                            }, 1_200L)
                        } else {
                            if (pendingSubServerClickId == clickId) {
                                pendingSubServerClickId = null
                                pendingSubServerClickLabel = null
                            }
                            if (innerSourceSelectionActive && !isUsingNativePlayer) {
                                isLoading = false
                                showControls = true
                                triggerHudBanner("⚠️ لم يُعثر على زر السيرفر الداخلي بعد تحديث الصفحة — جرّب سيرفراً داخلياً آخر")
                            }
                        }
                    }
                }
            }
        }
    }

    // Check immediately if the passed URL is already a direct video stream (.m3u8 / .mp4 / .mpd)
    LaunchedEffect(activeUrl) {
        exoPlayerInstance?.stop()
        exoPlayerInstance?.clearMediaItems()
        isUsingNativePlayer = false
        nativePlaybackStarted = false
        nativeIsBuffering = false
        showBufferingOverlay = false
        webFallbackRevealed = false
        nativeDurationMs = 0L
        playbackPosMs = 0L
        hasBridgeTime = false
        activeVideoResolution = null
        activeVideoDecoderName = null
        activeVideoDecoderIsHardware = null
        droppedVideoFramesCounter[0] = 0
        pendingModeSwitchPosMs = 0L
        activePlayerStreamUrl = null
        capturedStreams = emptyList()
        innerVideoTracks = emptyList()
        selectedVideoTrackId = null
        pageSubServers = emptyList()
        activePageSubServerId = null
        pendingSubServerClickId = null
        pendingSubServerClickLabel = null
        innerSourceSelectionActive = false
        previousStreamUrlBeforeSubSwitch = null
        subSwitchRequestedAtMs = 0L
        activeOnlineCueText = null
        hasEmbeddedSubtitles = false
        embeddedSubtitleLang = null
        embeddedCueRawText = null
        liveAiArabicText = null
        liveAiError = null
        isLoading = true

        if (NativeStreamSniffer.isDirectMediaUrl(activeUrl)) {
            sniffedStream = NativeStreamSniffer.buildSniffedStream(
                streamUrl = activeUrl,
                pageUrl = activeUrl,
                requestHeaders = null,
                userAgent = WEB_TV_USER_AGENT
            )
        } else {
            sniffedStream = null
            webViewInstance?.let { wv ->
                resumeBackgroundWebView(wv)
                loadUrlInWebView(wv, activeUrl)
            }
        }
    }

    // Keep background web player permanently hidden behind a solid black screen, retry autoplay (including same-origin iframes), and auto-switch server fast if current server doesn't start
    LaunchedEffect(activeUrl, preferBuiltInPlayer, isUsingNativePlayer, autoServerEnabled, innerSourceSelectionActive) {
        if (!isUsingNativePlayer) {
            var elapsedMs = 0L
            while (!isUsingNativePlayer && sniffedStream == null) {
                delay(1_500L)
                elapsedMs += 1_500L
                if (!isUsingNativePlayer && sniffedStream == null) {
                    if (innerSourceSelectionActive) {
                        if (elapsedMs == 15_000L) {
                            isLoading = false
                            showControls = true
                            triggerHudBanner("⚠️ لم يُرسل هذا السيرفر الداخلي بثاً بعد — جرّب مصدراً داخلياً آخر أو بدّل السيرفر")
                        }
                    } else if (autoServerEnabled && customStreamUrl.isNullOrBlank() && elapsedMs >= 12_000L) {
                        val total = orderedServers.size
                        if (autoSwitchAttempts < total - 1) {
                            autoSwitchAttempts += 1
                            val nextIdx = (serverIndex + 1) % total
                            val nextServer = orderedServers[nextIdx]
                            serverIndex = nextIdx
                            isLoading = true
                            hasBridgeTime = false
                            webFallbackRevealed = false
                            triggerHudBanner("🔄 Server Auto — انتقال سريع إلى: ${nextServer.name}")
                            break
                        } else if (elapsedMs == 12_000L) {
                            triggerHudBanner("⚠️ تعذر استقبال البث تلقائياً من جميع السيرفرات، جرّب إعادة المحاولة")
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

    // Watchdog: if ExoPlayer received a stream URL but stays stuck buffering without reaching STATE_READY, auto-switch server
    LaunchedEffect(isUsingNativePlayer, nativePlaybackStarted, activePlayerStreamUrl, autoServerEnabled, innerSourceSelectionActive) {
        if (isUsingNativePlayer && !nativePlaybackStarted && !activePlayerStreamUrl.isNullOrBlank() && autoServerEnabled && customStreamUrl.isNullOrBlank()) {
            delay(14_000L)
            if (isUsingNativePlayer && !nativePlaybackStarted) {
                if (innerSourceSelectionActive) {
                    isLoading = false
                    showControls = true
                    triggerHudBanner("⚠️ تأخرت استجابة هذا المصدر الداخلي — يمكنك اختيار مصدر داخلي آخر")
                } else {
                    val total = orderedServers.size
                    if (autoSwitchAttempts < total - 1) {
                        exoPlayerInstance?.stop()
                        isUsingNativePlayer = false
                        nativeIsBuffering = false
                        showBufferingOverlay = false
                        sniffedStream = null
                        autoSwitchAttempts += 1
                        val nextIdx = (serverIndex + 1) % total
                        val nextServer = orderedServers[nextIdx]
                        serverIndex = nextIdx
                        isLoading = true
                        hasBridgeTime = false
                        resumeBackgroundWebView(webViewInstance)
                        triggerHudBanner("🔄 تأخر استجابة البث — انتقال تلقائي إلى: ${nextServer.name}")
                    }
                }
            }
        }
    }

    // Initialize and play inside Built-in Native Media3 ExoPlayer whenever a stream is captured or HW mode changes
    LaunchedEffect(sniffedStream, preferBuiltInPlayer, hwAccelMode, innerStreamNonce) {
        val stream = sniffedStream
        if (stream != null && preferBuiltInPlayer) {
            // Preserve exact playback position when seamlessly switching Hardware Acceleration mode on the same stream
            val existingPos = exoPlayerInstance?.currentPosition?.coerceAtLeast(0L) ?: 0L
            if (activePlayerStreamUrl == stream.streamUrl && existingPos >= 3_000L) {
                pendingModeSwitchPosMs = existingPos
            } else if (activePlayerStreamUrl != stream.streamUrl && pendingModeSwitchPosMs < 3_000L) {
                pendingModeSwitchPosMs = 0L
            }
            activePlayerStreamUrl = stream.streamUrl

            isUsingNativePlayer = true
            webFallbackRevealed = false
            nativeIsBuffering = true

            // Keep background WebView timers/observers warm until ExoPlayer hits STATE_READY so master playlists
            // aren't cut off mid-handshake on any server; mute WebView videos immediately to prevent audio overlap.
            webViewInstance?.evaluateJavascript(
                "document.querySelectorAll('video').forEach(function(v){ v.muted = true; });",
                null
            )

            // Release previous player and build fresh ExoPlayer reusing shared OkHttp connection pool
            exoPlayerInstance?.release()

            val cookieHeader = runCatching {
                val cm = CookieManager.getInstance()
                listOf(stream.streamUrl, stream.referer, activeUrl)
                    .distinct()
                    .mapNotNull { url -> cm.getCookie(url)?.trim()?.takeIf { it.isNotBlank() } }
                    .flatMap { it.split(';').map(String::trim) }
                    .filter { it.contains('=') }
                    .distinctBy { it.substringBefore('=').trim().lowercase() }
                    .joinToString("; ")
                    .takeIf { it.isNotBlank() }
            }.getOrNull()

            val headers = buildMap {
                put("Referer", stream.referer)
                put("User-Agent", stream.userAgent)
                put("Accept", "*/*")
                if (!stream.origin.isNullOrBlank()) {
                    put("Origin", stream.origin)
                }
                if (!cookieHeader.isNullOrBlank()) {
                    put("Cookie", cookieHeader)
                }
            }
            val dataSourceFactory = OkHttpDataSource.Factory(sharedOkHttpClient)
                .setDefaultRequestProperties(headers)

            // Real hardware-first MediaCodec selection (HW+/HW prefer SoC hardware decoders; SW prefers software)
            val codecSelector = MediaCodecHardwareHelper.buildSelector(
                preferSoftware = hwAccelMode.preferSoftwareCodec
            )

            // Avoid forcing async MediaCodec queueing on devices where it causes micro-pause / catch-up bursts;
            // Media3 automatically uses verified async queueing where supported by the SoC.
            val renderersFactory = DefaultRenderersFactory(context)
                .setExtensionRendererMode(hwAccelMode.extensionMode)
                .setMediaCodecSelector(codecSelector)
                .setEnableDecoderFallback(true)
                .apply {
                    if (hwAccelMode.preferSoftwareCodec) {
                        forceDisableMediaCodecAsynchronousQueueing()
                    }
                }

            // Quality Auto ABR: start fast on any server, ramp up quickly to HD/FHD/4K when bandwidth allows,
            // and step down promptly to avoid buffering stalls.
            val adaptiveSelectionFactory = AdaptiveTrackSelection.Factory(
                /* minDurationForQualityIncreaseMs = */ 6_000,
                /* maxDurationForQualityDecreaseMs = */ 15_000,
                /* minDurationToRetainAfterDiscardMs = */ 15_000,
                /* bandwidthFraction = */ 0.75f
            )
            val trackSelector = DefaultTrackSelector(context, adaptiveSelectionFactory).apply {
                setParameters(
                    buildUponParameters()
                        .setMaxVideoSize(videoQualityMode.maxWidth, videoQualityMode.maxHeight)
                        .setMaxVideoBitrate(Int.MAX_VALUE)
                        .setForceHighestSupportedBitrate(videoQualityMode.forceHighest)
                        .setAllowVideoMixedMimeTypeAdaptiveness(false)
                        .setAllowVideoNonSeamlessAdaptiveness(false)
                        .setAllowAudioMixedMimeTypeAdaptiveness(true)
                        .setAllowAudioMixedChannelCountAdaptiveness(true)
                        .setAllowAudioMixedSampleRateAdaptiveness(true)
                        .setConstrainAudioChannelCountToDeviceCapabilities(true)
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .setPreferredTextLanguages("ar", "ara", "en", "eng")
                        .setSelectUndeterminedTextLanguage(true)
                )
            }

            // Fast startup buffer (1.5s first frame) with generous steady-state buffer to eliminate stutters
            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 20_000,
                    /* maxBufferMs = */ 50_000,
                    /* bufferForPlaybackMs = */ 1_500,
                    /* bufferForPlaybackAfterRebufferMs = */ 3_500
                )
                .setPrioritizeTimeOverSizeThresholds(true)
                .setBackBuffer(10_000, /* retainBackBufferFromKeyframe = */ true)
                .build()

            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()

            val player = ExoPlayer.Builder(context, renderersFactory)
                .setTrackSelector(trackSelector)
                .setLoadControl(loadControl)
                .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF)
                .setUsePlatformDiagnostics(false)
                .build()
                .apply {
                    setSeekParameters(SeekParameters.CLOSEST_SYNC)
                }

            droppedVideoFramesCounter[0] = 0
            player.addAnalyticsListener(object : AnalyticsListener {
                override fun onVideoDecoderInitialized(
                    eventTime: AnalyticsListener.EventTime,
                    decoderName: String,
                    initializedTimestampMs: Long,
                    initializationDurationMs: Long
                ) {
                    activeVideoDecoderName = decoderName
                    activeVideoDecoderIsHardware = !isLikelySoftwareDecoder(decoderName)
                }

                override fun onDroppedVideoFrames(
                    eventTime: AnalyticsListener.EventTime,
                    droppedFrames: Int,
                    elapsedMs: Long
                ) {
                    // Store in a non-Compose counter so dropping 1 frame never triggers a full-screen recomposition snowball
                    droppedVideoFramesCounter[0] += droppedFrames
                }
            })

            val mediaItemBuilder = MediaItem.Builder().setUri(stream.streamUrl)
            if (!stream.mimeType.isNullOrBlank()) {
                mediaItemBuilder.setMimeType(stream.mimeType)
            }

            var initialReadyHandled = false
            player.addListener(object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        val newRes = "${videoSize.width}×${videoSize.height}"
                        if (newRes != activeVideoResolution) {
                            activeVideoResolution = newRes
                        }
                    }
                }

                override fun onTracksChanged(tracks: Tracks) {
                    var foundText = false
                    var bestLang: String? = null
                    val foundVideoTracks = mutableListOf<VideoTrackOption>()
                    val seenVideoKeys = mutableSetOf<String>()
                    tracks.groups.forEachIndexed { groupIndex, group ->
                        if (group.type == C.TRACK_TYPE_TEXT) {
                            for (i in 0 until group.length) {
                                if (group.isTrackSupported(i)) {
                                    foundText = true
                                    val lang = group.getTrackFormat(i).language
                                    if (!lang.isNullOrBlank()) {
                                        if (bestLang == null || lang.startsWith("ar", ignoreCase = true) ||
                                            (lang.startsWith("en", ignoreCase = true) && !bestLang.startsWith("ar", ignoreCase = true))
                                        ) {
                                            bestLang = lang
                                        }
                                    }
                                }
                            }
                        } else if (group.type == C.TRACK_TYPE_VIDEO) {
                            val trackGroup = group.mediaTrackGroup
                            for (i in 0 until group.length) {
                                if (!group.isTrackSupported(i)) continue
                                val fmt = group.getTrackFormat(i)
                                val w = fmt.width.coerceAtLeast(0)
                                val h = fmt.height.coerceAtLeast(0)
                                val br = fmt.bitrate.coerceAtLeast(0)
                                val dedupKey = "${w}x${h}_${br / 100_000}"
                                if (!seenVideoKeys.add(dedupKey)) continue
                                val resLabel = when {
                                    h >= 2000 -> "4K UHD (${w}×${h})"
                                    h >= 1400 -> "2K QHD (${w}×${h})"
                                    h > 0 && w > 0 -> "${h}p (${w}×${h})"
                                    else -> "جودة ${foundVideoTracks.size + 1}"
                                }
                                val codecShort = when {
                                    fmt.sampleMimeType?.contains("hevc", true) == true -> "HEVC"
                                    fmt.sampleMimeType?.contains("av01", true) == true -> "AV1"
                                    fmt.sampleMimeType?.contains("vp9", true) == true -> "VP9"
                                    fmt.sampleMimeType?.contains("avc", true) == true -> "H.264"
                                    else -> "VIDEO"
                                }
                                val bitrateLabel = if (br > 0) {
                                    String.format(Locale.US, "%.1f Mbps • %s", br / 1_000_000f, codecShort)
                                } else {
                                    codecShort
                                }
                                foundVideoTracks.add(
                                    VideoTrackOption(
                                        id = "g${groupIndex}_${trackGroup.id}_$i",
                                        label = resLabel,
                                        detail = bitrateLabel,
                                        width = w,
                                        height = h,
                                        bitrate = br,
                                        trackGroup = trackGroup,
                                        trackIndex = i
                                    )
                                )
                            }
                        }
                    }
                    innerVideoTracks = foundVideoTracks
                        .distinctBy { it.id }
                        .sortedWith(
                            compareByDescending<VideoTrackOption> { it.height }.thenByDescending { it.bitrate }
                        )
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
                        embeddedCueRawText = nextRaw
                        if (nextRaw != null) {
                            embeddedCuePositionMs = player.currentPosition.coerceAtLeast(0L)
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
                        if (!nativePlaybackStarted) {
                            nativePlaybackStarted = true
                            // Keep the embed WebView warm (paused & muted, not blanked) whenever internal sub-servers
                            // exist or Vidly Pro is active, so switching sub-servers stays instant on the live DOM.
                            pauseBackgroundWebView(
                                webViewInstance,
                                blankPage = !NativeStreamSniffer.isDirectMediaUrl(activeUrl) &&
                                    !isVidlyServer &&
                                    pageSubServers.isEmpty() &&
                                    capturedStreams.size <= 1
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
                    // Keep raw web page hidden behind a solid black screen
                    isUsingNativePlayer = false
                    nativePlaybackStarted = false
                    webFallbackRevealed = false
                    nativeIsBuffering = false
                    showBufferingOverlay = false
                    sniffedStream = null
                    val wv = webViewInstance
                    val needsManualReload = backgroundWebViewBlanked[0]
                    if (innerSourceSelectionActive) {
                        // Stay inside the current server when user explicitly chose an internal source/mirror
                        isLoading = false
                        showControls = true
                        triggerHudBanner("⚠️ تعذر تشغيل هذا المصدر الداخلي — اختر مصدراً آخر من المصادر الداخلية")
                        return
                    }
                    isLoading = true
                    resumeBackgroundWebView(wv)
                    val total = orderedServers.size
                    if (autoServerEnabled && customStreamUrl.isNullOrBlank() && autoSwitchAttempts < total - 1) {
                        autoSwitchAttempts += 1
                        val nextIdx = (serverIndex + 1) % total
                        val nextServer = orderedServers[nextIdx]
                        serverIndex = nextIdx
                        hasBridgeTime = false
                        triggerHudBanner("🔄 Server Auto — انتقال تلقائي إلى: ${nextServer.name}")
                    } else {
                        if (needsManualReload && !NativeStreamSniffer.isDirectMediaUrl(activeUrl)) {
                            wv?.let { loadUrlInWebView(it, activeUrl) }
                        } else {
                            wv?.evaluateJavascript(
                                "window.__cinemaNativeActive = false; if (typeof window.__cinemaForceAutoPlay === 'function') window.__cinemaForceAutoPlay();",
                                null
                            )
                        }
                        triggerHudBanner("⚠️ تعذر التشغيل المباشر على هذا السيرفر، بدّل السيرفر بـ CH+/CH-")
                    }
                }
            })

            player.setMediaItem(mediaItemBuilder.build())
            player.playWhenReady = true
            player.prepare()
            exoPlayerInstance = player
            nativePlayerView?.player = player
        } else if (!preferBuiltInPlayer) {
            preferBuiltInPlayer = true
            webFallbackRevealed = false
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
        var lastCueText: String? = null
        while (isUsingNativePlayer && exoPlayerInstance != null) {
            val player = exoPlayerInstance
            if (player != null) {
                val pos = player.currentPosition.coerceAtLeast(0L)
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
                if (activeCueText != lastCueText) {
                    activeOnlineCueText = activeCueText
                    lastCueText = activeCueText
                }
                if (showControls && (lastEmittedPosMs < 0L || kotlin.math.abs(pos - lastEmittedPosMs) >= 400L)) {
                    playbackPosMs = pos
                    lastEmittedPosMs = pos
                } else if (lastEmittedPosMs < 0L) {
                    playbackPosMs = pos
                    lastEmittedPosMs = pos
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
                subtitlesEnabled && subtitleCues.isNotEmpty() -> 250L
                else -> 500L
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
        activeVideoDecoderName = null
        activeVideoDecoderIsHardware = null
        droppedVideoFramesCounter[0] = 0
        hwAccelMode = nextMode
        onSaveHwAccelMode(nextMode.name)
        triggerHudBanner("⚡ تسريع العتاد: ${nextMode.labelAr}")
    }

    fun cycleVideoQuality() {
        val nextQuality = videoQualityMode.next()
        videoQualityMode = nextQuality
        val selector = exoPlayerInstance?.trackSelector as? DefaultTrackSelector
        selector?.setParameters(
            selector.buildUponParameters()
                .setMaxVideoSize(nextQuality.maxWidth, nextQuality.maxHeight)
                .setMaxVideoBitrate(Int.MAX_VALUE)
                .setForceHighestSupportedBitrate(nextQuality.forceHighest)
        )
        triggerHudBanner("📶 الجودة: ${nextQuality.labelAr}")
    }

    fun toggleServerAuto() {
        autoServerEnabled = !autoServerEnabled
        if (autoServerEnabled) {
            innerSourceSelectionActive = false
        }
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

    fun seekNativeBy(deltaMs: Long) {
        val player = exoPlayerInstance ?: return
        if (!isUsingNativePlayer) return
        val maxDur = if (player.duration > 0L) player.duration else Long.MAX_VALUE
        val target = (player.currentPosition + deltaMs).coerceIn(0L, maxDur)
        player.seekTo(target)
        playbackPosMs = target
        val secLabel = if (deltaMs > 0) "+${deltaMs / 1000} ثانية ⏩" else "${deltaMs / 1000} ثانية ⏪"
        triggerHudBanner(secLabel)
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
        selectedSubtitleTrack = null
        subtitlesEnabled = true
        liveAiArabicText = null
        liveAiError = null
        embeddedCueRawText = null
    }

    // Load Mandatory / Selected Arabic Subtitles automatically (prioritizing current spoken playback position)
    LaunchedEffect(tmdbId, isTv, season, episode, subtitleReloadTrigger, selectedSubtitleTrack) {
        if (tmdbId <= 0) {
            subtitleState = SubtitleLoadState.Unavailable("بث مخصص بدون معرف ترجمة")
            subtitleStatusLabel = "بث مخصص بدون معرف ترجمة"
            return@LaunchedEffect
        }
        if (selectedSubtitleTrack?.isEmbeddedStream != true) {
            subtitleCues = emptyList()
        }
        val positionProvider = {
            (exoPlayerInstance?.currentPosition ?: playbackPosMs).coerceAtLeast(initialPositionMs)
        }
        val flow = if (selectedSubtitleTrack != null) {
            subtitleManager.loadSpecificSubtitleTrack(
                tmdbId = tmdbId,
                isTv = isTv,
                season = season,
                episode = episode,
                track = selectedSubtitleTrack!!,
                priorityPositionProvider = positionProvider
            )
        } else {
            subtitleManager.loadMandatoryArabicSubtitles(
                tmdbId = tmdbId,
                isTv = isTv,
                season = season,
                episode = episode,
                forceRefresh = subtitleReloadTrigger > 0,
                priorityPositionProvider = positionProvider
            )
        }
        flow.collect { state ->
            subtitleState = state
            when (state) {
                is SubtitleLoadState.Loading -> {
                    subtitleStatusLabel = "جاري جلب الترجمة العربية..."
                }
                is SubtitleLoadState.Translating -> {
                    subtitleCues = state.partialCues
                    subtitleStatusLabel = "ترجمة ذكية AI (${state.translatedCount}/${state.totalCount})..."
                }
                is SubtitleLoadState.Ready -> {
                    subtitleCues = state.cues
                    subtitleStatusLabel = state.sourceLabel
                }
                is SubtitleLoadState.Unavailable -> {
                    subtitleStatusLabel = state.reason
                }
            }
        }
    }

    // Real-time AI spoken dialogue translation for embedded video stream captions (100% locked to audio)
    LaunchedEffect(embeddedCueRawText, aiSmartSubtitlesEnabled, subtitlesEnabled, selectedSubtitleTrack) {
        val raw = embeddedCueRawText
        if (!subtitlesEnabled || raw.isNullOrBlank()) {
            liveAiArabicText = null
            return@LaunchedEffect
        }
        if (subtitleManager.containsArabicLetters(raw)) {
            liveAiArabicText = raw
            liveAiError = null
            subtitleStatusLabel = "ترجمة مدمجة متزامنة مع الصوت (100%)"
            return@LaunchedEffect
        }
        val useLiveAi = aiSmartSubtitlesEnabled || selectedSubtitleTrack?.isEmbeddedStream == true
        if (!useLiveAi) {
            liveAiArabicText = null
            return@LaunchedEffect
        }
        // Only override an explicit human SRT selection when the user specifically chose Live AI
        if (selectedSubtitleTrack != null && !selectedSubtitleTrack!!.isEmbeddedStream) {
            return@LaunchedEffect
        }
        val result = subtitleManager.translateLiveLineToArabic(raw)
        if (result.isSuccess) {
            val translated = result.getOrNull()
            if (!translated.isNullOrBlank()) {
                liveAiArabicText = translated
                liveAiError = null
                subtitleStatusLabel = "ترجمة ذكية AI متزامنة مع الصوت"
            }
        } else {
            liveAiError = NetworkErrorFormatter.format(
                result.exceptionOrNull(),
                "تعذرت الترجمة الفورية بالذكاء الاصطناعي"
            )
        }
    }

    // Automatic Smart AI Offset Calibration when both embedded English speech & online Arabic SRT are available
    LaunchedEffect(
        embeddedCueRawText,
        subtitleCues.isNotEmpty(),
        hasAutoAlignedCurrentStream,
        selectedSubtitleTrack
    ) {
        val raw = embeddedCueRawText
        if (hasAutoAlignedCurrentStream ||
            raw.isNullOrBlank() ||
            subtitleCues.isEmpty() ||
            subtitleManager.containsArabicLetters(raw) ||
            selectedSubtitleTrack?.isEmbeddedStream == true ||
            !aiSmartSubtitlesEnabled
        ) {
            return@LaunchedEffect
        }
        if (raw.length >= 12) {
            hasAutoAlignedCurrentStream = true
            val calibratedOffset = subtitleManager.computeSmartSyncOffsetMs(
                spokenLine = raw,
                spokenPositionMs = embeddedCuePositionMs,
                cues = subtitleCues,
                currentOffsetMs = subtitleOffsetMs
            )
            if (calibratedOffset != null && kotlin.math.abs(calibratedOffset - subtitleOffsetMs) >= 700L) {
                subtitleOffsetMs = calibratedOffset
                triggerHudBanner("✨ تمت مزامنة الترجمة تلقائياً بالذكاء الاصطناعي (${formatOffsetSec(calibratedOffset)})")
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
                embeddedStreamLang = embeddedSubtitleLang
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

    LaunchedEffect(showControls, showServerPicker, showInnerSourcesPicker, showSubtitlePicker, interactionTick) {
        if (showControls && !showServerPicker && !showInnerSourcesPicker && !showSubtitlePicker) {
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
    // 2. Real-time Gemini AI translation of embedded spoken speech (0ms drift)
    // 3. Online Arabic / Gemini-translated SRT aligned with AI/manual offset
    val displayedSubtitleText: String? = remember(
        subtitlesEnabled,
        selectedSubtitleTrack,
        hasEmbeddedSubtitles,
        embeddedCueRawText,
        liveAiArabicText,
        aiSmartSubtitlesEnabled,
        activeSubtitleText
    ) {
        if (!subtitlesEnabled) return@remember null
        val rawEmbedded = embeddedCueRawText
        when {
            selectedSubtitleTrack?.isEmbeddedStream == true ->
                liveAiArabicText?.takeIf { it.isNotBlank() }
            hasEmbeddedSubtitles && !rawEmbedded.isNullOrBlank() && subtitleManager.containsArabicLetters(rawEmbedded) ->
                rawEmbedded
            aiSmartSubtitlesEnabled && (selectedSubtitleTrack == null) && !liveAiArabicText.isNullOrBlank() ->
                liveAiArabicText
            else -> activeSubtitleText?.takeIf { it.isNotBlank() }
        }
    }

    fun triggerSmartAiSubtitleSync() {
        val rawEmbedded = embeddedCueRawText
        if (hasEmbeddedSubtitles && !rawEmbedded.isNullOrBlank() && subtitleCues.isNotEmpty() && !subtitleManager.containsArabicLetters(rawEmbedded)) {
            if (isAiSyncing) return
            isAiSyncing = true
            triggerHudBanner("✨ جاري مزامنة الترجمة مع الكلام الفعلي بالذكاء الاصطناعي...")
            playerCoroutineScope.launch {
                val aligned = subtitleManager.computeSmartSyncOffsetMs(
                    spokenLine = rawEmbedded,
                    spokenPositionMs = embeddedCuePositionMs,
                    cues = subtitleCues,
                    currentOffsetMs = subtitleOffsetMs
                )
                isAiSyncing = false
                if (aligned != null) {
                    subtitleOffsetMs = aligned
                    triggerHudBanner("✅ تمت المزامنة الذكية مع الكلام (${formatOffsetSec(aligned)})")
                } else {
                    aiSmartSubtitlesEnabled = true
                    triggerHudBanner("✨ تم تفعيل الترجمة الذكية AI المباشرة على صوت الفيديو")
                }
            }
        } else {
            aiSmartSubtitlesEnabled = !aiSmartSubtitlesEnabled
            if (aiSmartSubtitlesEnabled) {
                triggerHudBanner(
                    if (hasEmbeddedSubtitles) "✨ الترجمة الذكية AI مفعّلة ومتزامنة مع الصوت"
                    else "✨ تم تفعيل الترجمة الذكية AI — جاري ترتيب الأولوية لمشهدك الحالي"
                )
                if (!hasEmbeddedSubtitles && subtitleCues.isEmpty()) {
                    subtitleReloadTrigger++
                }
            } else {
                liveAiArabicText = null
                triggerHudBanner("💬 تم التبديل إلى ملف الترجمة التقليدي")
            }
        }
    }

    BackHandler {
        when {
            customView != null -> customView = null
            showInnerSourcesPicker -> showInnerSourcesPicker = false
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

        // 1. INTEGRATED WEB VIEW ENGINE (hidden behind solid black screen; uses iframe wrapper for Vidly Pro while sniffing stream into ExoPlayer)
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
                        userAgentString = if (webModeTv) WEB_TV_USER_AGENT else STANDARD_CHROME_UA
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
                                if (!isUsingNativePlayer) {
                                    hasBridgeTime = true
                                    playbackPosMs = timeMs
                                    isVideoPlaying = playing
                                }
                            },
                            onInnerServersFound = { found ->
                                mainHandler.post {
                                    if (!isPlayerActive[0]) return@post
                                    val deduped = found.distinctBy { it.id }
                                    if (deduped.isNotEmpty()) {
                                        pageSubServers = deduped
                                        if (activePageSubServerId == null) {
                                            activePageSubServerId = deduped.firstOrNull { it.isActive }?.id
                                        }
                                    }
                                }
                            },
                            onStreamDiscovered = { discoveredUrl, refUrl ->
                                if (preferBuiltInPlayer && NativeStreamSniffer.isDirectMediaUrl(discoveredUrl)) {
                                    val captured = NativeStreamSniffer.buildSniffedStream(
                                        streamUrl = discoveredUrl,
                                        pageUrl = refUrl.ifBlank { activeUrl },
                                        requestHeaders = null,
                                        userAgent = if (webModeTv) WEB_TV_USER_AGENT else STANDARD_CHROME_UA
                                    )
                                    mainHandler.post {
                                        if (!isPlayerActive[0]) return@post
                                        if (capturedStreams.none { it.streamUrl == captured.streamUrl }) {
                                            capturedStreams = (capturedStreams + captured)
                                                .sortedByDescending { NativeStreamSniffer.streamQualityScore(it.streamUrl) }
                                                .take(20)
                                        }
                                        val awaitingNewAfterSubSwitch = innerSourceSelectionActive &&
                                            previousStreamUrlBeforeSubSwitch != null &&
                                            captured.streamUrl == previousStreamUrlBeforeSubSwitch &&
                                            (System.currentTimeMillis() - subSwitchRequestedAtMs) < 6_000L
                                        val latest = sniffedStream
                                        if (!awaitingNewAfterSubSwitch && pendingSubServerClickId == null && !nativePlaybackStarted && (
                                            latest == null || (
                                                !isUsingNativePlayer &&
                                                    NativeStreamSniffer.streamQualityScore(captured.streamUrl) > NativeStreamSniffer.streamQualityScore(latest.streamUrl)
                                                )
                                            )
                                        ) {
                                            if (previousStreamUrlBeforeSubSwitch != null && captured.streamUrl != previousStreamUrlBeforeSubSwitch) {
                                                previousStreamUrlBeforeSubSwitch = null
                                                subSwitchRequestedAtMs = 0L
                                            }
                                            sniffedStream = captured
                                        }
                                    }
                                }
                            }
                        ),
                        "AndroidPlayerBridge"
                    )

                    HdrColorEngine.applyToWebView(this, hdrPreset)

                    webChromeClient = object : WebChromeClient() {
                        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                            customView = view
                        }

                        override fun onHideCustomView() {
                            customView = null
                        }

                        override fun onPermissionRequest(request: PermissionRequest?) {
                            if (latestIsVidly && request != null) {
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
                                if (view === webViewInstance) {
                                    webViewInstance = null
                                }
                                runCatching {
                                    (view?.parent as? ViewGroup)?.removeView(view)
                                    view?.destroy()
                                }
                                if (isPlayerActive[0] && !isUsingNativePlayer) {
                                    if (innerSourceSelectionActive) {
                                        isLoading = false
                                        showControls = true
                                        triggerHudBanner("⚠️ تعذرت إعادة تحميل السيرفر الداخلي — جرّب مصدراً آخر أو أعد الفحص")
                                    } else {
                                        switchServer(1)
                                        triggerHudBanner("🔄 تم استرداد المشغل وتحديث السيرفر")
                                    }
                                }
                            }
                            return true
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            if (!isUsingNativePlayer) {
                                isLoading = true
                            }
                            if (view != null && url != null && url != "about:blank") {
                                runCatching { view.evaluateJavascript(NETWORK_STREAM_HOOK_JS, null) }
                            }
                        }

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val reqUrl = request?.url?.toString() ?: return null
                            // Intercept real HLS (.m3u8) / DASH (.mpd) / MP4 stream URLs and collect all mirrors inside current server
                            if (preferBuiltInPlayer &&
                                NativeStreamSniffer.shouldSniffRequest(reqUrl, request.method, request.requestHeaders)
                            ) {
                                val captured = NativeStreamSniffer.buildSniffedStream(
                                    streamUrl = reqUrl,
                                    pageUrl = activeUrl,
                                    requestHeaders = request.requestHeaders,
                                    userAgent = if (webModeTv) WEB_TV_USER_AGENT else STANDARD_CHROME_UA
                                )
                                mainHandler.post {
                                    if (!isPlayerActive[0]) return@post
                                    val existingIdx = capturedStreams.indexOfFirst { it.streamUrl == captured.streamUrl }
                                    capturedStreams = if (existingIdx >= 0) {
                                        // Upgrade existing entry with real intercepted HTTP Referer/Origin/User-Agent headers
                                        capturedStreams.toMutableList().also { it[existingIdx] = captured }
                                    } else {
                                        (capturedStreams + captured)
                                            .sortedByDescending { NativeStreamSniffer.streamQualityScore(it.streamUrl) }
                                            .take(20)
                                    }
                                    val awaitingNewAfterSubSwitch = innerSourceSelectionActive &&
                                        previousStreamUrlBeforeSubSwitch != null &&
                                        captured.streamUrl == previousStreamUrlBeforeSubSwitch &&
                                        (System.currentTimeMillis() - subSwitchRequestedAtMs) < 6_000L
                                    val latest = sniffedStream
                                    if (!awaitingNewAfterSubSwitch && pendingSubServerClickId == null && !nativePlaybackStarted && (
                                        latest == null || (
                                            !isUsingNativePlayer &&
                                                NativeStreamSniffer.streamQualityScore(captured.streamUrl) > NativeStreamSniffer.streamQualityScore(latest.streamUrl)
                                            )
                                        )
                                    ) {
                                        if (previousStreamUrlBeforeSubSwitch != null && captured.streamUrl != previousStreamUrlBeforeSubSwitch) {
                                            previousStreamUrlBeforeSubSwitch = null
                                            subSwitchRequestedAtMs = 0L
                                        }
                                        sniffedStream = captured
                                    }
                                }
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            view?.let { wv ->
                                fun safeScan() {
                                    if (isPlayerActive[0] && wv === webViewInstance && !backgroundWebViewBlanked[0]) {
                                        runCatching { wv.evaluateJavascript(NETWORK_STREAM_HOOK_JS, null) }
                                        runCatching { wv.evaluateJavascript(INNER_SERVER_SCANNER_JS, null) }
                                    }
                                }
                                safeScan()
                                mainHandler.postDelayed({ safeScan() }, 1_400L)
                                mainHandler.postDelayed({ safeScan() }, 3_200L)
                                val clickId = pendingSubServerClickId
                                val clickLabel = pendingSubServerClickLabel
                                if (!clickId.isNullOrBlank()) {
                                    mainHandler.postDelayed({
                                        dispatchSubServerClickWithRetry(wv, clickId, clickLabel ?: "", 0)
                                    }, 1_000L)
                                }
                            }
                            if (isUsingNativePlayer) {
                                pauseBackgroundWebView(view)
                                return
                            }
                            if (latestIsVidly) {
                                runCatching { CookieManager.getInstance().flush() }
                                // Same-origin iframe wrapper: nudge playback without hiding inner iframe/video with CSS
                                // so Vidly Pro initializes normally and triggers the real media request for ExoPlayer.
                                view?.evaluateJavascript(
                                    """
                                    (function() {
                                        window.open = function() { return null; };
                                        window.__cinemaNativeActive = false;
                                        function nudgeDoc(doc) {
                                            if (!doc || window.__cinemaNativeActive) return;
                                            doc.querySelectorAll('video').forEach(function(v) {
                                                try {
                                                    v.autoplay = true;
                                                    v.playsInline = true;
                                                    v.muted = true;
                                                    if (v.paused) {
                                                        var p = v.play();
                                                        if (p && typeof p.catch === 'function') p.catch(function(){});
                                                    }
                                                } catch (_) {}
                                            });
                                            var playSelectors = [
                                                '.play-btn', '.jw-display-icon-container',
                                                '[aria-label*="Play"]', '[aria-label*="تشغيل"]',
                                                'button.vjs-big-play-button', '#play-button',
                                                '.plyr__control--overlaid', '[data-plyr="play"]'
                                            ];
                                            playSelectors.forEach(function(sel) {
                                                doc.querySelectorAll(sel).forEach(function(b) {
                                                    try { b.click(); } catch (_) {}
                                                });
                                            });
                                        }
                                        function nudgeAll() {
                                            if (window.__cinemaNativeActive) return;
                                            nudgeDoc(document);
                                            document.querySelectorAll('iframe').forEach(function(fr) {
                                                try {
                                                    if (fr.contentDocument) nudgeDoc(fr.contentDocument);
                                                } catch (_) {}
                                            });
                                        }
                                        window.__cinemaForceAutoPlay = nudgeAll;
                                        nudgeAll();
                                        setTimeout(nudgeAll, 800);
                                        setTimeout(nudgeAll, 2000);
                                        if (!window.__cinemaAutoPlayLoop) {
                                            window.__cinemaAutoPlayLoop = setInterval(nudgeAll, 1500);
                                        }
                                    })();
                                    """.trimIndent(),
                                    null
                                )
                                return
                            }
                            if (!preferBuiltInPlayer || webFallbackRevealed) {
                                isLoading = false
                            }
                            runCatching { CookieManager.getInstance().flush() }
                            val shouldMuteWeb = preferBuiltInPlayer && !webFallbackRevealed
                            view?.let { wv ->
                                HdrColorEngine.applyToWebView(wv, hdrPreset)
                                wv.evaluateJavascript(
                                    """
                                    (function() {
                                        window.open = function() { return null; };
                                        window.alert = function() {};
                                        window.confirm = function() { return true; };

                                        window.__cinemaNativeActive = false;

                                        var blackStyle = document.getElementById('cinema-black-hide-style');
                                        if (!blackStyle) {
                                            blackStyle = document.createElement('style');
                                            blackStyle.id = 'cinema-black-hide-style';
                                            (document.head || document.documentElement).appendChild(blackStyle);
                                        }
                                        blackStyle.textContent =
                                            'html, body { margin:0 !important; padding:0 !important; width:100vw !important; height:100vh !important; overflow:hidden !important; background:#000000 !important; color:#000000 !important; }' +
                                            'video { opacity:0 !important; visibility:hidden !important; background:#000000 !important; width:100vw !important; height:100vh !important; object-fit:contain !important; }' +
                                            'iframe { background:#000000 !important; border:0 !important; }';

                                        const badSelectors = [
                                            'iframe[src*="doubleclick"]',
                                            'iframe[src*="googlesyndication"]',
                                            'iframe[src*="adservice"]',
                                            'iframe[src*="popads"]',
                                            'iframe[src*="adsterra"]'
                                        ];
                                        badSelectors.forEach(sel => {
                                            document.querySelectorAll(sel).forEach(el => el.remove());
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

                                        if (!window.__cinemaTimePoller) {
                                            window.__cinemaTimePoller = setInterval(function() {
                                                var v = document.querySelector('video');
                                                if (v && !isNaN(v.currentTime)) {
                                                    AndroidPlayerBridge.reportPlayback(v.currentTime, !v.paused);
                                                }
                                            }, 350);
                                        }

                                        function forceAutoPlayAll() {
                                            if (window.__cinemaNativeActive) return;
                                            document.querySelectorAll('video').forEach(function(v) {
                                                try {
                                                    v.setAttribute('autoplay', 'autoplay');
                                                    v.setAttribute('playsinline', '');
                                                    v.setAttribute('muted', '');
                                                    v.autoplay = true;
                                                    v.playsInline = true;
                                                    v.muted = true;
                                                    v.style.setProperty('opacity', '0', 'important');
                                                    v.style.setProperty('visibility', 'hidden', 'important');
                                                    v.style.setProperty('background', '#000000', 'important');
                                                    if (v.paused) {
                                                        var p = v.play();
                                                        if (p && typeof p.catch === 'function') p.catch(function(){});
                                                    }
                                                } catch (_) {}
                                            });
                                            const playButtons = [
                                                '.play-btn', '.jw-display-icon-container',
                                                '[aria-label*="Play"]', '[aria-label*="تشغيل"]',
                                                'button.vjs-big-play-button', '#play-button',
                                                '.plyr__control--overlaid', '[data-plyr="play"]'
                                            ];
                                            playButtons.forEach(function(btnSel) {
                                                document.querySelectorAll(btnSel).forEach(function(b) {
                                                    try { b.click(); } catch (_) {}
                                                });
                                            });
                                        }
                                        window.__cinemaForceAutoPlay = forceAutoPlayAll;

                                        forceAutoPlayAll();
                                        setTimeout(forceAutoPlayAll, 800);
                                        setTimeout(forceAutoPlayAll, 1800);
                                        setTimeout(forceAutoPlayAll, 3200);

                                        if (!window.__cinemaAutoPlayLoop) {
                                            window.__cinemaAutoPlayLoop = setInterval(forceAutoPlayAll, 1500);
                                        }

                                        if (!window.__cinemaVideoObserver && window.MutationObserver && document.documentElement) {
                                            window.__cinemaVideoObserver = new MutationObserver(function() {
                                                forceAutoPlayAll();
                                            });
                                            window.__cinemaVideoObserver.observe(document.documentElement, {
                                                childList: true,
                                                subtree: true
                                            });
                                        }
                                    })();
                                    """.trimIndent(),
                                    null
                                )
                            }
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val reqUrl = request?.url?.toString() ?: return false
                            val host = request.url.host?.lowercase() ?: ""
                            val lowerUrl = reqUrl.lowercase()

                            if (lowerUrl.startsWith("intent:") || lowerUrl.startsWith("market:") ||
                                lowerUrl.startsWith("play.google.com") || lowerUrl.startsWith("tg:") ||
                                lowerUrl.startsWith("whatsapp:")
                            ) {
                                return true
                            }

                            val blockedAdPatterns = listOf(
                                "doubleclick", "googlesyndication", "googleadservices", "adservice",
                                "popads", "popcash", "propellerads", "adserver", "histats",
                                "yandex", "mc.yandex", "adsterra", "monetag", "exoclick", "juicyads"
                            )
                            if (blockedAdPatterns.any { host.contains(it) || lowerUrl.contains(it) }) {
                                return true
                            }

                            if (!request.isForMainFrame) {
                                return false
                            }

                            if (innerSourceSelectionActive) {
                                // Allow legitimate non-ad redirects initiated by the user's selected internal sub-server
                                return false
                            }

                            val allowedPatterns = listOf(
                                "vidlink", "vidfast", "vidrock",
                                "vidzee", "xpass", "vidy", "vidup",
                                "vidqueen", "vidly", "movenerds", "cineruv", "hexa", "cinezo",
                                "cloudflare", "challenges", "turnstile", "hcaptcha", "recaptcha", "gstatic",
                                "hls", "m3u8", "mp4",
                                "stream", "cdn", "themoviedb", "tmdb", "embed", "google"
                            )
                            val isAllowed = allowedPatterns.any { host.contains(it) } ||
                                lowerUrl.contains(".m3u8") || lowerUrl.contains(".mp4")

                            return !isAllowed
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
                if (!NativeStreamSniffer.isDirectMediaUrl(activeUrl) && lastLoadedWebUrl != activeUrl && !isUsingNativePlayer) {
                    isLoading = true
                    backgroundWebViewBlanked[0] = false
                    loadUrlInWebView(wv, activeUrl)
                }
            }
        )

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

        // Custom HTML5 Fullscreen view
        if (!isUsingNativePlayer && customView != null) {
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
                                    offset = Offset(2f, 3f),
                                    blurRadius = 8f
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
                            isUsingNativePlayer -> "جاري تشغيل البث (${videoQualityMode.badge}) في المشغل المدمج..."
                            autoServerEnabled -> "جاري استقبال البث تلقائياً (Quality & Server Auto) من: ${currentServer.name}..."
                            else -> "جاري الاتصال واستخراج البث من: ${currentServer.name}..."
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

                    // Built-in Player Button
                    var isModeFocused by remember { mutableStateOf(false) }
                    OutlinedButton(
                        onClick = { toggleBuiltInVsWebMode() },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isModeFocused) CinemaGold else CinemaGold.copy(alpha = 0.16f),
                            contentColor = if (isModeFocused) CinemaBlack else CinemaGold
                        ),
                        modifier = Modifier
                            .onFocusChanged { isModeFocused = it.isFocused }
                            .border(
                                1.5.dp,
                                if (isModeFocused) FocusBorderGlow else CinemaGold.copy(alpha = 0.6f),
                                RoundedCornerShape(8.dp)
                            )
                            .testTag("btn_player_engine_mode")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SmartDisplay,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "المشغل المدمج",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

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
                            .border(1.5.dp, if (isHwFocused) FocusBorderGlow else Color.Transparent, RoundedCornerShape(8.dp))
                            .testTag("btn_hw_accel")
                    ) {
                        Icon(Icons.Default.Speed, contentDescription = "تسريع العتاد", modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(hwAccelMode.badge, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    var isQualityFocused by remember { mutableStateOf(false) }
                    Button(
                        onClick = { cycleVideoQuality() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isQualityFocused) CinemaGold else CinemaSurfaceVariant,
                            contentColor = if (isQualityFocused) CinemaBlack else if (videoQualityMode == VideoQualityMode.AUTO) CinemaCyan else CinemaGold
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .onFocusChanged { isQualityFocused = it.isFocused }
                            .border(
                                1.5.dp,
                                if (isQualityFocused) FocusBorderGlow else if (videoQualityMode == VideoQualityMode.AUTO) CinemaCyan.copy(alpha = 0.6f) else Color.Transparent,
                                RoundedCornerShape(8.dp)
                            )
                            .testTag("btn_video_quality")
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = "جودة الفيديو", modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(videoQualityMode.badge, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    var isServerAutoFocused by remember { mutableStateOf(false) }
                    Button(
                        onClick = { toggleServerAuto() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when {
                                isServerAutoFocused -> CinemaGold
                                autoServerEnabled -> CinemaCyan.copy(alpha = 0.22f)
                                else -> CinemaSurfaceVariant
                            },
                            contentColor = when {
                                isServerAutoFocused -> CinemaBlack
                                autoServerEnabled -> CinemaCyan
                                else -> TextGray
                            }
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .onFocusChanged { isServerAutoFocused = it.isFocused }
                            .border(
                                1.5.dp,
                                when {
                                    isServerAutoFocused -> FocusBorderGlow
                                    autoServerEnabled -> CinemaCyan
                                    else -> Color.Transparent
                                },
                                RoundedCornerShape(8.dp)
                            )
                            .testTag("btn_server_auto")
                    ) {
                        Icon(Icons.Default.Dns, contentDescription = "تبديل السيرفر التلقائي", modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (autoServerEnabled) "S-Auto" else "S-يدوي",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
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

                                Text(
                                    text = formatDurationMs(playbackPosMs),
                                    color = CinemaGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                val maxDur = nativeDurationMs.coerceAtLeast(1L)
                                var isSeekbarFocused by remember { mutableStateOf(false) }
                                var dragFraction by remember { mutableStateOf<Float?>(null) }
                                val currentFraction = (dragFraction ?: (playbackPosMs.toFloat() / maxDur.toFloat())).coerceIn(0f, 1f)
                                val isLtr = false
                                val thumbInsetPx = with(LocalDensity.current) { 10.dp.toPx() }
                                val trackHeightDp = if (isSeekbarFocused) 5.dp else 3.dp
                                val thumbRadiusDp = if (isSeekbarFocused) 7.dp else 5.dp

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
                                        .pointerInput(maxDur, isLtr) {
                                            detectTapGestures { offset ->
                                                val usableWidth = (size.width - thumbInsetPx * 2f).coerceAtLeast(1f)
                                                val rawFrac = ((offset.x - thumbInsetPx) / usableWidth).coerceIn(0f, 1f)
                                                val fraction = 1f - rawFrac
                                                val target = (fraction * maxDur).toLong()
                                                exoPlayerInstance?.seekTo(target)
                                                playbackPosMs = target
                                                interactionTick++
                                            }
                                        }
                                        .pointerInput(maxDur, isLtr) {
                                            detectHorizontalDragGestures(
                                                onDragStart = { offset ->
                                                    val usableWidth = (size.width - thumbInsetPx * 2f).coerceAtLeast(1f)
                                                    val rawFrac = ((offset.x - thumbInsetPx) / usableWidth).coerceIn(0f, 1f)
                                                    dragFraction = 1f - rawFrac
                                                    interactionTick++
                                                },
                                                onHorizontalDrag = { change, _ ->
                                                    change.consume()
                                                    val usableWidth = (size.width - thumbInsetPx * 2f).coerceAtLeast(1f)
                                                    val rawFrac = ((change.position.x - thumbInsetPx) / usableWidth).coerceIn(0f, 1f)
                                                    dragFraction = 1f - rawFrac
                                                    interactionTick++
                                                },
                                                onDragEnd = {
                                                    dragFraction?.let { frac ->
                                                        val target = (frac * maxDur).toLong()
                                                        exoPlayerInstance?.seekTo(target)
                                                        playbackPosMs = target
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
                                            isAiSyncing -> "مزامنة..."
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
                                    Text(
                                        text = "السيرفرات: ${currentServer.name} (${serverIndex + 1}/${orderedServers.size})",
                                        color = if (isServersBoxFocused) Color.White else TextWhite,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Internal Sub-Servers & Mirrors Button (sources inside the current server)
                            val innerSourceCount = pageSubServers.size + capturedStreams.size + innerVideoTracks.size
                            var isInnerBoxFocused by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isInnerBoxFocused) CinemaGold else CinemaCyan.copy(alpha = 0.16f)
                                    )
                                    .border(
                                        width = if (isInnerBoxFocused) 2.dp else 1.dp,
                                        color = if (isInnerBoxFocused) FocusBorderGlow else CinemaCyan.copy(alpha = 0.8f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .onFocusChanged { isInnerBoxFocused = it.isFocused }
                                    .clickable {
                                        val wv = webViewInstance
                                        if (isPlayerActive[0] && wv != null && !backgroundWebViewBlanked[0]) {
                                            runCatching { wv.evaluateJavascript(INNER_SERVER_SCANNER_JS, null) }
                                        }
                                        showInnerSourcesPicker = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                    .testTag("btn_inner_sources"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Layers,
                                        contentDescription = "السيرفرات والمصادر الداخلية",
                                        tint = if (isInnerBoxFocused) CinemaBlack else CinemaCyan,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (innerSourceCount > 0) "المصادر الداخلية ($innerSourceCount)" else "المصادر الداخلية",
                                        color = if (isInnerBoxFocused) CinemaBlack else TextWhite,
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

        if (showInnerSourcesPicker) {
            InnerSourcesModal(
                serverName = currentServer.name,
                capturedStreams = capturedStreams,
                activeStreamUrl = activePlayerStreamUrl,
                videoTracks = innerVideoTracks,
                selectedVideoTrackId = selectedVideoTrackId,
                pageSubServers = pageSubServers,
                activePageSubServerId = activePageSubServerId,
                onSelectStream = { selectedStream ->
                    innerSourceSelectionActive = true
                    pendingSubServerClickId = null
                    pendingSubServerClickLabel = null
                    previousStreamUrlBeforeSubSwitch = null
                    subSwitchRequestedAtMs = 0L
                    val currentPos = exoPlayerInstance?.currentPosition?.coerceAtLeast(0L) ?: playbackPosMs
                    if (currentPos >= 3_000L) {
                        pendingModeSwitchPosMs = currentPos
                    }
                    selectedVideoTrackId = null
                    isLoading = true
                    nativePlaybackStarted = false
                    sniffedStream = selectedStream
                    innerStreamNonce += 1
                    triggerHudBanner("🎬 تم التبديل إلى مصدر داخلي داخل نفس السيرفر")
                },
                onSelectVideoTrack = { option ->
                    val player = exoPlayerInstance
                    val selector = player?.trackSelector as? DefaultTrackSelector
                    if (player != null && selector != null) {
                        runCatching {
                            if (option == null) {
                                selectedVideoTrackId = null
                                selector.setParameters(
                                    selector.buildUponParameters()
                                        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                        .setMaxVideoSize(videoQualityMode.maxWidth, videoQualityMode.maxHeight)
                                        .setForceHighestSupportedBitrate(videoQualityMode.forceHighest)
                                )
                                triggerHudBanner("📶 جودة البث: تلقائي (Auto)")
                            } else {
                                val stillValid = player.currentTracks.groups.any { grp ->
                                    grp.mediaTrackGroup == option.trackGroup &&
                                        option.trackIndex in 0 until grp.length &&
                                        grp.isTrackSupported(option.trackIndex)
                                }
                                if (stillValid) {
                                    selectedVideoTrackId = option.id
                                    selector.setParameters(
                                        selector.buildUponParameters()
                                            .setOverrideForType(TrackSelectionOverride(option.trackGroup, option.trackIndex))
                                    )
                                    triggerHudBanner("📶 تم اختيار الجودة: ${option.label}")
                                } else {
                                    selectedVideoTrackId = null
                                    triggerHudBanner("⚠️ تغيّرت جودات البث، أعد فتح المصادر الداخلية")
                                }
                            }
                        }
                    }
                },
                onSelectPageSubServer = { sub ->
                    innerSourceSelectionActive = true
                    val currentPos = exoPlayerInstance?.currentPosition?.coerceAtLeast(0L) ?: playbackPosMs
                    if (currentPos >= 3_000L) {
                        pendingModeSwitchPosMs = currentPos
                    }
                    activePageSubServerId = sub.id
                    selectedVideoTrackId = null
                    val directUrl = sub.directUrl
                    if (!directUrl.isNullOrBlank() && NativeStreamSniffer.isDirectMediaUrl(directUrl)) {
                        pendingSubServerClickId = null
                        pendingSubServerClickLabel = null
                        previousStreamUrlBeforeSubSwitch = null
                        subSwitchRequestedAtMs = 0L
                        isLoading = true
                        nativePlaybackStarted = false
                        sniffedStream = NativeStreamSniffer.buildSniffedStream(
                            streamUrl = directUrl,
                            pageUrl = activeUrl,
                            requestHeaders = null,
                            userAgent = if (webModeTv) WEB_TV_USER_AGENT else STANDARD_CHROME_UA
                        )
                        innerStreamNonce += 1
                        triggerHudBanner("🎬 تم تشغيل السيرفر الداخلي: ${sub.label}")
                    } else {
                        previousStreamUrlBeforeSubSwitch = activePlayerStreamUrl
                        subSwitchRequestedAtMs = System.currentTimeMillis()
                        runCatching { exoPlayerInstance?.stop() }
                        isUsingNativePlayer = false
                        nativePlaybackStarted = false
                        nativeIsBuffering = false
                        showBufferingOverlay = false
                        isLoading = true
                        sniffedStream = null
                        val wv = webViewInstance
                        val wasBlanked = backgroundWebViewBlanked[0]
                        resumeBackgroundWebView(wv)
                        if (wasBlanked && wv != null && !NativeStreamSniffer.isDirectMediaUrl(activeUrl)) {
                            pendingSubServerClickId = sub.id
                            pendingSubServerClickLabel = sub.label
                            loadUrlInWebView(wv, activeUrl)
                        } else if (isPlayerActive[0] && wv != null) {
                            pendingSubServerClickId = sub.id
                            pendingSubServerClickLabel = sub.label
                            runCatching { wv.evaluateJavascript(NETWORK_STREAM_HOOK_JS, null) }
                            mainHandler.postDelayed({
                                dispatchSubServerClickWithRetry(wv, sub.id, sub.label, 0)
                            }, 180L)
                        }
                        triggerHudBanner("🔄 جاري سحب البث من: ${sub.label} (داخل نفس السيرفر)")
                    }
                },
                onRescan = {
                    val wv = webViewInstance
                    if (isPlayerActive[0] && wv != null) {
                        if (backgroundWebViewBlanked[0] && !NativeStreamSniffer.isDirectMediaUrl(activeUrl)) {
                            resumeBackgroundWebView(wv)
                            loadUrlInWebView(wv, activeUrl)
                        } else {
                            runCatching { wv.evaluateJavascript(INNER_SERVER_SCANNER_JS, null) }
                        }
                        triggerHudBanner("🔍 جاري إعادة فحص السيرفرات والمصادر الداخلية...")
                    }
                },
                onDismiss = { showInnerSourcesPicker = false }
            )
        }

        if (showSubtitlePicker) {
            SubtitlePickerModal(
                tracks = availableSubtitleTracks,
                selectedTrack = selectedSubtitleTrack,
                subtitlesEnabled = subtitlesEnabled,
                isLoadingTracks = isLoadingSubtitleList,
                onSelectTrack = { track ->
                    subtitlesEnabled = true
                    selectedSubtitleTrack = track
                    triggerHudBanner("💬 جاري تحميل الترجمة: ${track.fileName.ifBlank { "عربي أونلاين" }}")
                },
                onDisableSubtitles = {
                    subtitlesEnabled = false
                    triggerHudBanner("💬 تم إيقاف الترجمة")
                },
                onDismiss = { showSubtitlePicker = false }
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
                        Text(
                            text = "السيرفر: ${currentServer.name}",
                            color = TextWhite,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "الترجمة العربية: $subtitleStatusLabel (${subtitleCues.size} سطر)",
                            color = CinemaCyan,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "الترجمة الذكية AI: ${if (aiSmartSubtitlesEnabled) "مفعّلة" else "متوقفة"} • تزامن مضمن: ${if (hasEmbeddedSubtitles) "متوفر (${embeddedSubtitleLang ?: "تلقائي"})" else "غير متوفر"}",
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
                        Text(
                            text = "تسريع العتاد: ${hwAccelMode.labelAr}",
                            color = CinemaCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!activeVideoDecoderName.isNullOrBlank()) {
                            val typeLabel = when (activeVideoDecoderIsHardware) {
                                true -> "عتاد فعلي (Hardware)"
                                false -> "معالجة برمجية (Software)"
                                null -> "غير محدد"
                            }
                            Text(
                                text = "مفكّك MediaCodec الفعلي: $activeVideoDecoderName • $typeLabel",
                                color = if (activeVideoDecoderIsHardware == true) CinemaCyan else CinemaGold,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val currentDroppedFrames = droppedVideoFramesCounter[0]
                            Text(
                                text = "الإطارات المتساقطة: $currentDroppedFrames",
                                color = if (currentDroppedFrames > 15) CinemaRed else TextGray,
                                fontSize = 11.sp
                            )
                        }
                        if (deviceHardwareCodecs.isNotEmpty()) {
                            Text(
                                text = "عتاد MediaCodec المدعوم: " + deviceHardwareCodecs.joinToString(" • ") { "${it.formatLabel} (${it.decoderName})" },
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
                                text = "الدقة الفعلية: $activeVideoResolution",
                                color = CinemaGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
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
            isPlayerActive[0] = false
            val finalPos = exoPlayerInstance?.currentPosition?.coerceAtLeast(0L) ?: playbackPosMs
            val finalDur = exoPlayerInstance?.duration?.coerceAtLeast(0L) ?: nativeDurationMs
            if (tmdbId > 0 && finalPos >= 3_000L) {
                onSaveProgress(season, episode, finalPos, finalDur, currentServer.id)
            }
            runCatching { CookieManager.getInstance().flush() }
            runCatching {
                exoPlayerInstance?.stop()
                exoPlayerInstance?.release()
            }
            exoPlayerInstance = null
            runCatching {
                val wv = webViewInstance
                wv?.resumeTimers()
                (wv?.parent as? ViewGroup)?.removeView(wv)
                wv?.stopLoading()
                wv?.destroy()
            }
            webViewInstance = null
            runCatching {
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
