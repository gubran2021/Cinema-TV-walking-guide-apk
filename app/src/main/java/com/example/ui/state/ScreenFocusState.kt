package com.example.ui.state

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.data.model.CURATED_BROWSE_GENRES
import com.example.data.model.Genre
import com.example.data.model.MediaCategory
import com.example.data.model.TmdbItem
import java.util.Calendar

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
    var nowPlayingMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var popularMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var exclusiveMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var netflixMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var amazonMovies by mutableStateOf<List<TmdbItem>>(emptyList())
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
    var netflixMovies by mutableStateOf<List<TmdbItem>>(emptyList())
    var amazonMovies by mutableStateOf<List<TmdbItem>>(emptyList())

    val scrollState = ScrollState(0)
    private val rowListStates = mutableMapOf<MediaCategory, LazyListState>()

    var lastFocusTarget by mutableStateOf<FocusTarget?>(null)
    var pendingRestore by mutableStateOf(false)

    fun rowListState(category: MediaCategory): LazyListState =
        rowListStates.getOrPut(category) { LazyListState() }
}

@Stable
class TvShowsScreenState {
    var hasLoadedOnce by mutableStateOf(false)
    var airingTodayTv by mutableStateOf<List<TmdbItem>>(emptyList())
    var newSeriesTv by mutableStateOf<List<TmdbItem>>(emptyList())
    var popularTv by mutableStateOf<List<TmdbItem>>(emptyList())
    var topRatedTv by mutableStateOf<List<TmdbItem>>(emptyList())

    val scrollState = ScrollState(0)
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
    var itemsList by mutableStateOf(initialItems.distinctBy { it.id })
    var currentPage by mutableIntStateOf(if (initialItems.isNotEmpty()) 1 else 0)
    var hasMorePages by mutableStateOf(true)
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

@Stable
class YearsScreenState {
    var selectedIsTv by mutableStateOf(false)
    var selectedYear by mutableIntStateOf(Calendar.getInstance().get(Calendar.YEAR))
    var itemsList by mutableStateOf<List<TmdbItem>>(emptyList())
    var currentPage by mutableIntStateOf(0)
    var hasMorePages by mutableStateOf(true)
    val gridState = LazyGridState()
    val yearsRowState = LazyListState()
    var lastFocusedItemId by mutableStateOf<Int?>(null)
    var pendingRestore by mutableStateOf(false)
    var lastLoadedKey by mutableStateOf("")
}

@Stable
class GenresScreenState {
    var selectedIsTv by mutableStateOf(false)
    var selectedGenreId by mutableIntStateOf(CURATED_BROWSE_GENRES.first().movieGenreId)
    var useTvFallback by mutableStateOf(false)
    var itemsList by mutableStateOf<List<TmdbItem>>(emptyList())
    var currentPage by mutableIntStateOf(0)
    var hasMorePages by mutableStateOf(true)
    val gridState = LazyGridState()
    val genresRowState = LazyListState()
    var lastFocusedItemId by mutableStateOf<Int?>(null)
    var pendingRestore by mutableStateOf(false)
    var lastLoadedKey by mutableStateOf("")
}
