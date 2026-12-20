package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MediaCategory
import com.example.data.model.TmdbItem
import com.example.data.repository.TmdbRepository
import com.example.ui.components.FocusableCard
import com.example.ui.state.CategoryAllState
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaDark
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite
import kotlinx.coroutines.launch

@Composable
fun CategoryAllScreen(
    category: MediaCategory,
    title: String,
    initialItems: List<TmdbItem>,
    repository: TmdbRepository,
    onItemClick: (TmdbItem) -> Unit,
    onBack: () -> Unit,
    state: CategoryAllState = remember(category, initialItems) { CategoryAllState(initialItems) },
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val coroutineScope = rememberCoroutineScope()
    val gridState = state.gridState
    var isLoadingMore by remember(category) { mutableStateOf(false) }
    var loadMoreError by remember(category) { mutableStateOf<String?>(null) }
    val restoreFocusRequester = remember(state.lastFocusedItemId) { FocusRequester() }

    val columnCount = 6
    val rowsPerBatch = 6
    val itemsPerBatch = columnCount * rowsPerBatch // 36 items = 6 full rows of 6

    suspend fun loadPagesUntil(targetTotalAligned: Int, maxPagesToFetch: Int = 4) {
        if (isLoadingMore || !state.hasMorePages) return
        isLoadingMore = true
        loadMoreError = null
        try {
            var pagesFetched = 0
            while (state.hasMorePages && pagesFetched < maxPagesToFetch) {
                val currentAligned = (state.itemsList.size / columnCount) * columnCount
                if (state.itemsList.isNotEmpty() && currentAligned >= targetTotalAligned) break
                val nextPage = state.currentPage + 1
                val result = repository.getCategoryItems(category, nextPage)
                if (result.isFailure) {
                    loadMoreError = "تعذر تحميل المزيد، اضغط لإعادة المحاولة"
                    break
                }
                val fetched = result.getOrDefault(emptyList())
                if (fetched.isEmpty()) {
                    state.hasMorePages = false
                    break
                }
                val prevSize = state.itemsList.size
                state.itemsList = (state.itemsList + fetched).distinctBy { it.id }
                state.currentPage = nextPage
                pagesFetched++
                if (state.itemsList.size == prevSize && pagesFetched >= 2) break
            }
        } finally {
            isLoadingMore = false
        }
    }

    // Preload enough pages to immediately display 6 full rows (36 items)
    LaunchedEffect(category) {
        val currentAligned = (state.itemsList.size / columnCount) * columnCount
        if (state.itemsList.isEmpty() || (state.hasMorePages && currentAligned < itemsPerBatch)) {
            loadPagesUntil(targetTotalAligned = itemsPerBatch)
        }
    }

    // Keep full rows of 6 before the "عرض المزيد" button while more pages are available
    val displayedItems by remember(state.itemsList, state.hasMorePages) {
        derivedStateOf {
            if (state.hasMorePages && state.itemsList.size >= columnCount) {
                val alignedCount = (state.itemsList.size / columnCount) * columnCount
                state.itemsList.take(alignedCount)
            } else {
                state.itemsList
            }
        }
    }

    // Restore focus directly to the movie/series card the user previously entered
    LaunchedEffect(state.pendingRestore, state.lastFocusedItemId, displayedItems) {
        val targetId = state.lastFocusedItemId
        if (state.pendingRestore && targetId != null) {
            val targetIdx = displayedItems.indexOfFirst { it.id == targetId }
            if (targetIdx >= 0) {
                val isVisible = gridState.layoutInfo.visibleItemsInfo.any { it.index == targetIdx }
                if (!isVisible) {
                    gridState.scrollToItem(targetIdx)
                }
                withFrameNanos {}
                withFrameNanos {}
                runCatching { restoreFocusRequester.requestFocus() }
                state.pendingRestore = false
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaBlack)
            .statusBarsPadding()
            .padding(horizontal = 24.dp)
            .testTag("category_all_screen")
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        // Header Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(CinemaDark)
                .border(1.dp, CinemaSurfaceVariant, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            var isBackFocused by remember { mutableStateOf(false) }
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .onFocusChanged { isBackFocused = it.isFocused }
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isBackFocused) CinemaGold else CinemaSurface)
                    .border(
                        width = if (isBackFocused) 2.dp else 0.dp,
                        color = if (isBackFocused) FocusBorderGlow else Color.Transparent,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .testTag("category_all_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "رجوع",
                    tint = if (isBackFocused) CinemaBlack else TextWhite
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Icon(
                imageVector = if (category.isTv) Icons.Default.Tv else Icons.Default.Movie,
                contentDescription = null,
                tint = CinemaGold,
                modifier = Modifier.size(22.dp)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = TextWhite,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = if (category.isTv) "عرض كل المسلسلات في هذا القسم" else "عرض كل الأفلام في هذا القسم",
                    color = TextGray,
                    fontSize = 12.sp
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(CinemaSurfaceVariant)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "${displayedItems.size} عمل",
                    color = CinemaGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (state.itemsList.isEmpty() && isLoadingMore) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = CinemaGold)
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val activeCols = if (maxWidth >= 560.dp) columnCount else 3
                val spacingDp = if (maxWidth >= 720.dp) 14.dp else 10.dp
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
                            onClick = {
                                state.lastFocusedItemId = item.id
                                onItemClick(item)
                            },
                            modifier = if (state.lastFocusedItemId == item.id) {
                                Modifier.focusRequester(restoreFocusRequester)
                            } else {
                                Modifier
                            },
                            width = cardWidthInt,
                            height = cardHeightInt
                        )
                    }

                    if (state.hasMorePages) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (loadMoreError != null && !isLoadingMore) {
                                    Text(
                                        text = loadMoreError ?: "",
                                        color = CinemaRed,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                                if (isLoadingMore) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = CinemaGold,
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.5.dp
                                        )
                                        Text(
                                            text = "جاري تحميل المزيد...",
                                            color = TextGray,
                                            fontSize = 12.sp
                                        )
                                    }
                                } else {
                                    var isLoadMoreFocused by remember { mutableStateOf(false) }
                                    Button(
                                        onClick = {
                                            coroutineScope.launch {
                                                val currentAligned = (state.itemsList.size / columnCount) * columnCount
                                                loadPagesUntil(targetTotalAligned = currentAligned + itemsPerBatch)
                                            }
                                        },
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
                                            .testTag("category_all_load_more")
                                    ) {
                                        Text(
                                            text = if (category.isTv) "عرض المزيد من المسلسلات" else "عرض المزيد من الأفلام",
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
