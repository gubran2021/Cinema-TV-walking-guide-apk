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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryFilters
import com.example.data.model.MediaCategory
import com.example.data.model.TmdbItem
import com.example.data.repository.TmdbRepository
import com.example.ui.components.CategoryFilterBar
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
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
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    enableBackHandler: Boolean = true,
    applyStatusBarsPadding: Boolean = true
) {
    if (enableBackHandler) {
        BackHandler { onBack() }
    }

    val coroutineScope = rememberCoroutineScope()
    val gridState = state.gridState
    var isLoadingMore by remember(category) { mutableStateOf(false) }
    var loadMoreError by remember(category) { mutableStateOf<String?>(null) }
    var requestToken by remember(category) { mutableIntStateOf(0) }
    var activeLoadJob by remember(category) { mutableStateOf<Job?>(null) }
    val restoreFocusRequester = remember(state.lastFocusedItemId) { FocusRequester() }
    val firstFilterFocusRequester = remember { FocusRequester() }
    val firstCardFocusRequester = remember { FocusRequester() }
    var didRequestInitialFocus by remember(category) { mutableStateOf(false) }

    val columnCount = 6
    val rowsPerBatch = 6
    val itemsPerBatch = columnCount * rowsPerBatch // 36 items = 6 full rows of 6
    val activeFilterKey = state.filters.filterKey(category)
    val effectiveIsTv = state.filters.effectiveIsTv(category)

    fun startLoad(
        targetTotalAligned: Int,
        maxPagesToFetch: Int = 4,
        expectedFilters: CategoryFilters = state.filters,
        expectedKey: String = activeFilterKey,
        cancelExisting: Boolean = false
    ) {
        if (cancelExisting) {
            activeLoadJob?.cancel()
            activeLoadJob = null
            isLoadingMore = false
        } else if (activeLoadJob?.isActive == true) {
            return
        }
        if (!state.hasMorePages) return

        val myToken = ++requestToken
        isLoadingMore = true
        loadMoreError = null

        activeLoadJob = coroutineScope.launch {
            try {
                var pagesFetched = 0
                while (state.hasMorePages && pagesFetched < maxPagesToFetch) {
                    if (myToken != requestToken) return@launch
                    val currentAligned = (state.itemsList.size / columnCount) * columnCount
                    if (state.itemsList.isNotEmpty() && currentAligned >= targetTotalAligned) break

                    val nextPage = state.currentPage + 1
                    var result = repository.getFilteredCategoryItems(
                        category = category,
                        filters = expectedFilters,
                        page = nextPage,
                        useTvGenreFallback = state.useTvGenreFallback
                    )
                    if (myToken != requestToken) return@launch

                    // Automatic fallback for TV genres (e.g., Horror/Thriller/History) when primary ID is empty
                    if (expectedFilters.effectiveIsTv(category) && nextPage == 1 && !state.useTvGenreFallback &&
                        result.isSuccess && result.getOrDefault(emptyList()).isEmpty() &&
                        !expectedFilters.genre?.tvFallbackGenres.isNullOrBlank()
                    ) {
                        state.useTvGenreFallback = true
                        result = repository.getFilteredCategoryItems(
                            category = category,
                            filters = expectedFilters,
                            page = 1,
                            useTvGenreFallback = true
                        )
                        if (myToken != requestToken) return@launch
                    }

                    if (result.isFailure) {
                        loadMoreError = "تعذر تحميل النتائج، اضغط لإعادة المحاولة"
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
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                if (myToken == requestToken) {
                    loadMoreError = "تعذر تحميل النتائج، اضغط لإعادة المحاولة"
                }
            } finally {
                if (myToken == requestToken) {
                    state.lastLoadedFilterKey = expectedKey
                    isLoadingMore = false
                    activeLoadJob = null
                }
            }
        }
    }

    DisposableEffect(category) {
        onDispose {
            activeLoadJob?.cancel()
        }
    }

    // Load initial items or reload whenever Genre / Year / Country filters change
    LaunchedEffect(category, activeFilterKey) {
        val isFirstForThisKey = state.lastLoadedFilterKey != activeFilterKey
        if (isFirstForThisKey) {
            activeLoadJob?.cancel()
            activeLoadJob = null
            requestToken++
            loadMoreError = null
            state.useTvGenreFallback = false

            if (!state.filters.hasAnyFilter && state.lastLoadedFilterKey.isNotEmpty() && state.defaultItems.isNotEmpty()) {
                // Restoring unfiltered view -> reuse cached initial items immediately
                state.itemsList = state.defaultItems
                state.currentPage = 1
                state.hasMorePages = true
                state.lastFocusedItemId = null
                state.lastLoadedFilterKey = activeFilterKey
                gridState.scrollToItem(0)
                val aligned = (state.itemsList.size / columnCount) * columnCount
                if (aligned < itemsPerBatch) {
                    startLoad(
                        targetTotalAligned = itemsPerBatch,
                        expectedFilters = state.filters,
                        expectedKey = activeFilterKey,
                        cancelExisting = true
                    )
                }
            } else if (!state.filters.hasAnyFilter && state.lastLoadedFilterKey.isEmpty() && state.itemsList.isNotEmpty()) {
                // First open with unfiltered initial items passed from Home/Movies/TV
                state.lastLoadedFilterKey = activeFilterKey
                val aligned = (state.itemsList.size / columnCount) * columnCount
                if (state.hasMorePages && aligned < itemsPerBatch) {
                    startLoad(
                        targetTotalAligned = itemsPerBatch,
                        expectedFilters = state.filters,
                        expectedKey = activeFilterKey,
                        cancelExisting = true
                    )
                }
            } else {
                // Filters changed -> fetch filtered results from page 1
                state.itemsList = emptyList()
                state.currentPage = 0
                state.hasMorePages = true
                state.lastFocusedItemId = null
                gridState.scrollToItem(0)
                startLoad(
                    targetTotalAligned = itemsPerBatch,
                    expectedFilters = state.filters,
                    expectedKey = activeFilterKey,
                    cancelExisting = true
                )
            }
        } else {
            val currentAligned = (state.itemsList.size / columnCount) * columnCount
            if (state.itemsList.isEmpty() || (state.hasMorePages && currentAligned < itemsPerBatch && loadMoreError == null)) {
                startLoad(
                    targetTotalAligned = itemsPerBatch,
                    expectedFilters = state.filters,
                    expectedKey = activeFilterKey
                )
            }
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

    // Restore focus directly to the movie/series card the user previously entered,
    // or place focus on the first card when opening the category fresh
    LaunchedEffect(state.pendingRestore, state.lastFocusedItemId, displayedItems.isNotEmpty()) {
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
                didRequestInitialFocus = true
            }
        } else if (!didRequestInitialFocus && displayedItems.isNotEmpty() && !state.pendingRestore && targetId == null) {
            withFrameNanos {}
            withFrameNanos {}
            runCatching { firstCardFocusRequester.requestFocus() }
            didRequestInitialFocus = true
        }
    }

    val isInitialLoading = loadMoreError == null &&
        (isLoadingMore || state.lastLoadedFilterKey != activeFilterKey) &&
        state.itemsList.isEmpty()

    val activeFilterSummary = remember(state.filters, effectiveIsTv) {
        listOfNotNull(
            state.filters.mediaType?.label,
            state.filters.genre?.label,
            state.filters.year?.label,
            state.filters.country?.label,
            state.filters.language?.label,
            state.filters.network?.label,
            state.filters.sort?.labelFor(effectiveIsTv)
        ).joinToString(" • ")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaBlack)
            .then(if (applyStatusBarsPadding) Modifier.statusBarsPadding() else Modifier)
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
            if (showBackButton) {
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
            }

            Icon(
                imageVector = if (effectiveIsTv) Icons.Default.Tv else Icons.Default.Movie,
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
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (activeFilterSummary.isNotBlank()) {
                        "تصفية: $activeFilterSummary"
                    } else if (effectiveIsTv) {
                        "عرض كل المسلسلات في هذا القسم"
                    } else {
                        "عرض كل الأفلام في هذا القسم"
                    },
                    color = if (activeFilterSummary.isNotBlank()) CinemaGold else TextGray,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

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

        Spacer(modifier = Modifier.height(10.dp))

        // Filter Bar: Media Type / Genres / Year / Country / Language / Networks / Sort
        CategoryFilterBar(
            filters = state.filters,
            isTv = effectiveIsTv,
            onFiltersChanged = { newFilters ->
                state.filters = newFilters
            },
            firstFilterFocusRequester = firstFilterFocusRequester,
            downFocusRequester = if (displayedItems.isNotEmpty()) firstCardFocusRequester else null
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (isInitialLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = CinemaGold)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (state.filters.hasAnyFilter) "جاري البحث حسب الفلاتر..." else "جاري تحميل الأعمال...",
                        color = TextGray,
                        fontSize = 13.sp
                    )
                }
            }
        } else if (displayedItems.isEmpty() && loadMoreError != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = loadMoreError ?: "تعذر تحميل النتائج",
                        color = CinemaRed,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            state.hasMorePages = true
                            startLoad(
                                targetTotalAligned = itemsPerBatch,
                                expectedFilters = state.filters,
                                expectedKey = activeFilterKey,
                                cancelExisting = true
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                        modifier = Modifier.testTag("category_all_retry_button")
                    ) {
                        Text("إعادة المحاولة")
                    }
                }
            }
        } else if (displayedItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.FilterAltOff,
                        contentDescription = null,
                        tint = TextGray,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (state.filters.hasAnyFilter) {
                            "لا توجد نتائج مطابقة للفلاتر المحددة"
                        } else {
                            "لا توجد أعمال متاحة حالياً"
                        },
                        color = TextGray,
                        fontSize = 14.sp
                    )
                    if (state.filters.hasAnyFilter) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { state.filters = CategoryFilters() },
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaGold, contentColor = CinemaBlack),
                            modifier = Modifier.testTag("category_empty_clear_filters")
                        ) {
                            Text("مسح الفلاتر", fontWeight = FontWeight.Bold)
                        }
                    }
                }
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
                    itemsIndexed(displayedItems, key = { _, item -> item.id }) { index, item ->
                        FocusableCard(
                            item = item,
                            onClick = {
                                state.lastFocusedItemId = item.id
                                onItemClick(item)
                            },
                            modifier = Modifier
                                .then(
                                    if (index == 0) Modifier.focusRequester(firstCardFocusRequester)
                                    else Modifier
                                )
                                .then(
                                    if (state.lastFocusedItemId == item.id) {
                                        Modifier.focusRequester(restoreFocusRequester)
                                    } else {
                                        Modifier
                                    }
                                )
                                .then(
                                    if (index < activeCols) {
                                        Modifier.focusProperties { up = firstFilterFocusRequester }
                                    } else {
                                        Modifier
                                    }
                                ),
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
                                            val currentAligned = (state.itemsList.size / columnCount) * columnCount
                                            startLoad(
                                                targetTotalAligned = currentAligned + itemsPerBatch,
                                                expectedFilters = state.filters,
                                                expectedKey = activeFilterKey
                                            )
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
                                            text = if (effectiveIsTv) "عرض المزيد من المسلسلات" else "عرض المزيد من الأفلام",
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
