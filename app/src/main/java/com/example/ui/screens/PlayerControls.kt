package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.StreamServer
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaCardBorder
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaDark
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite
import kotlin.math.roundToInt

@Composable
internal fun TvRemoteSeekbar(
    progress: Float,
    onSeekLeft: () -> Unit,
    onSeekRight: () -> Unit,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .heightIn(min = 48.dp)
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
internal fun PlayerIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.1f else 1f,
        label = "player_icon_scale"
    )
    val sizeDp = if (isPrimary) 62.dp else 50.dp
    val containerColor = when {
        isFocused -> TextWhite
        isPrimary -> CinemaRed
        else -> CinemaSurfaceVariant
    }
    val contentColor = if (isFocused) CinemaBlack else TextWhite
    val borderStroke = if (isFocused) {
        BorderStroke(2.5.dp, FocusBorderGlow)
    } else {
        BorderStroke(1.dp, CinemaCardBorder)
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        border = borderStroke,
        modifier = modifier
            .scale(scale)
            .size(sizeDp)
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(if (isPrimary) 30.dp else 24.dp)
            )
        }
    }
}

@Composable
internal fun PlayerActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    isLoading: Boolean = false,
    activeAccent: Color = CinemaCyan
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1f,
        label = "player_action_scale"
    )
    val containerColor = when {
        isFocused -> TextWhite
        isActive -> activeAccent.copy(alpha = 0.22f)
        else -> CinemaSurfaceVariant.copy(alpha = 0.92f)
    }
    val contentColor = when {
        isFocused -> CinemaBlack
        isActive -> activeAccent
        else -> TextWhite
    }
    val borderColor = when {
        isFocused -> FocusBorderGlow
        isActive -> activeAccent
        else -> CinemaCardBorder
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(if (isFocused) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .scale(scale)
            .heightIn(min = 48.dp)
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = contentColor,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = text,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ServerSwitcherPanel(
    servers: List<StreamServer>,
    activeServerIndex: Int,
    onSelectServer: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(CinemaDark.copy(alpha = 0.96f))
            .border(1.dp, CinemaCardBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "تغيير السيرفر",
            style = MaterialTheme.typography.titleMedium,
            color = TextWhite,
            fontWeight = FontWeight.Bold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            servers.forEachIndexed { idx, server ->
                val active = idx == activeServerIndex
                var isFocused by remember { mutableStateOf(false) }
                Surface(
                    onClick = { onSelectServer(idx) },
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        isFocused -> TextWhite
                        active -> CinemaRed
                        else -> CinemaSurfaceVariant
                    },
                    contentColor = if (isFocused) CinemaBlack else TextWhite,
                    border = if (isFocused) BorderStroke(2.dp, FocusBorderGlow) else null,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .onFocusChanged { isFocused = it.isFocused }
                        .testTag("server_chip_${server.id}")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = server.name,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SubtitleOffsetControls(
    offsetMs: Long,
    onDecrease: () -> Unit,
    onReset: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CinemaDark.copy(alpha = 0.85f))
            .border(1.dp, CinemaCardBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        OffsetStepButton(
            icon = Icons.Filled.Remove,
            contentDescription = "تقديم الترجمة 0.5 ثانية",
            onClick = onDecrease,
            modifier = Modifier.testTag("subtitle_offset_minus_button")
        )
        Text(
            text = formatSubtitleOffsetSec(offsetMs),
            color = if (offsetMs == 0L) TextGray else CinemaGold,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        OffsetStepButton(
            icon = Icons.Filled.Add,
            contentDescription = "تأخير الترجمة 0.5 ثانية",
            onClick = onIncrease,
            modifier = Modifier.testTag("subtitle_offset_plus_button")
        )
        if (offsetMs != 0L) {
            OffsetStepButton(
                icon = Icons.Filled.RestartAlt,
                contentDescription = "إعادة ضبط توقيت الترجمة",
                onClick = onReset,
                modifier = Modifier.testTag("subtitle_offset_reset_button")
            )
        }
    }
}

@Composable
private fun OffsetStepButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isFocused) TextWhite else Color.Transparent,
        contentColor = if (isFocused) CinemaBlack else TextWhite,
        border = if (isFocused) BorderStroke(1.5.dp, FocusBorderGlow) else null,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

internal fun formatDuration(ms: Long): String {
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
