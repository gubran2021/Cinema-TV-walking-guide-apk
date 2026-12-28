package com.example.ui.components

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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.data.subtitles.RemoteSubtitleTrack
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

@Composable
fun SubtitlePickerModal(
    tracks: List<RemoteSubtitleTrack>,
    selectedTrack: RemoteSubtitleTrack?,
    subtitlesEnabled: Boolean,
    isLoadingTracks: Boolean,
    isAiPickingBest: Boolean = false,
    onAiPickBestSubtitle: (() -> Unit)? = null,
    onSelectTrack: (RemoteSubtitleTrack) -> Unit,
    onDisableSubtitles: () -> Unit,
    onDismiss: () -> Unit
) {
    val initialFocusRequester = remember { FocusRequester() }

    LaunchedEffect(tracks, isLoadingTracks) {
        if (!isLoadingTracks) {
            runCatching { initialFocusRequester.requestFocus() }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CinemaDark),
            border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Subtitles,
                        contentDescription = null,
                        tint = CinemaGold,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "اختر الترجمة التي تريدها",
                        color = TextWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = TextGray
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (isLoadingTracks) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = CinemaGold)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "جاري جلب ملفات الترجمة المتاحة أونلاين...",
                                color = TextGray,
                                fontSize = 13.sp
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                    ) {
                        if (onAiPickBestSubtitle != null) {
                            item(key = "ai_pick_best") {
                                var isAiBtnFocused by remember { mutableStateOf(false) }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isAiBtnFocused -> CinemaGold
                                                isAiPickingBest -> CinemaCyan.copy(alpha = 0.25f)
                                                else -> CinemaCyan.copy(alpha = 0.16f)
                                            }
                                        )
                                        .border(
                                            width = if (isAiBtnFocused) 2.dp else 1.5.dp,
                                            color = if (isAiBtnFocused) FocusBorderGlow else CinemaCyan,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .onFocusChanged { isAiBtnFocused = it.isFocused }
                                        .clickable(enabled = !isAiPickingBest) {
                                            onAiPickBestSubtitle()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 12.dp)
                                        .testTag("btn_ai_pick_best_subtitle"),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (isAiPickingBest) {
                                            CircularProgressIndicator(
                                                color = if (isAiBtnFocused) CinemaBlack else CinemaCyan,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = "اختيار أقرب ترجمة بالذكاء الاصطناعي",
                                                tint = if (isAiBtnFocused) CinemaBlack else CinemaCyan,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isAiPickingBest) {
                                                    "جاري اختيار أقرب ترجمة بالذكاء الاصطناعي..."
                                                } else {
                                                    "اختيار AI لأقرب ترجمة تطابق الفيلم"
                                                },
                                                color = if (isAiBtnFocused) CinemaBlack else CinemaCyan,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "تحليل المدة والإصدار والحوار لاختيار أدق ملف تلقائياً",
                                                color = if (isAiBtnFocused) CinemaBlack.copy(alpha = 0.8f) else TextGray,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Disable subtitles option
                        item(key = "disable_subtitles") {
                            var isOffFocused by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (tracks.isEmpty() || !subtitlesEnabled) {
                                            Modifier.focusRequester(initialFocusRequester)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            !subtitlesEnabled -> CinemaSurfaceVariant
                                            isOffFocused -> CinemaSurface
                                            else -> CinemaSurface.copy(alpha = 0.6f)
                                        }
                                    )
                                    .border(
                                        width = 1.5.dp,
                                        color = when {
                                            isOffFocused -> FocusBorderGlow
                                            !subtitlesEnabled -> CinemaRed
                                            else -> Color.Transparent
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .onFocusChanged { isOffFocused = it.isFocused }
                                    .clickable {
                                        onDisableSubtitles()
                                        onDismiss()
                                    }
                                    .padding(12.dp)
                                    .testTag("subtitle_item_off")
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.SubtitlesOff,
                                        contentDescription = null,
                                        tint = CinemaRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "إيقاف الترجمة",
                                        color = TextWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }

                        if (tracks.isEmpty()) {
                            item(key = "empty_tracks") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "لم يتم العثور على ملفات ترجمة إضافية لهذا العمل",
                                        color = TextGray,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(tracks, key = { idx, t -> "${idx}_${t.id}_${t.url}" }) { index, track ->
                                val isSelected = subtitlesEnabled && (
                                    selectedTrack?.id == track.id && selectedTrack.url == track.url ||
                                        (selectedTrack == null && index == 0)
                                    )
                                var isFocused by remember { mutableStateOf(false) }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (isSelected || (subtitlesEnabled && selectedTrack == null && index == 0)) {
                                                Modifier.focusRequester(initialFocusRequester)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isSelected -> CinemaSurfaceVariant
                                                isFocused -> CinemaSurface
                                                else -> CinemaSurface.copy(alpha = 0.6f)
                                            }
                                        )
                                        .border(
                                            width = 1.5.dp,
                                            color = when {
                                                isFocused -> FocusBorderGlow
                                                isSelected -> CinemaGold
                                                else -> Color.Transparent
                                            },
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .onFocusChanged { isFocused = it.isFocused }
                                        .clickable {
                                            onSelectTrack(track)
                                            onDismiss()
                                        }
                                        .padding(12.dp)
                                        .testTag("subtitle_item_$index")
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
                                                        isSelected -> CinemaRed
                                                        track.isEmbeddedStream -> CinemaGold.copy(alpha = 0.25f)
                                                        track.requiresAiTranslation -> CinemaCyan.copy(alpha = 0.2f)
                                                        else -> CinemaSurfaceVariant
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    isSelected -> Icons.Default.CheckCircle
                                                    track.requiresAiTranslation -> Icons.Default.AutoAwesome
                                                    else -> Icons.Default.Subtitles
                                                },
                                                contentDescription = null,
                                                tint = when {
                                                    isSelected -> Color.White
                                                    track.isEmbeddedStream -> CinemaGold
                                                    track.requiresAiTranslation -> CinemaCyan
                                                    else -> CinemaGold
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = track.fileName.ifBlank { "ترجمة #${index + 1}" },
                                                    color = TextWhite,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (track.isAiBestMatch) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(CinemaCyan.copy(alpha = 0.22f))
                                                            .border(0.8.dp, CinemaCyan, RoundedCornerShape(4.dp))
                                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                                    ) {
                                                        Text(
                                                            text = "الأقرب AI",
                                                            color = CinemaCyan,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = buildString {
                                                    if (!track.aiMatchReason.isNullOrBlank()) {
                                                        append(track.aiMatchReason)
                                                    } else {
                                                        append(track.sourceName.ifBlank { track.lang.uppercase() })
                                                    }
                                                    if (track.downloadsCount > 0) {
                                                        append(" • ")
                                                        append(
                                                            if (track.downloadsCount >= 1000) {
                                                                "${track.downloadsCount / 1000}K تحميل"
                                                            } else {
                                                                "${track.downloadsCount} تحميل"
                                                            }
                                                        )
                                                    }
                                                    if (track.fps > 0.0) {
                                                        append(" • ${String.format(java.util.Locale.US, "%.2f", track.fps)}fps")
                                                    } else if (!track.encoding.isNullOrBlank()) {
                                                        append(" • ${track.encoding}")
                                                    }
                                                },
                                                color = when {
                                                    track.isAiBestMatch -> CinemaCyan
                                                    track.isEmbeddedStream -> CinemaGold
                                                    track.requiresAiTranslation -> CinemaCyan
                                                    else -> CinemaGold
                                                },
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        if (isSelected) {
                                            Text(
                                                text = "نشطة",
                                                color = CinemaGold,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(start = 8.dp)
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
}
