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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.ui.theme.CinemaRed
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
    var isLoadingGenres by remember { mutableStateOf(false) }
    var genresError by remember { mutableStateOf<String?>(null) }
    var genreReloadTrigger by remember { mutableIntStateOf(0) }

    var isLoading by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reloadTrigger by remember { mutableIntStateOf(0) }

    val activeGenres = if (state.selectedIsTv) state.tvGenres else state.movieGenres
    val selectedGenre = activeGenres.firstOrNull { it.id == state.selectedGenreId } ?: activeGenres.firstOrNull()

    // Fetch live Arabic genre list from TMDB when Movies/Series type changes
    LaunchedEffect(state.selectedIsTv, genreReloadTrigger) {
        val cached = if (state.selectedIsTv) state.tvGenres else state.movieGenres
        if (cached.isNotEmpty()) {
            if (cached.none { it.id == state.selectedGenreId }) {
                state.selectedGenreId = cached.first().id
            }
            return@LaunchedEffect
        }
        isLoadingGenres = true
        genresError = null
        val res = if (state.selectedIsTv) repository.getTvGenres() else repository.getMovieGenres()
        res.onSuccess { list ->
            if (state.selectedIsTv) state.tvGenres = list else state.movieGenres = list
            state.selectedGenreId = list.firstOrNull()?.id
        }.onFailure { err ->
            genresError = err.localizedMessage ?: "تعذر تحميل قائمة الفئات"
        }
        isLoadingGenres = false
    }

    val activeGenreId = selectedGenre?.id
    val filterKey = if (activeGenreId != null) {
        "${if (state.selectedIsTv) "tv" else "movie"}_$activeGenreId"
    } else {
        ""
    }

    suspend fun loadPagesUntil(genreId: Int, targetTotalAligned: Int, isInitial: Boolean, maxPagesToFetch: Int = 4) {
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
                val result = if (state.selectedIsTv) {
                    repository.discoverTv(page = nextPage, genreId = genreId)
                } else {
                    repository.discoverMovies(page = nextPage, genreId = genreId)
                }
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
        if (activeGenreId == null || filterKey.isEmpty()) return@LaunchedEffect
        if (state.lastLoadedKey == filterKey && state.itemsList.isNotEmpty() && reloadTrigger == 0) {
            return@LaunchedEffect
        }
        state.itemsList = emptyList()
        state.currentPage = 0
        state.hasMorePages = true
        state.lastFocusedItemId = null
        state.lastLoadedKey = filterKey
        state.gridState.scrollToItem(0)
        loadPagesUntil(genreId = activeGenreId, targetTotalAligned = BROWSE_ITEMS_PER_BATCH, isInitial = true)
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
                        text = selectedGenre?.let {
                            if (state.selectedIsTv) "مسلسلات ${it.name}" else "أفلام ${it.name}"
                        } ?: if (state.selectedIsTv) "اختر فئة المسلسلات" else "اختر فئة الأفلام",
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
                    onSelect = { isTv ->
                        state.selectedIsTv = isTv
                        coroutineScope.launch { state.genresRowState.scrollToItem(0) }
                    },
                    testTagPrefix = "genres_type"
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Horizontal Genres Selector Row
        if (isLoadingGenres && activeGenres.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = CinemaGold,
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp
                )
            }
        } else if (genresError != null && activeGenres.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = genresError ?: "", color = CinemaRed, fontSize = 13.sp)
                Spacer(modifier = Modifier.width(10.dp))
                Button(
                    onClick = { genreReloadTrigger++ },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                ) {
                    Text("إعادة المحاولة", color = Color.White, fontSize = 12.sp)
                }
            }
        } else {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                LazyRow(
                    state = state.genresRowState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(activeGenres, key = { it.id }) { genre ->
                        FilterOptionChip(
                            label = genre.name,
                            isSelected = activeGenreId == genre.id,
                            onClick = { state.selectedGenreId = genre.id },
                            testTag = "genre_chip_${genre.id}"
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        FilterResultsGrid(
            itemsList = state.itemsList,
            displayedItems = displayedItems,
            isLoading = isLoading || (isLoadingGenres && activeGenres.isEmpty()),
            isLoadingMore = isLoadingMore,
            hasMorePages = state.hasMorePages,
            isTv = state.selectedIsTv,
            errorMessage = errorMessage,
            emptyTitle = "لا توجد أعمال في هذه الفئة حالياً",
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
                val gId = activeGenreId ?: return@FilterResultsGrid
                coroutineScope.launch {
                    val currentAligned = (state.itemsList.size / BROWSE_COLUMN_COUNT) * BROWSE_COLUMN_COUNT
                    loadPagesUntil(
                        genreId = gId,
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
