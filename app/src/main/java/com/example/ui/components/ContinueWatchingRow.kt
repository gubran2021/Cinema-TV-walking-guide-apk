package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.storage.HistoryItem
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaDark
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.NetflixRed
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite

@Composable
fun ContinueWatchingRow(
    items: List<HistoryItem>,
    onItemClick: (HistoryItem) -> Unit,
    onRemoveClick: (HistoryItem) -> Unit,
    modifier: Modifier = Modifier,
    cardsFocusRequester: FocusRequester = remember { FocusRequester() },
    downFocusRequester: FocusRequester? = null,
    listState: LazyListState = rememberLazyListState(),
    restoreFocusItemId: Int? = null,
    pendingRestore: Boolean = false,
    onFocusRestored: () -> Unit = {}
) {
    if (items.isEmpty()) return

    val anchorCardIndex = listState.firstVisibleItemIndex.coerceIn(0, items.lastIndex)
    val restoreCardRequester = remember(restoreFocusItemId) { FocusRequester() }

    LaunchedEffect(pendingRestore, restoreFocusItemId, items) {
        if (!pendingRestore || restoreFocusItemId == null) return@LaunchedEffect
        val targetIdx = items.indexOfFirst { it.id == restoreFocusItemId }
        if (targetIdx >= 0) {
            val isVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == targetIdx }
            if (!isVisible) {
                listState.scrollToItem(targetIdx)
            }
            withFrameNanos {}
            withFrameNanos {}
            runCatching { restoreCardRequester.requestFocus() }
            onFocusRestored()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 10.dp)
            .testTag("continue_watching_row")
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayCircle,
                    contentDescription = null,
                    tint = NetflixRed,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "متابعة المشاهدة",
                    color = TextWhite,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "أكمل من حيث توقفت",
                    color = TextGray,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val openSideMenu = LocalOpenSideMenu.current
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val rightEdgeRequester = remember { FocusRequester() }
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(items, key = { index, it -> "cw_${it.id}_${it.season}_${it.episode}_$index" }) { index, item ->
                ContinueWatchingCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    onRemoveClick = { onRemoveClick(item) },
                    modifier = Modifier.safeDpadVerticalFocus(down = downFocusRequester),
                    cardModifier = Modifier
                        .then(
                            if ((isRtl && index == 0) || (!isRtl && index == items.lastIndex)) {
                                Modifier
                                    .focusRequester(rightEdgeRequester)
                                    .openSideMenuOnRightEdge(openSideMenu, rightEdgeRequester)
                            } else {
                                Modifier
                            }
                        )
                        .then(
                            if (index == anchorCardIndex) Modifier.focusRequester(cardsFocusRequester) else Modifier
                        )
                        .then(
                            if (restoreFocusItemId != null && item.id == restoreFocusItemId) {
                                Modifier.focusRequester(restoreCardRequester)
                            } else {
                                Modifier
                            }
                        )
                )
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: HistoryItem,
    onClick: () -> Unit,
    onRemoveClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardModifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(targetValue = if (isFocused) 1.06f else 1f, label = "cw_scale")
    val progress = item.progressFraction

    Column(
        modifier = modifier
            .width(248.dp)
            .scale(scale)
    ) {
        Box(
            modifier = cardModifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(CinemaSurface)
                .border(
                    width = if (isFocused) 2.5.dp else 1.dp,
                    color = if (isFocused) FocusBorderGlow else Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(10.dp)
                )
                .onFocusChanged {
                    if (it.isFocused && !isFocused) {
                        NavigationSoundPlayer.playMove(fromFocusChange = true)
                    }
                    isFocused = it.isFocused
                }
                .clickable {
                    NavigationSoundPlayer.playClick(fromUiClick = true)
                    onClick()
                }
                .testTag("continue_watching_card_${item.id}")
        ) {
            if (!item.fullImageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.fullImageUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Bottom gradient scrim for readability
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.25f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.88f)
                            )
                        )
                    )
            )

            // Centered Netflix-style Play circle
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(if (isFocused) NetflixRed.copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.62f))
                    .border(
                        width = 1.5.dp,
                        color = if (isFocused) Color.White else Color.White.copy(alpha = 0.75f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "متابعة ${item.title}",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

            // Top-start badge (Episode or remaining time)
            val badgeText = when {
                item.isTv && item.remainingMinutes > 0 -> "م${item.season} • ح${item.episode} • متبقي ${item.remainingMinutes} د"
                item.isTv -> "م${item.season} • ح${item.episode}"
                item.remainingMinutes > 0 -> "متبقي ${item.remainingMinutes} د"
                item.positionMs >= 3_000L -> "متابعة من ${formatCwTime(item.positionMs)}"
                else -> "متابعة"
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(CinemaDark.copy(alpha = 0.85f))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = badgeText,
                    color = TextWhite,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            // Top-end dismiss button (48dp touch target)
            IconButton(
                onClick = onRemoveClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .testTag("remove_cw_${item.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(CinemaBlack.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إزالة ${item.title} من متابعة المشاهدة",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // Bottom Title + Netflix Red Progress Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
            ) {
                Text(
                    text = item.title,
                    color = TextWhite,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )

                // Netflix-style red progress bar track
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    val displayedFraction = when {
                        progress > 0f -> progress.coerceAtLeast(0.05f)
                        item.positionMs >= 3_000L -> 0.12f
                        else -> 0.04f
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(displayedFraction)
                            .height(4.dp)
                            .background(NetflixRed)
                    )
                }
            }
        }
    }
}

private fun formatCwTime(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }
}
