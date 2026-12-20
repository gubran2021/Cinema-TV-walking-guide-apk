package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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

private const val GENRES_COLUMN_COUNT = 6
private const val GENRES_ROWS_PER_BATCH = 6
private const val GENRES_ITEMS_PER_BATCH = GENRES_COLUMN_COUNT * GENRES_ROWS_PER_BATCH

@Composable
fun GenresScreen(
    repository: TmdbRepository,
    onItemClick: (TmdbItem) -> Unit,
    state: GenresScreenState = remember { GenresScreenState() },
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val genres = CURATED_BROWSE_GENRES
    val selectedGenre = genres.firstOrNull { it.movieGenreId == state.selectedGenreId } ?: genres.first()
    val restoreFocusRequester = remember(state.lastFocusedItemId) { FocusRequester() }

    var isLoading by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var loadMoreError by remember { mutableStateOf<String?>(null) }
    var reloadTrigger by remember { mutableIntStateOf(0) }

    val filterKey = "${if (state.selectedIsTv) "tv" else "movie"}_${selectedGenre.movieGenreId}"

    suspend fun fetchPageForGenre(genre: BrowseGenre, page: Int, isTv: Boolean): Result<List<TmdbItem>> {
        if (!isTv) {
            return repository.discoverMovies(page = page, genreId = genre.movieGenreId)
        }
        val query = if (state.useTvFallback && genre.tvFallbackGenres != null) {
            genre.tvFallbackGenres
        } else {
            genre.tvGenreId.toString()
        }
        val primary = repository.discoverTv(page = page, genresQuery = query)
        if (primary.isSuccess && primary.getOrDefault(emptyList()).isEmpty() &&
            page == 1 && !state.useTvFallback && genre.tvFallbackGenres != null
        ) {
            state.useTvFallback = true
            return repository.discoverTv(page = page, genresQuery = genre.tvFallbackGenres)
        }
        return primary
    }

    suspend fun loadPagesUntil(genre: BrowseGenre, targetTotalAligned: Int, isInitial: Boolean, maxPagesToFetch: Int = 4) {
        if (isLoadingMore || (!isInitial && !state.hasMorePages)) return
        if (isInitial) {
            isLoading = true
            errorMessage = null
            loadMoreError = null
        } else {
            isLoadingMore = true
            loadMoreError = null
        }
        try {
            var pagesFetched = 0
            while (state.hasMorePages && pagesFetched < maxPagesToFetch) {
                val currentAligned = (state.itemsList.size / GENRES_COLUMN_COUNT) * GENRES_COLUMN_COUNT
                if (state.itemsList.isNotEmpty() && currentAligned >= targetTotalAligned) break

                val nextPage = state.currentPage + 1
                val result = fetchPageForGenre(genre, nextPage, state.selectedIsTv)
                if (result.isFailure) {
                    if (state.itemsList.isEmpty()) {
                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: "تعذر تحميل الأعمال، يرجى إعادة المحاولة"
                    } else {
                        loadMoreError = "تعذر تحميل المزيد، اضغط لإعادة المحاولة"
                    }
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
            isLoading = false
            isLoadingMore = false
        }
    }

    LaunchedEffect(filterKey, reloadTrigger) {
        if (state.lastLoadedKey == filterKey && state.itemsList.isNotEmpty() && reloadTrigger == 0) {
            return@LaunchedEffect
        }
        state.itemsList = emptyList()
        state.currentPage = 0
        state.hasMorePages = true
        state.useTvFallback = false
        state.lastFocusedItemId = null
        state.lastLoadedKey = filterKey
        loadMoreError = null
        state.gridState.scrollToItem(0)
        loadPagesUntil(genre = selectedGenre, targetTotalAligned = GENRES_ITEMS_PER_BATCH, isInitial = true)
    }

    val displayedItems by remember(state.itemsList, state.hasMorePages) {
        derivedStateOf {
            if (state.hasMorePages && state.itemsList.size >= GENRES_COLUMN_COUNT) {
                val alignedCount = (state.itemsList.size / GENRES_COLUMN_COUNT) * GENRES_COLUMN_COUNT
                state.itemsList.take(alignedCount)
            } else {
                state.itemsList
            }
        }
    }

    LaunchedEffect(state.pendingRestore, state.lastFocusedItemId, displayedItems) {
        val targetId = state.lastFocusedItemId
        if (state.pendingRestore && targetId != null) {
            val targetIdx = displayedItems.indexOfFirst { it.id == targetId }
            if (targetIdx >= 0) {
                val isVisible = state.gridState.layoutInfo.visibleItemsInfo.any { it.index == targetIdx }
                if (!isVisible) {
                    state.gridState.scrollToItem(targetIdx)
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
            .padding(horizontal = 24.dp)
            .testTag("genres_screen")
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        // Header Bar with Movies / TV Series Switch
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CinemaDark)
                    .border(1.dp, CinemaSurfaceVariant, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Category,
                    contentDescription = null,
                    tint = CinemaGold,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedGenre.displayName,
                        color = TextWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                    Text(
                        text = if (state.selectedIsTv) {
                            "${selectedGenre.displayName} • TV"
                        } else {
                            "${selectedGenre.displayName} • Movie"
                        },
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

                Spacer(modifier = Modifier.width(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(CinemaSurface)
                        .border(1.dp, CinemaSurfaceVariant, RoundedCornerShape(12.dp))
                        .padding(4.dp)
                ) {
                    GenreTypeToggleButton(
                        label = "أفلام",
                        icon = Icons.Default.Movie,
                        isSelected = !state.selectedIsTv,
                        onClick = { if (state.selectedIsTv) state.selectedIsTv = false },
                        testTag = "genres_type_movies"
                    )
                    GenreTypeToggleButton(
                        label = "مسلسلات",
                        icon = Icons.Default.Tv,
                        isSelected = state.selectedIsTv,
                        onClick = { if (!state.selectedIsTv) state.selectedIsTv = true },
                        testTag = "genres_type_tv"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Horizontal Curated Genres Selector Row (English labels matching themoviedb.org URLs, exact requested order)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            LazyRow(
                state = state.genresRowState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(genres, key = { it.movieGenreId }) { genre ->
                    GenreChip(
                        label = genre.displayName,
                        isSelected = selectedGenre.movieGenreId == genre.movieGenreId,
                        onClick = { state.selectedGenreId = genre.movieGenreId },
                        testTag = "genre_chip_${genre.movieGenreId}"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when {
                (isLoading || state.lastLoadedKey != filterKey) && state.itemsList.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = CinemaGold)
                    }
                }

                errorMessage != null && state.itemsList.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = errorMessage ?: "", color = CinemaRed, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { reloadTrigger++ },
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                            ) {
                                Text("إعادة المحاولة", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                !isLoading && state.itemsList.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Category,
                                contentDescription = null,
                                tint = TextGray,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No results found in ${selectedGenre.displayName}",
                                color = TextWhite,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Try another genre or switch between movies and TV series",
                                color = TextGray,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                else -> {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val activeCols = if (maxWidth >= 560.dp) GENRES_COLUMN_COUNT else 3
                        val spacingDp = if (maxWidth >= 720.dp) 14.dp else 10.dp
                        val totalSpacing = spacingDp * (activeCols - 1)
                        val cardWidthDp = ((maxWidth - totalSpacing) / activeCols).coerceAtLeast(80.dp)
                        val cardWidthInt = cardWidthDp.value.toInt()
                        val cardHeightInt = (cardWidthDp.value * 1.5f).toInt()

                        LazyVerticalGrid(
                            state = state.gridState,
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
                                                        val currentAligned = (state.itemsList.size / GENRES_COLUMN_COUNT) * GENRES_COLUMN_COUNT
                                                        loadPagesUntil(
                                                            genre = selectedGenre,
                                                            targetTotalAligned = currentAligned + GENRES_ITEMS_PER_BATCH,
                                                            isInitial = false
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
    }
}

@Composable
private fun GenreTypeToggleButton(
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
private fun GenreChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    var isFocused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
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
