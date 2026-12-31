package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.extractor.NativeStreamSniffer
import com.example.data.extractor.SniffedStream
import com.example.ui.screens.VideoQualityMode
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
import java.util.Locale

data class VideoQualityTrack(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val width: Int,
    val height: Int,
    val bitrateBps: Int,
    val frameRate: Float,
    val codecs: String?,
    val isSelected: Boolean,
    val isSupported: Boolean
) {
    val badge: String
        get() = when {
            height >= 2000 || width >= 3500 -> "4K"
            height >= 1400 || width >= 2500 -> "2K"
            height >= 1000 || width >= 1800 -> "1080p"
            height >= 680 || width >= 1200 -> "720p"
            height >= 460 || width >= 800 -> "480p"
            height >= 340 || width >= 600 -> "360p"
            height > 0 -> "${height}p"
            width > 0 -> "${width}w"
            else -> "AUTO"
        }

    val tierLabel: String
        get() = when {
            height >= 2000 || width >= 3500 -> "2160p Ultra HD (4K)"
            height >= 1400 || width >= 2500 -> "1440p Quad HD (2K)"
            height >= 1000 || width >= 1800 -> "1080p Full HD"
            height >= 680 || width >= 1200 -> "720p HD"
            height >= 460 || width >= 800 -> "480p SD"
            height >= 340 || width >= 600 -> "360p"
            height > 0 -> "${height}p"
            else -> "جودة البث"
        }

    val formattedDetails: String
        get() = buildList {
            if (width > 0 && height > 0) add("${width}×${height}")
            if (bitrateBps > 0) add(formatBitrateMbps(bitrateBps))
            if (frameRate >= 1f) {
                val fpsText = if (frameRate % 1f < 0.1f) {
                    "${frameRate.toInt()} fps"
                } else {
                    String.format(Locale.US, "%.1f fps", frameRate)
                }
                add(fpsText)
            }
            val friendlyCodec = formatCodecShortName(codecs)
            if (!friendlyCodec.isNullOrBlank()) add(friendlyCodec)
        }.joinToString(" • ")
}

fun formatStreamProtocolBadge(url: String, mimeType: String? = null): String {
    val lower = url.lowercase(Locale.ROOT)
    val mime = mimeType.orEmpty().lowercase(Locale.ROOT)
    return when {
        mime.contains("mpegurl") || lower.contains(".m3u8") || lower.contains("format=hls") || lower.contains("/playlist") -> "HLS"
        mime.contains("dash") || lower.contains(".mpd") -> "DASH"
        mime.contains("mp4") || lower.contains(".mp4") -> "MP4"
        mime.contains("matroska") || lower.contains(".mkv") -> "MKV"
        mime.contains("webm") || lower.contains(".webm") -> "WEBM"
        else -> "STREAM"
    }
}

fun inferStreamQualityHint(url: String): String {
    val lower = url.lowercase(Locale.ROOT)
    return when {
        lower.contains("master.m3u8") || lower.contains("master.txt") || lower.contains(".mpd") -> "Master"
        lower.contains("2160") || lower.contains("4k") || lower.contains("uhd") -> "4K"
        NativeStreamSniffer.is2kUrl(lower) -> "2K"
        lower.contains("1080") || lower.contains("fhd") -> "1080p"
        lower.contains("720") -> "720p"
        lower.contains("480") -> "480p"
        lower.contains("360") -> "360p"
        lower.contains("240") -> "240p"
        lower.contains(".m3u8") -> "HLS"
        lower.contains(".mkv") -> "MKV"
        lower.contains(".mp4") -> "MP4"
        else -> "بث"
    }
}

fun formatBitrateMbps(bitrateBps: Int): String {
    if (bitrateBps <= 0) return ""
    return if (bitrateBps >= 1_000_000) {
        String.format(Locale.US, "%.1f Mbps", bitrateBps / 1_000_000.0)
    } else {
        "${bitrateBps / 1_000} kbps"
    }
}

