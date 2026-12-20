package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TmdbItem
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite

@Composable
fun MediaRow(
    title: String,
    items: List<TmdbItem>,
    onItemClick: (TmdbItem) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = CinemaGold,
    subtitle: String? = null,
    onSeeAllClick: (() -> Unit)? = null,
    seeAllFocusRequester: FocusRequester = remember { FocusRequester() },
    cardsFocusRequester: FocusRequester = remember { FocusRequester() },
    upFromSeeAllFocusRequester: FocusRequester? = null,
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

    LaunchedEffect(pendingRestore, restoreFocusItemId, restoreSeeAll, items) {
        if (!pendingRestore) return@LaunchedEffect
        if (restoreSeeAll && onSeeAllClick != null) {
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
        // Section Header (RTL so Arabic title sits on the right and "الكل" is pinned to the far left)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp)
            ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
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
                    color = TextWhite,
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

            if (onSeeAllClick != null) {
                Spacer(modifier = Modifier.width(12.dp))
                var isAllFocused by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .focusRequester(seeAllFocusRequester)
                        .focusProperties {
                            if (upFromSeeAllFocusRequester != null) {
                                up = upFromSeeAllFocusRequester
                            }
                            down = cardsFocusRequester
                        }
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isAllFocused) CinemaGold else CinemaSurfaceVariant)
                        .border(
                            width = if (isAllFocused) 2.dp else 1.dp,
                            color = if (isAllFocused) FocusBorderGlow else CinemaGold.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .onFocusChanged { isAllFocused = it.isFocused }
                        .clickable { onSeeAllClick() }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("see_all_${title}"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "الكل",
                            color = if (isAllFocused) CinemaBlack else CinemaGold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "عرض الكل: $title",
                            tint = if (isAllFocused) CinemaBlack else CinemaGold,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Horizontal Row of Cards
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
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
                        .focusProperties {
                            if (onSeeAllClick != null) {
                                up = seeAllFocusRequester
                            }
                            if (downFromCardsFocusRequester != null) {
                                down = downFromCardsFocusRequester
                            }
                        }
                )
            }
        }
    }
}
