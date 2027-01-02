package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.subtitle.OnlineSubtitleTrack
import com.example.data.subtitle.SubtitleStylePrefs
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaCardBorder
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaDark
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite

@Composable
fun SubtitleOverlayView(
    text: String?,
    style: SubtitleStylePrefs,
    controlsVisible: Boolean,
    modifier: Modifier = Modifier
) {
    val visible = style.enabled && !text.isNullOrBlank()
    val bottomPadding = if (controlsVisible) 136.dp else 44.dp
    val textColor = Color(style.textColorHex)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 32.dp, end = 32.dp, bottom = bottomPadding),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 880.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = style.bgOpacity))
                    .padding(horizontal = 16.dp, vertical = 7.dp)
                    .testTag("player_subtitle_overlay"),
                contentAlignment = Alignment.Center
            ) {
                OutlinedSubtitleText(
                    text = text.orEmpty(),
                    textColor = textColor,
                    fontSizeSp = style.fontSizeSp
                )
            }
        }
    }
}

@Composable
fun OutlinedSubtitleText(
    text: String,
    textColor: Color,
    fontSizeSp: Int,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val strokeWidthPx = with(density) {
        (fontSizeSp * 0.13f).coerceIn(2.5f, 6.0f).dp.toPx()
    }
    val baseStyle = TextStyle(
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp + 9).sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        textDirection = TextDirection.ContentOrRtl
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // Black outline + soft drop shadow layer
        Text(
            text = text,
            style = baseStyle.copy(
                color = Color.Black,
                drawStyle = Stroke(
                    width = strokeWidthPx,
                    miter = 4f,
                    join = StrokeJoin.Round,
                    cap = StrokeCap.Round
                ),
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.85f),
                    offset = Offset(2f, 3f),
                    blurRadius = 5f
                )
            )
        )
        // Foreground solid text layer
        Text(
            text = text,
            style = baseStyle.copy(color = textColor)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnlineSubtitlesModal(
    tracks: List<OnlineSubtitleTrack>,
    selectedTrack: OnlineSubtitleTrack?,
    isLoading: Boolean,
    statusMessage: String?,
    style: SubtitleStylePrefs,
    onSelectTrack: (OnlineSubtitleTrack?) -> Unit,
    onRefresh: () -> Unit,
    onStyleChange: (SubtitleStylePrefs) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .widthIn(max = 460.dp)
                .heightIn(max = 430.dp)
                .padding(10.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CinemaDark.copy(alpha = 0.56f)),
            border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Subtitles,
                        contentDescription = null,
                        tint = CinemaGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "الترجمات أون لاين وتنسيق الخط",
                        color = TextWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("subtitle_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "تحديث الترجمات",
                            tint = CinemaGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("subtitle_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "إغلاق",
                            tint = TextWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Compact Transparent Live Preview Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.30f))
                        .border(1.dp, CinemaCardBorder.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(vertical = 10.dp, horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val previewColor = Color(style.textColorHex)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = style.bgOpacity))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        OutlinedSubtitleText(
                            text = if (style.enabled) "معاينة شكل الترجمة" else "الترجمة متوقفة",
                            textColor = if (style.enabled) previewColor else TextGray,
                            fontSizeSp = style.fontSizeSp.coerceIn(14, 24)
                        )
                    }
                }

                // Enable / Disable + Font Size Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SubtitleOptionChip(
                        text = if (style.enabled) "مفعّلة" else "متوقفة",
                        active = style.enabled,
                        icon = if (style.enabled) Icons.Filled.Subtitles else Icons.Filled.SubtitlesOff,
                        onClick = { onStyleChange(style.copy(enabled = !style.enabled)) },
                        modifier = Modifier.testTag("subtitle_toggle_button")
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    Text(
                        text = "الحجم: ${style.fontSizeSp}",
                        color = TextWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    SubtitleIconChip(
                        icon = Icons.Filled.Remove,
                        contentDescription = "تصغير الخط",
                        onClick = {
                            val next = (style.fontSizeSp - 2).coerceAtLeast(SubtitleStylePrefs.MIN_FONT_SIZE_SP)
                            onStyleChange(style.copy(fontSizeSp = next))
                        },
                        modifier = Modifier.testTag("subtitle_font_decrease_button")
                    )
                    SubtitleIconChip(
                        icon = Icons.Filled.Add,
                        contentDescription = "تكبير الخط",
                        onClick = {
                            val next = (style.fontSizeSp + 2).coerceAtMost(SubtitleStylePrefs.MAX_FONT_SIZE_SP)
                            onStyleChange(style.copy(fontSizeSp = next))
                        },
                        modifier = Modifier.testTag("subtitle_font_increase_button")
                    )
                }

                // Color & Background Opacity Controls
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SubtitleOptionChip(
                        text = "أبيض",
                        active = style.textColorHex == SubtitleStylePrefs.COLOR_WHITE,
                        onClick = { onStyleChange(style.copy(textColorHex = SubtitleStylePrefs.COLOR_WHITE)) },
                        swatchColor = Color.White
                    )
                    SubtitleOptionChip(
                        text = "ذهبي",
                        active = style.textColorHex == SubtitleStylePrefs.COLOR_GOLD,
                        onClick = { onStyleChange(style.copy(textColorHex = SubtitleStylePrefs.COLOR_GOLD)) },
                        swatchColor = CinemaGold
                    )
                    SubtitleOptionChip(
                        text = "سماوي",
                        active = style.textColorHex == SubtitleStylePrefs.COLOR_CYAN,
                        onClick = { onStyleChange(style.copy(textColorHex = SubtitleStylePrefs.COLOR_CYAN)) },
                        swatchColor = CinemaCyan
                    )

                    val opacityPresets = listOf(0f to "بدون خلفية", 0.4f to "شفاف", 0.65f to "قياسي", 0.85f to "داكن")
                    opacityPresets.forEach { (opacity, label) ->
                        val isMatch = kotlin.math.abs(style.bgOpacity - opacity) < 0.08f
                        SubtitleOptionChip(
                            text = label,
                            active = isMatch,
                            onClick = { onStyleChange(style.copy(bgOpacity = opacity)) }
                        )
                    }
                }

                // Sync Offset Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val offsetSec = style.offsetMs / 1000.0
                    Text(
                        text = "التوقيت: ${if (offsetSec >= 0) "+" else ""}${"%.1f".format(offsetSec)} ث",
                        color = TextWhite.copy(alpha = 0.88f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    SubtitleOptionChip(
                        text = "-0.5 ث",
                        active = false,
                        onClick = { onStyleChange(style.copy(offsetMs = style.offsetMs - 500L)) },
                        modifier = Modifier.testTag("subtitle_offset_minus_button")
                    )
                    SubtitleOptionChip(
                        text = "تصفير",
                        active = style.offsetMs == 0L,
                        onClick = { onStyleChange(style.copy(offsetMs = 0L)) },
                        modifier = Modifier.testTag("subtitle_offset_reset_button")
                    )
                    SubtitleOptionChip(
                        text = "+0.5 ث",
                        active = false,
                        onClick = { onStyleChange(style.copy(offsetMs = style.offsetMs + 500L)) },
                        modifier = Modifier.testTag("subtitle_offset_plus_button")
                    )
                }

                // Online Tracks List
                Text(
                    text = "الترجمات المتاحة أون لاين (${tracks.size})",
                    color = CinemaGold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )

                when {
                    isLoading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                color = CinemaGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "جاري البحث واختيار التوقيت الأنسب...",
                                color = TextWhite.copy(alpha = 0.85f),
                                fontSize = 12.sp
                            )
                        }
                    }

                    tracks.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black.copy(alpha = 0.30f))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = statusMessage ?: "لا توجد ترجمات متاحة لهذا العمل حالياً.",
                                color = TextGray,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 148.dp)
                        ) {
                            item(key = "subtitle_off") {
                                SubtitleTrackRow(
                                    label = "إيقاف الترجمة",
                                    badge = "بدون",
                                    isSelected = selectedTrack == null || !style.enabled,
                                    onClick = {
                                        onSelectTrack(null)
                                        onStyleChange(style.copy(enabled = false))
                                    }
                                )
                            }
                            items(tracks, key = { it.url }) { track ->
                                val isSelected = style.enabled && selectedTrack?.url == track.url
                                SubtitleTrackRow(
                                    label = track.label,
                                    badge = if (track.isArabic) "عربي" else track.language.uppercase(),
                                    isSelected = isSelected,
                                    onClick = {
                                        onStyleChange(style.copy(enabled = true))
                                        onSelectTrack(track)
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
private fun SubtitleTrackRow(
    label: String,
    badge: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    isSelected -> CinemaSurfaceVariant.copy(alpha = 0.72f)
                    isFocused -> CinemaSurfaceVariant.copy(alpha = 0.58f)
                    else -> Color.Black.copy(alpha = 0.30f)
                }
            )
            .border(
                width = 1.5.dp,
                color = when {
                    isFocused -> FocusBorderGlow
                    isSelected -> CinemaGold
                    else -> Color.White.copy(alpha = 0.10f)
                },
                shape = RoundedCornerShape(10.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.Subtitles,
            contentDescription = null,
            tint = if (isSelected) CinemaGold else TextGray,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            color = TextWhite,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(if (badge == "عربي") CinemaRed.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                text = badge,
                color = TextWhite,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SubtitleOptionChip(
    text: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    swatchColor: Color? = null
) {
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = when {
            isFocused -> CinemaGold
            active -> CinemaRed.copy(alpha = 0.85f)
            else -> Color.Black.copy(alpha = 0.36f)
        },
        contentColor = if (isFocused) CinemaBlack else TextWhite,
        border = BorderStroke(
            width = if (isFocused) 2.dp else 1.dp,
            color = if (isFocused) FocusBorderGlow else CinemaCardBorder.copy(alpha = 0.55f)
        ),
        modifier = modifier
            .height(48.dp)
            .onFocusChanged { isFocused = it.isFocused }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            if (swatchColor != null) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(swatchColor)
                        .border(1.dp, CinemaBlack, RoundedCornerShape(5.dp))
                )
            }
            Text(
                text = text,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SubtitleIconChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (isFocused) CinemaGold else Color.Black.copy(alpha = 0.36f),
        contentColor = if (isFocused) CinemaBlack else TextWhite,
        border = BorderStroke(
            width = if (isFocused) 2.dp else 1.dp,
            color = if (isFocused) FocusBorderGlow else CinemaCardBorder.copy(alpha = 0.55f)
        ),
        modifier = modifier
            .size(48.dp)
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
