package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TmdbItem
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite

@Composable
fun MediaRow(
    title: String,
    items: List<TmdbItem>,
    onItemClick: (TmdbItem) -> Unit,
    modifier: Modifier = Modifier,
    titleColor: Color = TextWhite,
    icon: ImageVector? = null,
    iconTint: Color = CinemaGold,
    subtitle: String? = null,
    onSeeAllClick: (() -> Unit)? = null,
    seeAllFocusRequester: FocusRequester = remember { FocusRequester() },
    cardsFocusRequester: FocusRequester = remember { FocusRequester() },
    upFromCardsFocusRequester: FocusRequester? = null,
    downFromCardsFocusRequester: FocusRequester? = null,
    listState: LazyListState = rememberLazyListState(),
    restoreFocusItemId: Int? = null,
    restoreSeeAll: Boolean = false,
    pendingRestore: Boolean = false,
    onFocusRestored: () -> Unit = {}
) {
    if (items.isEmpty()) return

    val anchorCardIndex = listState.firstVisibleItemIndex.coerceIn(0, items.lastIndex)
    val restoreCardRequester = remember(restoreFocusItemId) { FocusRequester() }
    val rightEdgeRequester = remember { FocusRequester() }
    val openSideMenu = LocalOpenSideMenu.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    LaunchedEffect(pendingRestore, restoreFocusItemId, restoreSeeAll, items) {
        if (!pendingRestore) return@LaunchedEffect
        if (restoreSeeAll && onSeeAllClick != null) {
            val endIndex = items.size
            val isVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == endIndex }
            if (!isVisible) {
                listState.scrollToItem(endIndex)
            }
            withFrameNanos {}
            withFrameNanos {}
            runCatching { seeAllFocusRequester.requestFocus() }
            onFocusRestored()
        } else if (restoreFocusItemId != null) {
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
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
    ) {
        // Section Header (RTL title without header "الكل" button — replaced by end arrow card)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }

                Text(
                    text = title,
                    color = titleColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (subtitle != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = subtitle,
                        color = TextGray,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Horizontal Row of Cards + trailing "See All" arrow card
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(items, key = { index, item -> "${item.id}_$index" }) { index, item ->
                FocusableCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    modifier = Modifier
                        .then(
                            if (index == anchorCardIndex) Modifier.focusRequester(cardsFocusRequester)
                            else Modifier
                        )
                        .then(
                            if (restoreFocusItemId != null && item.id == restoreFocusItemId) {
                                Modifier.focusRequester(restoreCardRequester)
                            } else {
                                Modifier
                            }
                        )
                        .then(
                            if ((isRtl && index == 0) || (!isRtl && onSeeAllClick == null && index == items.lastIndex)) {
                                Modifier
                                    .focusRequester(rightEdgeRequester)
                                    .openSideMenuOnRightEdge(openSideMenu, rightEdgeRequester)
                            } else {
                                Modifier
                            }
                        )
                        .safeDpadVerticalFocus(
                            up = upFromCardsFocusRequester,
                            down = downFromCardsFocusRequester
                        )
                )
            }

            if (onSeeAllClick != null) {
                item(key = "see_all_card_$title") {
                    SeeAllArrowCard(
                        title = title,
                        onClick = onSeeAllClick,
                        modifier = Modifier
                            .focusRequester(seeAllFocusRequester)
                            .then(
                                if (!isRtl) {
                                    Modifier
                                        .focusRequester(rightEdgeRequester)
                                        .openSideMenuOnRightEdge(openSideMenu, rightEdgeRequester)
                                } else {
                                    Modifier
                                }
                            )
                            .safeDpadVerticalFocus(
                                up = upFromCardsFocusRequester,
                                down = downFromCardsFocusRequester
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun SeeAllArrowCard(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Int = 145,
    height: Int = 220
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.08f else 1.0f,
        label = "see_all_card_scale"
    )

    val bgBrush = if (isFocused) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF3E4554),
                Color(0xFF28555C),
                Color(0xFF1A5E5A)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF242B38),
                Color(0xFF1A3A40),
                Color(0xFF144042)
            )
        )
    }

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Card(
        modifier = modifier
            .width(width.dp)
            .height(height.dp)
            .scale(scale)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val endKey = if (isRtl) Key.DirectionLeft else Key.DirectionRight
                when (keyEvent.key) {
                    // Stop focus on "الكل" instead of escaping upward to "إعداد السيرفرات"
                    endKey, Key.DirectionUp -> true
                    else -> false
                }
            }
            .onFocusChanged {
                if (it.isFocused && !isFocused) {
                    NavigationSoundPlayer.playMove(fromFocusChange = true)
                }
                isFocused = it.isFocused
            }
            .clickable(onClick = onClick)
            .testTag("see_all_$title"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(
            width = if (isFocused) 3.dp else 1.dp,
            color = if (isFocused) Color.White else Color.White.copy(alpha = 0.22f)
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isFocused) 12.dp else 2.dp
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Translucent circular badge with reversed left-pointing chevron
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(
                            Color.White.copy(alpha = if (isFocused) 0.26f else 0.14f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "عرض الكل: $title",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "الكل",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
            }
        }
    }
}
