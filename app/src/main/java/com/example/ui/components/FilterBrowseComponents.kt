package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TmdbItem
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite

const val BROWSE_COLUMN_COUNT = 6
const val BROWSE_ROWS_PER_BATCH = 6
const val BROWSE_ITEMS_PER_BATCH = BROWSE_COLUMN_COUNT * BROWSE_ROWS_PER_BATCH

@Composable
fun MediaTypeFilterToggle(
    selectedIsTv: Boolean,
    onSelect: (isTv: Boolean) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CinemaSurface)
            .border(1.dp, CinemaSurfaceVariant, RoundedCornerShape(12.dp))
            .padding(4.dp)
    ) {
        TypeToggleItem(
            label = "أفلام",
            icon = Icons.Default.Movie,
            isSelected = !selectedIsTv,
            onClick = { if (selectedIsTv) onSelect(false) },
            testTag = "${testTagPrefix}_movies"
        )
        TypeToggleItem(
            label = "مسلسلات",
            icon = Icons.Default.Tv,
            isSelected = selectedIsTv,
            onClick = { if (!selectedIsTv) onSelect(true) },
            testTag = "${testTagPrefix}_tv"
        )
    }
}

@Composable
private fun TypeToggleItem(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    var isFocused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(9.dp))
            .background(
                when {
                    isSelected -> CinemaRed
                    isFocused -> CinemaSurfaceVariant
                    else -> Color.Transparent
                }
            )
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = when {
                    isFocused -> FocusBorderGlow
                    isSelected -> CinemaGold
                    else -> Color.Transparent
                },
                shape = RoundedCornerShape(9.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected || isFocused) TextWhite else TextGray,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                color = if (isSelected || isFocused) TextWhite else TextGray,
                fontSize = 12.sp,
                fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun FilterOptionChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    isSelected -> CinemaRed
                    isFocused -> CinemaSurfaceVariant
                    else -> CinemaSurface
                }
            )
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = when {
                    isFocused -> FocusBorderGlow
                    isSelected -> CinemaGold
                    else -> CinemaSurfaceVariant
                },
                shape = RoundedCornerShape(10.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isSelected || isFocused) TextWhite else TextGray,
            fontSize = 13.sp,
            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun FilterResultsGrid(
    itemsList: List<TmdbItem>,
    displayedItems: List<TmdbItem>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    hasMorePages: Boolean,
    isTv: Boolean,
    errorMessage: String?,
    emptyTitle: String,
    emptySubtitle: String,
    emptyIcon: ImageVector,
    gridState: LazyGridState,
    lastFocusedItemId: Int?,
    pendingRestore: Boolean,
    onFocusRestored: () -> Unit,
    onItemClick: (TmdbItem) -> Unit,
    onLoadMoreClick: () -> Unit,
    onRetryClick: () -> Unit,
    loadMoreTestTag: String,
    modifier: Modifier = Modifier
) {
    val restoreFocusRequester = remember(lastFocusedItemId) { FocusRequester() }

    LaunchedEffect(pendingRestore, lastFocusedItemId, displayedItems) {
        if (pendingRestore && lastFocusedItemId != null) {
            val targetIdx = displayedItems.indexOfFirst { it.id == lastFocusedItemId }
            if (targetIdx >= 0) {
                val isVisible = gridState.layoutInfo.visibleItemsInfo.any { it.index == targetIdx }
                if (!isVisible) {
                    gridState.scrollToItem(targetIdx)
                }
                withFrameNanos {}
                withFrameNanos {}
                runCatching { restoreFocusRequester.requestFocus() }
                onFocusRestored()
            }
        }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val layoutInfo = gridState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisible >= totalItems - BROWSE_COLUMN_COUNT
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore && !isLoading && !isLoadingMore && hasMorePages && itemsList.size < BROWSE_ITEMS_PER_BATCH * 5) {
            onLoadMoreClick()
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        when {
            isLoading && itemsList.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = CinemaGold)
                }
            }

            errorMessage != null && itemsList.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = errorMessage,
                            color = CinemaRed,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onRetryClick,
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                        ) {
                            Text("إعادة المحاولة", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            !isLoading && itemsList.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = emptyIcon,
                            contentDescription = null,
                            tint = TextGray,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = emptyTitle,
                            color = TextWhite,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = emptySubtitle,
                            color = TextGray,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            else -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val activeCols = if (maxWidth >= 720.dp) BROWSE_COLUMN_COUNT else 3
                    val spacingDp = 14.dp
                    val totalSpacing = spacingDp * (activeCols - 1)
                    val cardWidthDp = ((maxWidth - totalSpacing) / activeCols).coerceAtLeast(80.dp)
                    val cardWidthInt = cardWidthDp.value.toInt()
                    val cardHeightInt = (cardWidthDp.value * 1.5f).toInt()

                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(activeCols),
                        horizontalArrangement = Arrangement.spacedBy(spacingDp),
                        verticalArrangement = Arrangement.spacedBy(spacingDp),
                        contentPadding = PaddingValues(bottom = 36.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(displayedItems, key = { it.id }) { item ->
                            FocusableCard(
                                item = item,
                                onClick = { onItemClick(item) },
                                modifier = if (lastFocusedItemId == item.id) {
                                    Modifier.focusRequester(restoreFocusRequester)
                                } else {
                                    Modifier
                                },
                                width = cardWidthInt,
                                height = cardHeightInt
                            )
                        }

                        if (hasMorePages) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isLoadingMore) {
                                        CircularProgressIndicator(
                                            color = CinemaGold,
                                            modifier = Modifier.size(28.dp),
                                            strokeWidth = 2.5.dp
                                        )
                                    } else {
                                        var isLoadMoreFocused by remember { mutableStateOf(false) }
                                        Button(
                                            onClick = onLoadMoreClick,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isLoadMoreFocused) CinemaGold else CinemaRed,
                                                contentColor = if (isLoadMoreFocused) CinemaBlack else Color.White
                                            ),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .onFocusChanged { isLoadMoreFocused = it.isFocused }
                                                .border(
                                                    width = if (isLoadMoreFocused) 2.dp else 0.dp,
                                                    color = if (isLoadMoreFocused) FocusBorderGlow else Color.Transparent,
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                                .testTag(loadMoreTestTag)
                                        ) {
                                            Text(
                                                text = if (isTv) "عرض المزيد من المسلسلات" else "عرض المزيد من الأفلام",
                                                fontSize = 13.sp,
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
}
