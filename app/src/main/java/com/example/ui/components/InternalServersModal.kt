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
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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

enum class InternalServerKind(val badge: String) {
    DOM_BUTTON("SOURCE"),
    SELECT_OPTION("MENU"),
    IFRAME_MIRROR("IFRAME")
}

data class InternalEmbedServer(
    val id: String,
    val name: String,
    val kind: InternalServerKind,
    val actionKey: String,
    val detail: String,
    val isActive: Boolean
)

@Composable
fun InternalServersModal(
    mainServerName: String,
    internalServers: List<InternalEmbedServer>,
    selectedInternalServerId: String?,
    discoveredStreams: List<SniffedStream>,
    activeStream: SniffedStream?,
    isScanning: Boolean,
    isWebPlayerVisible: Boolean,
    onSelectInternalServer: (InternalEmbedServer) -> Unit,
    onSelectDiscoveredStream: (SniffedStream) -> Unit,
    onRefreshScan: () -> Unit,
    onToggleRevealWebPlayer: () -> Unit,
    onOpenMainServers: () -> Unit,
    onDismiss: () -> Unit
) {
    // Open directly on the tab that has discovered entries (defaulting to captured streams if DOM list is empty)
    var activeTab by remember {
        mutableIntStateOf(
            if (internalServers.isNotEmpty() || discoveredStreams.isEmpty()) 0 else 1
        )
    }
    val initialFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { initialFocusRequester.requestFocus() }
    }

    val orderedStreams = remember(discoveredStreams, activeStream) {
        if (activeStream == null) {
            discoveredStreams
        } else {
            (listOf(activeStream) + discoveredStreams).distinctBy { it.streamUrl }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(16.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = CinemaDark),
            border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.55f))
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
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CinemaGold.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = null,
                            tint = CinemaGold,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "السيرفرات الداخلية المدمجة",
                            color = TextWhite,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$mainServerName  •  ${internalServers.size} داخلي  •  ${orderedStreams.size} رابط بث",
                            color = TextGray,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onRefreshScan,
                        modifier = Modifier.testTag("btn_scan_internal_servers")
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                color = CinemaGold,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "إعادة فحص السيرفرات الداخلية",
                                tint = CinemaGold
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("internal_servers_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = TextGray
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CinemaSurface)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InternalTabButton(
                        title = "سيرفرات المشغل (${internalServers.size})",
                        icon = Icons.Default.Layers,
                        selected = activeTab == 0,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(initialFocusRequester)
                            .testTag("internal_servers_tab_dom"),
                        onClick = { activeTab = 0 }
                    )
                    InternalTabButton(
                        title = "روابط البث (${orderedStreams.size})",
                        icon = Icons.Default.Sensors,
                        selected = activeTab == 1,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("internal_servers_tab_streams"),
                        onClick = { activeTab = 1 }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (activeTab == 0) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 290.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (internalServers.isEmpty()) {
                            item {
                                InternalEmptyNotice(
                                    icon = Icons.Default.Layers,
                                    message = if (isScanning) {
                                        "جاري فحص السيرفرات الداخلية داخل صفحة الفيديو..."
                                    } else {
                                        "لم تظهر سيرفرات داخلية قابلة للقراءة من هذا المشغل (بعض المشغلات تخفيها داخل إطار خارجي محمي). يمكنك التبديل بين روابط البث الملتقطة أو فتح مشغل السيرفر الأصلي بالأسفل."
                                    }
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = internalServers,
                                key = { _, srv -> srv.id }
                            ) { index, server ->
                                val isChosen = selectedInternalServerId == server.id
                                val isActiveNow = isChosen || (selectedInternalServerId == null && server.isActive)
                                val badgeColor = when (server.kind) {
                                    InternalServerKind.IFRAME_MIRROR -> CinemaCyan
                                    InternalServerKind.SELECT_OPTION -> CinemaGold
                                    InternalServerKind.DOM_BUTTON -> CinemaGold
                                }
                                InternalOptionRow(
                                    title = server.name,
                                    subtitle = server.detail.ifBlank { "مصدر داخلي مدمج داخل المشغل" },
                                    badge = server.kind.badge,
                                    badgeColor = badgeColor,
                                    isSelected = isChosen,
                                    isActiveNow = isActiveNow,
                                    isLtrSubtitle = server.kind == InternalServerKind.IFRAME_MIRROR,
                                    modifier = Modifier.testTag("internal_server_item_$index"),
                                    onClick = {
                                        onSelectInternalServer(server)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 290.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (orderedStreams.isEmpty()) {
                            item {
                                InternalEmptyNotice(
                                    icon = Icons.Default.Sensors,
                                    message = "لم يتم التقاط روابط بث مباشرة بعد من هذا السيرفر. انتظر لحظات أو اضغط إعادة الفحص."
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = orderedStreams,
                                key = { _, candidate -> candidate.streamUrl }
                            ) { index, candidate ->
                                val isActiveCandidate = activeStream?.streamUrl == candidate.streamUrl
                                val protocol = formatStreamProtocolBadge(candidate.streamUrl, candidate.mimeType)
                                val hint = inferStreamQualityHint(candidate.streamUrl)
                                val host = extractInternalHost(candidate.streamUrl)
                                val pathPreview = extractInternalPathPreview(candidate.streamUrl)
                                InternalOptionRow(
                                    title = "$host${if (hint != protocol) " • $hint" else ""}",
                                    subtitle = pathPreview,
                                    badge = protocol,
                                    badgeColor = CinemaCyan,
                                    isSelected = isActiveCandidate,
                                    isActiveNow = isActiveCandidate,
                                    isLtrSubtitle = true,
                                    modifier = Modifier.testTag("internal_stream_item_$index"),
                                    onClick = {
                                        onSelectDiscoveredStream(candidate)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Footer action shortcuts
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InternalFooterAction(
                        label = if (isWebPlayerVisible) "العودة للمشغل الأصلي" else "فتح مشغل السيرفر",
                        icon = Icons.Default.OpenInBrowser,
                        accent = CinemaCyan,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_reveal_web_player"),
                        onClick = {
                            onToggleRevealWebPlayer()
                            onDismiss()
                        }
                    )
                    InternalFooterAction(
                        label = "السيرفرات الرئيسية",
                        icon = Icons.Default.Dns,
                        accent = CinemaGold,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_open_main_servers"),
                        onClick = {
                            onDismiss()
                            onOpenMainServers()
                        }
                    )
                }
            }
        }
    }
}

private fun extractInternalHost(url: String): String {
    return runCatching {
        Uri.parse(url).host?.removePrefix("www.").orEmpty()
    }.getOrDefault("").ifBlank { "رابط بث" }
}

private fun extractInternalPathPreview(url: String): String {
    return runCatching {
        val path = Uri.parse(url).path.orEmpty().ifBlank { "/" }
        if (path.length > 48) "…" + path.takeLast(46) else path
    }.getOrDefault(url.takeLast(48))
}

@Composable
private fun InternalTabButton(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(9.dp))
            .background(
                when {
                    isFocused -> CinemaGold
                    selected -> CinemaGold.copy(alpha = 0.22f)
                    else -> Color.Transparent
                }
            )
            .border(
                width = if (isFocused) 2.dp else if (selected) 1.dp else 0.dp,
                color = when {
                    isFocused -> FocusBorderGlow
                    selected -> CinemaGold.copy(alpha = 0.8f)
                    else -> Color.Transparent
                },
                shape = RoundedCornerShape(9.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = when {
                isFocused -> CinemaBlack
                selected -> CinemaGold
                else -> TextGray
            },
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            color = when {
                isFocused -> CinemaBlack
                selected -> TextWhite
                else -> TextGray
            },
            fontSize = 12.sp,
            fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun InternalOptionRow(
    title: String,
    subtitle: String,
    badge: String,
    badgeColor: Color,
    isSelected: Boolean,
    isActiveNow: Boolean,
    isLtrSubtitle: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    isFocused -> CinemaGold.copy(alpha = 0.22f)
                    isSelected -> CinemaSurfaceVariant
                    else -> CinemaSurface
                }
            )
            .border(
                width = if (isFocused) 2.dp else if (isSelected || isActiveNow) 1.dp else 0.dp,
                color = when {
                    isFocused -> FocusBorderGlow
                    isSelected -> CinemaGold.copy(alpha = 0.85f)
                    isActiveNow -> CinemaCyan.copy(alpha = 0.65f)
                    else -> Color.Transparent
                },
                shape = RoundedCornerShape(12.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (isSelected) CinemaRed else CinemaBlack.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isActiveNow) Icons.Default.CheckCircle else Icons.Default.PlayArrow,
                contentDescription = null,
                tint = if (isSelected) Color.White else badgeColor,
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
                    text = title,
                    color = TextWhite,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected || isActiveNow) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                    style = androidx.compose.ui.text.TextStyle(textDirection = TextDirection.Content)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeColor.copy(alpha = 0.16f))
                        .border(1.dp, badgeColor.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badge,
                        color = badgeColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = TextGray,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = androidx.compose.ui.text.TextStyle(
                        textDirection = if (isLtrSubtitle) TextDirection.Ltr else TextDirection.Content
                    )
                )
            }
        }

        if (isActiveNow) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(CinemaCyan.copy(alpha = 0.18f))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "نشط",
                    color = CinemaCyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun InternalFooterAction(
    label: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isFocused) CinemaGold else accent.copy(alpha = 0.15f))
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) FocusBorderGlow else accent.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isFocused) CinemaBlack else accent,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = if (isFocused) CinemaBlack else TextWhite,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun InternalEmptyNotice(
    icon: ImageVector,
    message: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CinemaSurface)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextGray.copy(alpha = 0.7f),
            modifier = Modifier.size(26.dp)
        )
        Text(
            text = message,
            color = TextGray,
            fontSize = 12.sp,
            lineHeight = 18.sp
        )
    }
}
