package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BrowseGenre
import com.example.data.model.CURATED_BROWSE_GENRES
import com.example.data.model.TmdbItem
import com.example.data.repository.TmdbRepository
import com.example.ui.components.FocusableCard
import com.example.ui.state.GenresScreenState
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
fun GenresScreen(
    repository: TmdbRepository,
    onItemClick: (TmdbItem) -> Unit,
    onBack: () -> Unit,
    state: GenresScreenState,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val coroutineScope = rememberCoroutineScope()
    val gridState = state.gridState
    val genres = CURATED_BROWSE_GENRES
    val selectedGenre = remember(state.selectedGenreId) {
        genres.firstOrNull { it.movieGenreId == state.selectedGenreId } ?: genres.first()
    }
    val filterKey = "${if (state.selectedIsTv) "tv" else "movie"}_${selectedGenre.movieGenreId}"

    var isLoadingMore by remember { mutableStateOf(false) }
    var loadMoreError by remember { mutableStateOf<String?>(null) }
    val restoreFocusRequester = remember(state.lastFocusedItemId) { FocusRequester() }

    val columnCount = 6
    val rowsPerBatch = 6
    val itemsPerBatch = columnCount * rowsPerBatch // 36 items = 6 full rows of 6

    suspend fun fetchPageForCurrentSelection(page: Int): Result<List<TmdbItem>> {
        return if (state.selectedIsTv) {
            if (state.useTvFallback && !selectedGenre.tvFallbackGenres.isNullOrBlank()) {
                repository.discoverTv(page = page, genresQuery = selectedGenre.tvFallbackGenres)
            } else {
                val res = repository.discoverTv(page = page, genreId = selectedGenre.tvGenreId)
                if (page == 1 && res.isSuccess && res.getOrDefault(emptyList()).isEmpty() && !selectedGenre.tvFallbackGenres.isNullOrBlank()) {
                    state.useTvFallback = true
                    repository.discoverTv(page = 1, genresQuery = selectedGenre.tvFallbackGenres)
                } else {
                    res
                }
            }
        } else {
            repository.discoverMovies(page = page, genreId = selectedGenre.movieGenreId)
        }
    }

    suspend fun loadPagesUntil(targetTotalAligned: Int, maxPagesToFetch: Int = 4, expectedKey: String = filterKey) {
        if (isLoadingMore || !state.hasMorePages) return
        isLoadingMore = true
        loadMoreError = null
        try {
            var pagesFetched = 0
            while (state.hasMorePages && pagesFetched < maxPagesToFetch) {
                val currentKey = "${if (state.selectedIsTv) "tv" else "movie"}_${state.selectedGenreId}"
                if (currentKey != expectedKey) break
                val currentAligned = (state.itemsList.size / columnCount) * columnCount
                if (state.itemsList.isNotEmpty() && currentAligned >= targetTotalAligned) break

                val nextPage = state.currentPage + 1
                val result = fetchPageForCurrentSelection(nextPage)
                val postKey = "${if (state.selectedIsTv) "tv" else "movie"}_${state.selectedGenreId}"
                if (postKey != expectedKey) break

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
            if ("${if (state.selectedIsTv) "tv" else "movie"}_${state.selectedGenreId}" == expectedKey) {
                state.lastLoadedKey = expectedKey
            }
        } finally {
            isLoadingMore = false
        }
    }

    // Load initial 6 full rows whenever genre or Movie/TV toggle changes
    LaunchedEffect(filterKey) {
        val idx = genres.indexOfFirst { it.movieGenreId == selectedGenre.movieGenreId }
        if (idx >= 0) {
            state.genresRowState.scrollToItem(idx)
        }
        if (state.lastLoadedKey != filterKey) {
            state.useTvFallback = false
            state.itemsList = emptyList()
            state.currentPage = 0
            state.hasMorePages = true
            state.lastFocusedItemId = null
            loadMoreError = null
            gridState.scrollToItem(0)
            loadPagesUntil(targetTotalAligned = itemsPerBatch, expectedKey = filterKey)
        } else if (state.itemsList.isEmpty() && state.hasMorePages) {
            loadPagesUntil(targetTotalAligned = itemsPerBatch, expectedKey = filterKey)
        }
    }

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

    // Restore focus directly to the card the user previously clicked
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

    val isInitialLoading = (isLoadingMore || state.lastLoadedKey != filterKey) && state.itemsList.isEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaBlack)
            .statusBarsPadding()
            .padding(horizontal = 24.dp)
            .testTag("genres_screen")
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
                    .testTag("genres_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "رجوع",
                    tint = if (isBackFocused) CinemaBlack else TextWhite
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Icon(
                imageVector = if (state.selectedIsTv) Icons.Default.Tv else Icons.Default.Movie,
                contentDescription = null,
                tint = CinemaGold,
                modifier = Modifier.size(22.dp)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = selectedGenre.displayName,
                    color = TextWhite,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (state.selectedIsTv) "TV Series • ${selectedGenre.tvUrl}" else "Movies • ${selectedGenre.movieUrl}",
                    color = TextGray,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Movies / TV Toggle
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MediaTypeToggleChip(
                    label = "أفلام",
                    selected = !state.selectedIsTv,
                    onClick = { state.selectedIsTv = false },
                    testTag = "genres_toggle_movies"
                )
                MediaTypeToggleChip(
                    label = "مسلسلات",
                    selected = state.selectedIsTv,
                    onClick = { state.selectedIsTv = true },
                    testTag = "genres_toggle_tv"
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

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

        // Quick-switch horizontal row of all 15 genres (LTR matching English links)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            LazyRow(
                state = state.genresRowState,
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("genres_quick_switch_row")
            ) {
                itemsIndexed(genres, key = { _, g -> g.movieGenreId }) { _, genre ->
                    GenreQuickChip(
                        genre = genre,
                        selected = genre.movieGenreId == selectedGenre.movieGenreId,
                        onClick = { state.selectedGenreId = genre.movieGenreId }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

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
                        text = "جاري تحميل ${selectedGenre.displayName}...",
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
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                loadPagesUntil(targetTotalAligned = itemsPerBatch, expectedKey = filterKey)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                        modifier = Modifier.testTag("genres_retry_button")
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
                Text(
                    text = "لا توجد أعمال متاحة حالياً في هذه الفئة",
                    color = TextGray,
                    fontSize = 14.sp
                )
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
                                                loadPagesUntil(
                                                    targetTotalAligned = currentAligned + itemsPerBatch,
                                                    expectedKey = filterKey
                                                )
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
                                            .testTag("genres_load_more")
                                    ) {
                                        Text(
                                            text = if (state.selectedIsTv) "عرض المزيد من المسلسلات" else "عرض المزيد من الأفلام",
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

@Composable
private fun MediaTypeToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    var isFocused by remember { mutableStateOf(false) }
    val bgColor = when {
        isFocused -> CinemaGold
        selected -> CinemaRed
        else -> CinemaSurface
    }
    val textColor = when {
        isFocused -> CinemaBlack
        selected -> Color.White
        else -> TextGray
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) FocusBorderGlow else if (selected) CinemaRed else CinemaSurfaceVariant,
                shape = RoundedCornerShape(8.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun GenreQuickChip(
    genre: BrowseGenre,
    selected: Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val bgColor = when {
        isFocused -> CinemaGold
        selected -> CinemaGold.copy(alpha = 0.22f)
        else -> CinemaSurface
    }
    val textColor = when {
        isFocused -> CinemaBlack
        selected -> CinemaGold
        else -> TextWhite
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(
                width = if (isFocused || selected) 1.5.dp else 1.dp,
                color = when {
                    isFocused -> FocusBorderGlow
                    selected -> CinemaGold
                    else -> CinemaSurfaceVariant
                },
                shape = RoundedCornerShape(20.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 7.dp)
            .testTag("genre_chip_${genre.movieGenreId}")
    ) {
        Text(
            text = genre.displayName,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = if (selected || isFocused) FontWeight.Black else FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