fun formatCodecShortName(codecs: String?): String? {
    if (codecs.isNullOrBlank()) return null
    val lower = codecs.lowercase(Locale.ROOT)
    return when {
        lower.contains("avc") || lower.contains("h264") -> "H.264"
        lower.contains("hev") || lower.contains("hvc") || lower.contains("h265") -> "HEVC"
        lower.contains("av01") || lower.contains("av1") -> "AV1"
        lower.contains("vp09") || lower.contains("vp9") -> "VP9"
        lower.contains("vp08") || lower.contains("vp8") -> "VP8"
        else -> codecs.substringBefore('.').uppercase(Locale.ROOT).take(6)
    }
}

private fun extractStreamHost(url: String): String {
    return runCatching {
        Uri.parse(url).host?.removePrefix("www.").orEmpty()
    }.getOrDefault("").ifBlank { "رابط بث" }
}

private fun extractStreamPathPreview(url: String): String {
    return runCatching {
        val uri = Uri.parse(url)
        val path = uri.path.orEmpty().ifBlank { "/" }
        if (path.length > 48) "…" + path.takeLast(46) else path
    }.getOrDefault(url.takeLast(48))
}

@Composable
fun StreamQualityModal(
    serverName: String,
    activeStream: SniffedStream?,
    discoveredStreams: List<SniffedStream>,
    activeResolution: String?,
    activeBitrateBps: Int,
    activeDecoderName: String?,
    activeDecoderIsHardware: Boolean?,
    isUsingNativePlayer: Boolean,
    qualityMode: VideoQualityMode,
    qualityTracks: List<VideoQualityTrack>,
    manualTrackSelectedId: String?,
    onlyMainMaster: Boolean = false,
    onSelectQualityMode: (VideoQualityMode) -> Unit,
    onSelectQualityTrack: (VideoQualityTrack?) -> Unit,
    onSelectStream: (SniffedStream) -> Unit,
    onCopyStreamUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val initialFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { initialFocusRequester.requestFocus() }
    }

    val hasMainMasterInModal = remember(discoveredStreams, activeStream, onlyMainMaster) {
        onlyMainMaster && (
            (activeStream != null && NativeStreamSniffer.isMainMasterM3u8(activeStream.streamUrl)) ||
                discoveredStreams.any { NativeStreamSniffer.isMainMasterM3u8(it.streamUrl) }
            )
    }
    val displayActiveStream = remember(activeStream, discoveredStreams, hasMainMasterInModal, onlyMainMaster) {
        activeStream?.takeIf { candidate ->
            val inDiscovered = !onlyMainMaster || discoveredStreams.any { it.streamUrl == candidate.streamUrl }
            inDiscovered && (!hasMainMasterInModal || NativeStreamSniffer.isMainMasterM3u8(candidate.streamUrl))
        }
    }
    val activeProtocol = displayActiveStream?.let { formatStreamProtocolBadge(it.streamUrl, it.mimeType) }
    val activeHeaderBadge = buildList {
        if (!activeProtocol.isNullOrBlank()) add(activeProtocol)
        if (!activeResolution.isNullOrBlank()) {
            add(activeResolution)
        } else {
            val selectedTrack = qualityTracks.firstOrNull { it.isSelected }
            if (selectedTrack != null) add(selectedTrack.badge)
        }
    }.joinToString(" • ").ifBlank { if (isUsingNativePlayer) "مباشر" else "جاري الالتقاط" }

    val orderedStreams = remember(discoveredStreams, displayActiveStream, onlyMainMaster) {
        val combined = if (displayActiveStream == null || onlyMainMaster) {
            discoveredStreams
        } else {
            listOf(displayActiveStream) + discoveredStreams
        }
        val filtered = NativeStreamSniffer.filterStreamsForServer(
            combined.distinctBy { it.streamUrl },
            onlyMainMaster
        )
        filtered.sortedWith(
            compareByDescending<SniffedStream> { NativeStreamSniffer.isPrimaryRousavMainMaster(it.streamUrl) }
                .thenByDescending { NativeStreamSniffer.isMainMasterM3u8(it.streamUrl) }
                .thenByDescending { NativeStreamSniffer.isMasterM3u8(it.streamUrl) }
                .thenByDescending { NativeStreamSniffer.streamQualityScore(it.streamUrl) }
                .thenByDescending { it.streamUrl == displayActiveStream?.streamUrl }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 580.dp)
                .padding(horizontal = 12.dp, vertical = 16.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = CinemaDark),
            border = BorderStroke(1.5.dp, CinemaGold.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                CinemaSurface.copy(alpha = 0.45f),
                                CinemaDark,
                                CinemaBlack.copy(alpha = 0.92f)
                            )
                        )
                    )
                    .padding(18.dp)
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CinemaGold.copy(alpha = 0.16f))
                            .border(1.dp, CinemaGold.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.HighQuality,
                            contentDescription = null,
                            tint = CinemaGold,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "البث والجودات",
                            color = TextWhite,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "$serverName • $activeHeaderBadge",
                            color = CinemaCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("btn_close_stream_quality_modal")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = TextGray
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                ) {
                    // Section 1: Active Stream Summary Card
                    item(key = "active_stream_summary") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(CinemaSurface)
                                .border(1.dp, CinemaCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Sensors,
                                        contentDescription = null,
                                        tint = if (displayActiveStream != null) CinemaCyan else CinemaGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (displayActiveStream != null) "البث النشط الآن" else "بانتظار التقاط رابط البث",
                                        color = if (displayActiveStream != null) CinemaCyan else CinemaGold,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.weight(1f))
                                    if (!activeProtocol.isNullOrBlank()) {
                                        QualityPillBadge(
                                            text = activeProtocol,
                                            accent = CinemaGold
                                        )
                                    }
                                    if (!activeResolution.isNullOrBlank()) {
                                        QualityPillBadge(
                                            text = activeResolution,
                                            accent = CinemaCyan
                                        )
                                    }
                                }

                                val metaParts = buildList {
                                    if (activeBitrateBps > 0) add(formatBitrateMbps(activeBitrateBps))
                                    if (!activeDecoderName.isNullOrBlank()) {
                                        val decType = when (activeDecoderIsHardware) {
                                            true -> "HW"
                                            false -> "SW"
                                            null -> ""
                                        }
                                        add(if (decType.isNotEmpty()) "$decType • $activeDecoderName" else activeDecoderName)
                                    }
                                }
                                if (metaParts.isNotEmpty()) {
                                    Text(
                                        text = metaParts.joinToString(" • "),
                                        color = TextGray,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (displayActiveStream != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(CinemaBlack.copy(alpha = 0.5f))
                                            .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                                    ) {
                                        Text(
                                            text = displayActiveStream.streamUrl,
                                            color = TextWhite.copy(alpha = 0.85f),
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = androidx.compose.ui.text.TextStyle(textDirection = TextDirection.Ltr),
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { onCopyStreamUrl(displayActiveStream.streamUrl) },
                                            modifier = Modifier.testTag("btn_copy_active_stream_url")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ContentCopy,
                                                contentDescription = "نسخ رابط البث",
                                                tint = CinemaGold,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "يتم الآن فحص السيرفر لاستخراج رابط الفيديو والجودات المتاحة تلقائياً...",
                                        color = TextGray,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }

                    // Section 2: Quality Mode Quick Selector
                    item(key = "quality_mode_row") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = CinemaGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "وضع اختيار الجودة",
                                    color = TextWhite,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                VideoQualityMode.entries.forEach { mode ->
                                    val isModeSelected = manualTrackSelectedId == null && qualityMode == mode
                                    var isFocused by remember { mutableStateOf(false) }
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .heightIn(min = 48.dp)
                                            .then(
                                                if (mode == VideoQualityMode.AUTO) Modifier.focusRequester(initialFocusRequester)
                                                else Modifier
                                            )
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                when {
                                                    isFocused -> CinemaGold
                                                    isModeSelected -> CinemaCyan.copy(alpha = 0.22f)
                                                    else -> CinemaSurfaceVariant
                                                }
                                            )
                                            .border(
                                                width = 1.5.dp,
                                                color = when {
                                                    isFocused -> FocusBorderGlow
                                                    isModeSelected -> CinemaCyan
                                                    else -> Color.Transparent
                                                },
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .onFocusChanged { isFocused = it.isFocused }
                                            .clickable { onSelectQualityMode(mode) }
                                            .padding(horizontal = 14.dp, vertical = 10.dp)
                                            .testTag("quality_mode_${mode.name.lowercase(Locale.ROOT)}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = mode.badge,
                                            color = when {
                                                isFocused -> CinemaBlack
                                                isModeSelected -> CinemaCyan
                                                else -> TextWhite
                                            },
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Section 3: Exact Video Quality Tracks from ExoPlayer
                    item(key = "quality_tracks_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = CinemaCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "الجودات المتاحة في البث (${qualityTracks.size})",
                                color = TextWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Auto ABR Track Option
                    item(key = "track_auto_abr") {
                        val isAutoActive = manualTrackSelectedId == null
                        var isFocused by remember { mutableStateOf(false) }
                        val activeAutoHeightBadge = remember(activeResolution, qualityTracks) {
                            val w = activeResolution
                                ?.substringBefore('×', "")
                                ?.substringBefore('x', "")
                                ?.trim()
                                ?.toIntOrNull() ?: 0
                            val h = activeResolution
                                ?.substringAfter('×', "")
                                ?.substringAfter('x', "")
                                ?.trim()
                                ?.toIntOrNull() ?: 0
                            when {
                                h >= 2000 || w >= 3500 -> "4K"
                                h >= 1400 || w >= 2500 -> "2K"
                                h >= 1000 || w >= 1800 -> "1080p"
                                h >= 680 || w >= 1200 -> "720p"
                                h >= 460 || w >= 800 -> "480p"
                                h >= 340 || w >= 600 -> "360p"
                                h > 0 -> "${h}p"
                                else -> qualityTracks.firstOrNull { it.isSelected && it.badge != "AUTO" }?.badge.orEmpty()
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        isAutoActive -> CinemaSurfaceVariant
                                        isFocused -> CinemaSurface
                                        else -> CinemaSurface.copy(alpha = 0.65f)
                                    }
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = when {
                                        isFocused -> FocusBorderGlow
                                        isAutoActive -> CinemaCyan
                                        else -> Color.Transparent
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .onFocusChanged { isFocused = it.isFocused }
                                .clickable { onSelectQualityTrack(null) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("quality_track_auto")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isAutoActive) CinemaCyan.copy(alpha = 0.2f) else CinemaBlack.copy(alpha = 0.4f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isAutoActive) Icons.Default.CheckCircle else Icons.Default.Tune,
                                        contentDescription = null,
                                        tint = if (isAutoActive) CinemaCyan else TextGray,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (activeAutoHeightBadge.isNotBlank()) "تلقائي ذكي (Auto $activeAutoHeightBadge)" else "تلقائي ذكي (Auto ABR)",
                                        color = TextWhite,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (activeAutoHeightBadge.isNotBlank()) "الجودة النشطة حالياً: $activeAutoHeightBadge (تتكيف مع سرعة الإنترنت)" else "يختار أفضل جودة مناسبة لسرعة الإنترنت تلقائياً",
                                        color = TextGray,
                                        fontSize = 11.sp
                                    )
                                }
                                if (isAutoActive) {
                                    val autoPillText = if (activeAutoHeightBadge.isNotBlank()) "Auto $activeAutoHeightBadge" else qualityMode.badge
                                    QualityPillBadge(text = autoPillText, accent = CinemaCyan)
                                }
                            }
                        }
                    }

                    if (qualityTracks.isEmpty()) {
                        item(key = "no_quality_tracks") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CinemaSurface.copy(alpha = 0.5f))
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = if (isUsingNativePlayer) {
                                        "جاري قراءة جودات البث الفعلية من قائمة الفيديو..."
                                    } else {
                                        "ستظهر الجودات الدقيقة (2K 1440p / 1080p / 720p / 480p...) فور بدء البث في المشغل المدمج."
                                    },
                                    color = TextGray,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    } else {
                        items(qualityTracks, key = { "qtrack_${it.id}" }) { track ->
                            val isSelected = manualTrackSelectedId == track.id ||
                                (manualTrackSelectedId == null && track.isSelected)
                            var isFocused by remember { mutableStateOf(false) }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            isSelected -> CinemaSurfaceVariant
                                            isFocused -> CinemaSurface
                                            else -> CinemaSurface.copy(alpha = 0.65f)
                                        }
                                    )
                                    .border(
                                        width = 1.5.dp,
                                        color = when {
                                            isFocused -> FocusBorderGlow
                                            manualTrackSelectedId == track.id -> CinemaGold
                                            track.isSelected -> CinemaCyan.copy(alpha = 0.8f)
                                            else -> Color.Transparent
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .onFocusChanged { isFocused = it.isFocused }
                                    .clickable(enabled = track.isSupported) {
                                        onSelectQualityTrack(track)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("quality_track_${track.badge}_${track.bitrateBps}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                when {
                                                    manualTrackSelectedId == track.id -> CinemaRed
                                                    track.isSelected -> CinemaCyan.copy(alpha = 0.2f)
                                                    else -> CinemaBlack.copy(alpha = 0.4f)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = when {
                                                manualTrackSelectedId == track.id -> Color.White
                                                track.isSelected -> CinemaCyan
                                                else -> CinemaGold
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = track.tierLabel,
                                                color = if (track.isSupported) TextWhite else TextGray,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (track.isSelected && manualTrackSelectedId == null) {
                                                Text(
                                                    text = "• تعمل الآن",
                                                    color = CinemaCyan,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                        val details = track.formattedDetails
                                        if (details.isNotBlank()) {
                                            Text(
                                                text = details,
                                                color = TextGray,
                                                fontSize = 11.sp,
                                                style = androidx.compose.ui.text.TextStyle(textDirection = TextDirection.Ltr)
                                            )
                                        }
                                    }
                                    QualityPillBadge(
                                        text = if (!track.isSupported) "غير مدعوم" else track.badge,
                                        accent = when {
                                            !track.isSupported -> CinemaRed
                                            manualTrackSelectedId == track.id -> CinemaGold
                                            track.isSelected -> CinemaCyan
                                            else -> CinemaGold
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Section 4: Discovered Stream URLs on Current Server
                    item(key = "discovered_streams_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sensors,
                                contentDescription = null,
                                tint = CinemaGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "روابط البث المكتشفة (${orderedStreams.size})",
                                color = TextWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (orderedStreams.isEmpty()) {
                        item(key = "no_discovered_streams") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CinemaSurface.copy(alpha = 0.5f))
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = "لم يتم التقاط رابط بث مباشر بعد من سيرفر $serverName.",
                                    color = TextGray,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    } else {
                        items(orderedStreams, key = { "stream_${it.streamUrl}" }) { candidate ->
                            val isActiveCandidate = displayActiveStream?.streamUrl == candidate.streamUrl
                            val protocol = formatStreamProtocolBadge(candidate.streamUrl, candidate.mimeType)
                            val hint = inferStreamQualityHint(candidate.streamUrl)
                            val host = extractStreamHost(candidate.streamUrl)
                            val pathPreview = extractStreamPathPreview(candidate.streamUrl)
                            var isFocused by remember { mutableStateOf(false) }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 54.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            isActiveCandidate -> CinemaSurfaceVariant
                                            isFocused -> CinemaSurface
                                            else -> CinemaSurface.copy(alpha = 0.6f)
                                        }
                                    )
                                    .border(
                                        width = 1.5.dp,
                                        color = when {
                                            isFocused -> FocusBorderGlow
                                            isActiveCandidate -> CinemaGold
                                            else -> Color.Transparent
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .onFocusChanged { isFocused = it.isFocused }
                                    .clickable { onSelectStream(candidate) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("discovered_stream_item")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isActiveCandidate) CinemaRed else CinemaBlack.copy(alpha = 0.45f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isActiveCandidate) Icons.Default.CheckCircle else Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = if (isActiveCandidate) Color.White else CinemaGold,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = host,
                                                color = TextWhite,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            QualityPillBadge(text = protocol, accent = CinemaCyan)
                                            if (hint != protocol) {
                                                QualityPillBadge(text = hint, accent = CinemaGold)
                                            }
                                        }
                                        Text(
                                            text = pathPreview,
                                            color = TextGray,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = androidx.compose.ui.text.TextStyle(textDirection = TextDirection.Ltr)
                                        )
                                    }
                                    if (isActiveCandidate) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "محدد",
                                            color = CinemaGold,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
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
}

@Composable
private fun QualityPillBadge(
    text: String,
    accent: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1
        )
    }
}
