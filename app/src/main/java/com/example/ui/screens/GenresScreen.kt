package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.components.BROWSE_COLUMN_COUNT
import com.example.ui.components.BROWSE_ITEMS_PER_BATCH
import com.example.ui.components.FilterOptionChip
import com.example.ui.components.FilterResultsGrid
import com.example.ui.components.MediaTypeFilterToggle
import com.example.ui.state.GenresScreenState
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaDark
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite
import kotlinx.coroutines.launch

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

    var isLoading by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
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
        } else {
            isLoadingMore = true
        }
        try {
            var pagesFetched = 0
            while (state.hasMorePages && pagesFetched < maxPagesToFetch) {
                val currentAligned = (state.itemsList.size / BROWSE_COLUMN_COUNT) * BROWSE_COLUMN_COUNT
                if (state.itemsList.isNotEmpty() && currentAligned >= targetTotalAligned) break

                val nextPage = state.currentPage + 1
                val result = fetchPageForGenre(genre, nextPage, state.selectedIsTv)
                if (result.isFailure) {
                    if (state.itemsList.isEmpty()) {
                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: "تعذر تحميل الأعمال، يرجى إعادة المحاولة"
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
        state.gridState.scrollToItem(0)
        loadPagesUntil(genre = selectedGenre, targetTotalAligned = BROWSE_ITEMS_PER_BATCH, isInitial = true)
    }

    val displayedItems by remember(state.itemsList, state.hasMorePages) {
        derivedStateOf {
            if (state.hasMorePages && state.itemsList.size >= BROWSE_COLUMN_COUNT) {
                val alignedCount = (state.itemsList.size / BROWSE_COLUMN_COUNT) * BROWSE_COLUMN_COUNT
                state.itemsList.take(alignedCount)
            } else {
                state.itemsList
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

        // Header Bar with Type Toggle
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
                        text = "الفئات والتصنيفات",
                        color = TextWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = if (state.selectedIsTv) {
                            "مسلسلات ${selectedGenre.arabicName}"
                        } else {
                            "أفلام ${selectedGenre.arabicName}"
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

                MediaTypeFilterToggle(
                    selectedIsTv = state.selectedIsTv,
                    onSelect = { isTv -> state.selectedIsTv = isTv },
                    testTagPrefix = "genres_type"
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Horizontal Curated Genres Selector Row (exact requested order from themoviedb.org)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            LazyRow(
                state = state.genresRowState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(genres, key = { it.movieGenreId }) { genre ->
                    FilterOptionChip(
                        label = genre.arabicName,
                        isSelected = selectedGenre.movieGenreId == genre.movieGenreId,
                        onClick = { state.selectedGenreId = genre.movieGenreId },
                        testTag = "genre_chip_${genre.movieGenreId}"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        FilterResultsGrid(
            itemsList = state.itemsList,
            displayedItems = displayedItems,
            isLoading = isLoading,
            isLoadingMore = isLoadingMore,
            hasMorePages = state.hasMorePages,
            isTv = state.selectedIsTv,
            errorMessage = errorMessage,
            emptyTitle = "لا توجد أعمال في فئة ${selectedGenre.arabicName} حالياً",
            emptySubtitle = "جرّب اختيار فئة أخرى أو التبديل بين الأفلام والمسلسلات",
            emptyIcon = Icons.Default.Category,
            gridState = state.gridState,
            lastFocusedItemId = state.lastFocusedItemId,
            pendingRestore = state.pendingRestore,
            onFocusRestored = { state.pendingRestore = false },
            onItemClick = { item ->
                state.lastFocusedItemId = item.id
                onItemClick(item)
            },
            onLoadMoreClick = {
                coroutineScope.launch {
                    val currentAligned = (state.itemsList.size / BROWSE_COLUMN_COUNT) * BROWSE_COLUMN_COUNT
                    loadPagesUntil(
                        genre = selectedGenre,
                        targetTotalAligned = currentAligned + BROWSE_ITEMS_PER_BATCH,
                        isInitial = false
                    )
                }
            },
            onRetryClick = { reloadTrigger++ },
            loadMoreTestTag = "genres_load_more",
            modifier = Modifier.weight(1f)
        )
    }
}
