package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.media3.common.TrackGroup
import com.example.data.extractor.SniffedStream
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

data class PageSubServer(
    val id: String,
    val label: String,
    val isActive: Boolean = false,
    val directUrl: String? = null
)

data class VideoTrackOption(
    val id: String,
    val label: String,
    val detail: String,
    val width: Int,
    val height: Int,
    val bitrate: Int,
    val trackGroup: TrackGroup,
    val trackIndex: Int
)

@Composable
fun InnerSourcesModal(
    serverName: String,
    capturedStreams: List<SniffedStream>,
    activeStreamUrl: String?,
    videoTracks: List<VideoTrackOption>,
    selectedVideoTrackId: String?,
    pageSubServers: List<PageSubServer>,
    activePageSubServerId: String?,
    onSelectStream: (SniffedStream) -> Unit,
    onSelectVideoTrack: (VideoTrackOption?) -> Unit,
    onSelectPageSubServer: (PageSubServer) -> Unit,
    onRescan: () -> Unit,
    onDismiss: () -> Unit
) {
    val firstItemFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { firstItemFocus.requestFocus() }
    }

    val safeSubServers = remember(pageSubServers) { pageSubServers.distinctBy { it.id } }
    val safeStreams = remember(capturedStreams) { capturedStreams.distinctBy { it.streamUrl } }
    val safeVideoTracks = remember(videoTracks) { videoTracks.distinctBy { it.id } }
    val hasAnyContent = safeSubServers.isNotEmpty() || safeStreams.isNotEmpty() || safeVideoTracks.isNotEmpty()

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .heightIn(max = 520.dp)
                .padding(12.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CinemaDark),
            border = BorderStroke(1.dp, CinemaCyan.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = CinemaCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "السيرفرات والمصادر الداخلية",
                            color = TextWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = serverName,
                            color = CinemaGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onRescan,
                        modifier = Modifier.testTag("btn_rescan_inner_sources")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "إعادة فحص المصادر",
                            tint = CinemaGold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("btn_close_inner_sources")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = TextGray
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!hasAnyContent) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CinemaSurface)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "لم تظهر مصادر أو سيرفرات داخلية إضافية بعد. اضغط زر التحديث بعد بدء البث أو انتظر لحظة.",
                            color = TextGray,
                            fontSize = 12.sp
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 380.dp)
                    ) {
                        // 1. Real sub-servers detected inside the current embed page
                        if (safeSubServers.isNotEmpty()) {
                            item(key = "hdr_sub_servers") {
                                SectionHeader(
                                    icon = Icons.Default.Dns,
                                    title = "سيرفرات داخل صفحة السيرفر (${safeSubServers.size})"
                                )
                            }
                            itemsIndexed(
                                items = safeSubServers,
                                key = { idx, sub -> "sub_${idx}_${sub.id}" }
                            ) { idx, sub ->
                                val isActive = sub.id == activePageSubServerId || (activePageSubServerId == null && sub.isActive)
                                InnerOptionRow(
                                    title = sub.label,
                                    subtitle = when {
                                        isActive -> "مُفعّل حالياً"
                                        !sub.directUrl.isNullOrBlank() -> "بث مباشر جاهز للتشغيل الفوري في المشغل المدمج"
                                        else -> "اضغط لسحب البث من هذا السيرفر الداخلي"
                                    },
                                    badge = if (!sub.directUrl.isNullOrBlank()) formatBadgeForUrl(sub.directUrl) else "داخلي",
                                    isSelected = isActive,
                                    focusRequester = if (idx == 0) firstItemFocus else null,
                                    tag = "inner_sub_server_${sub.id}",
                                    onClick = {
                                        onSelectPageSubServer(sub)
                                        onDismiss()
                                    }
                                )
                            }
                        }

                        // 2. Real stream URLs / mirrors captured from the current server
                        if (safeStreams.isNotEmpty()) {
                            item(key = "hdr_captured_streams") {
                                SectionHeader(
                                    icon = Icons.Default.PlayArrow,
                                    title = "البثوث والمرايا المسحوبة (${safeStreams.size})"
                                )
                            }
                            itemsIndexed(
                                items = safeStreams,
                                key = { idx, stream -> "strm_${idx}_${stream.streamUrl.hashCode()}" }
                            ) { idx, stream ->
                                val isActive = stream.streamUrl == activeStreamUrl
                                val host = runCatching { Uri.parse(stream.streamUrl).host?.removePrefix("www.") }.getOrNull()
                                    ?.takeIf { it.isNotBlank() } ?: "بث مباشر"
                                val formatBadge = formatBadgeForUrl(stream.streamUrl)
                                val qualityHint = qualityHintForUrl(stream.streamUrl)
                                InnerOptionRow(
                                    title = "مصدر ${idx + 1} • $host",
                                    subtitle = qualityHint,
                                    badge = formatBadge,
                                    isSelected = isActive,
                                    focusRequester = if (safeSubServers.isEmpty() && idx == 0) firstItemFocus else null,
                                    tag = "inner_stream_$idx",
                                    onClick = {
                                        onSelectStream(stream)
                                        onDismiss()
                                    }
                                )
                            }
                        }

                        // 3. Real video quality/track variants inside current ExoPlayer stream
                        if (safeVideoTracks.isNotEmpty()) {
                            item(key = "hdr_video_tracks") {
                                SectionHeader(
                                    icon = Icons.Default.Tune,
                                    title = "جودات البث الحالي (${safeVideoTracks.size})"
                                )
                            }
                            item(key = "track_auto") {
                                InnerOptionRow(
                                    title = "تلقائي (Auto)",
                                    subtitle = "يختار أفضل جودة تلقائياً حسب سرعة الإنترنت",
                                    badge = "AUTO",
                                    isSelected = selectedVideoTrackId == null,
                                    focusRequester = if (safeSubServers.isEmpty() && safeStreams.isEmpty()) firstItemFocus else null,
                                    tag = "inner_track_auto",
                                    onClick = {
                                        onSelectVideoTrack(null)
                                        onDismiss()
                                    }
                                )
                            }
                            itemsIndexed(
                                items = safeVideoTracks,
                                key = { idx, track -> "trk_${idx}_${track.id}" }
                            ) { _, track ->
                                InnerOptionRow(
                                    title = track.label,
                                    subtitle = track.detail,
                                    badge = if (track.height > 0) "${track.height}p" else "HD",
                                    isSelected = track.id == selectedVideoTrackId,
                                    tag = "inner_track_${track.id}",
                                    onClick = {
                                        onSelectVideoTrack(track)
                                        onDismiss()
                                    }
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
private fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CinemaGold,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            color = CinemaGold,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun InnerOptionRow(
    title: String,
    subtitle: String,
    badge: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
    tag: String
) {
    var isFocused by remember { mutableStateOf(false) }

    val rowModifier = Modifier
        .fillMaxWidth()
        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
        .clip(RoundedCornerShape(10.dp))
        .background(
            when {
                isFocused -> CinemaRed
                isSelected -> CinemaSurfaceVariant
                else -> CinemaSurface
            }
        )
        .border(
            width = if (isFocused) 2.dp else if (isSelected) 1.5.dp else 1.dp,
            color = when {
                isFocused -> FocusBorderGlow
                isSelected -> CinemaCyan
                else -> Color.White.copy(alpha = 0.08f)
            },
            shape = RoundedCornerShape(10.dp)
        )
        .onFocusChanged { isFocused = it.isFocused }
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 10.dp)
        .testTag(tag)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(
                    if (isSelected) CinemaCyan.copy(alpha = 0.22f) else CinemaBlack.copy(alpha = 0.5f)
                )
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                text = badge,
                color = if (isSelected) CinemaCyan else CinemaGold,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextWhite,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = if (isFocused) Color.White.copy(alpha = 0.9f) else TextGray,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "مُفعّل",
                tint = CinemaCyan,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun formatBadgeForUrl(url: String): String {
    val lower = url.lowercase(Locale.ROOT)
    return when {
        lower.contains(".m3u8") || lower.contains("format=hls") || lower.contains("/playlist") -> "HLS"
        lower.contains(".mpd") -> "DASH"
        lower.contains(".mkv") -> "MKV"
        lower.contains(".webm") -> "WEBM"
        lower.contains(".mp4") -> "MP4"
        else -> "STREAM"
    }
}

private fun qualityHintForUrl(url: String): String {
    val lower = url.lowercase(Locale.ROOT)
    return when {
        lower.contains("master.m3u8") || lower.contains("master.txt") || lower.contains(".mpd") ->
            "قائمة رئيسية متعددة الجودات (Master)"
        lower.contains("2160") || lower.contains("4k") || lower.contains("uhd") -> "جودة 4K UHD"
        lower.contains("1440") || lower.contains("2k") -> "جودة 2K QHD"
        lower.contains("1080") || lower.contains("fhd") -> "جودة 1080p FHD"
        lower.contains("720") || lower.contains("hd") -> "جودة 720p HD"
        lower.contains("480") || lower.contains("sd") -> "جودة 480p SD"
        else -> "بث مباشر قابل للتبديل الفوري"
    }
}
