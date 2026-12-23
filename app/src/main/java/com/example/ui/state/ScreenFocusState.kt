package com.example.ui.state

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.data.model.CategoryFilters
import com.example.data.model.MediaCategory
import com.example.data.model.TmdbItem

sealed interface FocusTarget {
    data object Hero : FocusTarget
    data class HeroAction(val actionKey: String) : FocusTarget
    data class ContinueWatching(val itemId: Int) : FocusTarget
    data class RowCard(val category: MediaCategory, val itemId: Int) : FocusTarget
    data class SeeAll(val category: MediaCategory) : FocusTarget
}

@Stable
class HomeScreenState {
    var hasLoadedOnce by mutableStateOf(false)
    var latestAnimeMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var newOnStreamingMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var nowPlayingMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var popularMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var exclusiveMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var netflixMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var amazonMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var latestAnimeTv by mutableStateOf<List<TmdbItem>>(emptyList())
    var newOnStreamingTv by mutableStateOf<List<TmdbItem>>(emptyList())
    var airingTodayTv by mutableStateOf<List<TmdbItem>>(emptyList())
    var newSeriesTv by mutableStateOf<List<TmdbItem>>(emptyList())
    var popularTv by mutableStateOf<List<TmdbItem>>(emptyList())
    var topRatedTv by mutableStateOf<List<TmdbItem>>(emptyList())

    val scrollState = ScrollState(0)
    val cwListState = LazyListState()
    private val rowListStates = mutableMapOf<MediaCategory, LazyListState>()

    var lastHeroPage by mutableIntStateOf(0)
    var lastFocusTarget by mutableStateOf<FocusTarget?>(null)
    var pendingRestore by mutableStateOf(false)

    fun rowListState(category: MediaCategory): LazyListState =
        rowListStates.getOrPut(category) { LazyListState() }
}

@Stable
class MoviesScreenState {
    var hasLoadedOnce by mutableStateOf(false)
    var nowPlayingMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var popularMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var exclusiveMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var newOnStreamingMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var newOnStreamingPage by mutableIntStateOf(0)
    var hasMoreNewOnStreaming by mutableStateOf(true)
    var netflixMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var amazonMovies by mutableStateOf<List<TmdbItem>>(emptyList())

    val scrollState = ScrollState(0)
    val gridState = LazyGridState()
    private val rowListStates = mutableMapOf<MediaCategory, LazyListState>()

    var lastFocusTarget by mutableStateOf<FocusTarget?>(null)
    var pendingRestore by mutableStateOf(false)

    fun rowListState(category: MediaCategory): LazyListState =
        rowListStates.getOrPut(category) { LazyListState() }
}

@Stable
class TvShowsScreenState {
    var hasLoadedOnce by mutableStateOf(false)
    var latestAnimeTv by mutableStateOf<List<TmdbItem>>(emptyList())
    var newOnStreamingTv by mutableStateOf<List<TmdbItem>>(emptyList())
    var newOnStreamingPage by mutableIntStateOf(0)
    var hasMoreNewOnStreaming by mutableStateOf(true)
    var airingTodayTv by mutableStateOf<List<TmdbItem>>(emptyList())
    var newSeriesTv by mutableStateOf<List<TmdbItem>>(emptyList())
    var popularTv by mutableStateOf<List<TmdbItem>>(emptyList())
    var topRatedTv by mutableStateOf<List<TmdbItem>>(emptyList())

    val scrollState = ScrollState(0)
    val gridState = LazyGridState()
    private val rowListStates = mutableMapOf<MediaCategory, LazyListState>()

    var lastFocusTarget by mutableStateOf<FocusTarget?>(null)
    var pendingRestore by mutableStateOf(false)

    fun rowListState(category: MediaCategory): LazyListState =
        rowListStates.getOrPut(category) { LazyListState() }
}

@Stable
class CategoryAllState(
    initialItems: List<TmdbItem>
) {
    val defaultItems: List<TmdbItem> = initialItems.distinctBy { it.id }
    var itemsList by mutableStateOf(defaultItems)
    var currentPage by mutableIntStateOf(if (defaultItems.isNotEmpty()) 1 else 0)
    var hasMorePages by mutableStateOf(true)
    var filters by mutableStateOf(CategoryFilters())
    var lastLoadedFilterKey by mutableStateOf("")
    var useTvGenreFallback by mutableStateOf(false)
    val gridState = LazyGridState()
    var lastFocusedItemId by mutableStateOf<Int?>(null)
    var pendingRestore by mutableStateOf(false)
}

@Stable
class FavoritesScreenState {
    var selectedTab by mutableIntStateOf(0)
    val favGridState = LazyGridState()
    val histGridState = LazyGridState()
    var lastFocusedItemId by mutableStateOf<Int?>(null)
    var lastFocusedTab by mutableIntStateOf(0)
    var pendingRestore by mutableStateOf(false)
}

@Stable
class SearchScreenState {
    var searchQuery by mutableStateOf("")
    var searchResults by mutableStateOf<List<TmdbItem>>(emptyList())
    val gridState = LazyGridState()
    var lastFocusedItemId by mutableStateOf<Int?>(null)
    var pendingRestore by mutableStateOf(false)
}
