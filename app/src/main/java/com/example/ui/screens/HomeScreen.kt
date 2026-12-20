package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stream
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BrowseGenre
import com.example.data.model.CURATED_BROWSE_GENRES
import com.example.data.model.MediaCategory
import com.example.data.model.TmdbItem
import com.example.data.repository.TmdbRepository
import com.example.data.storage.HistoryItem
import com.example.ui.components.ContinueWatchingRow
import com.example.ui.components.GenresStrip
import com.example.ui.components.HeroCarouselBanner
import com.example.ui.components.MediaRow
import com.example.ui.state.FocusTarget
import com.example.ui.state.HomeScreenState
import com.example.ui.theme.AmazonBlue
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.NetflixRed
import com.example.ui.theme.TextGray
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

@Composable
fun HomeScreen(
    repository: TmdbRepository,
    onItemClick: (TmdbItem) -> Unit,
    onPlayItem: (TmdbItem) -> Unit,
    onServerClick: (TmdbItem) -> Unit,
    isFavorite: (Int) -> Boolean,
    onToggleFavorite: (TmdbItem) -> Unit,
    onSeeAllClick: (MediaCategory, String, List<TmdbItem>) -> Unit = { _, _, _ -> },
    onGenreClick: (BrowseGenre) -> Unit = {},
    continueWatching: List<HistoryItem> = emptyList(),
    onContinueWatchingClick: (HistoryItem) -> Unit = {},
    onRemoveContinueWatching: (HistoryItem) -> Unit = {},
    state: HomeScreenState = remember { HomeScreenState() },
    modifier: Modifier = Modifier
) {
    var isLoading by remember { mutableStateOf(!state.hasLoadedOnce) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reloadTrigger by remember { mutableStateOf(0) }

    val heroItems = remember(state.nowPlayingMovies) {
        val withBackdrop = state.nowPlayingMovies.filter { !it.backdropPath.isNullOrBlank() }
        (if (withBackdrop.isNotEmpty()) withBackdrop else state.nowPlayingMovies).take(5)
    }

    suspend fun loadAllData() {
        isLoading = true
        errorMessage = null
        try {
            coroutineScope {
                val dNowPlaying = async { repository.getNowPlayingMovies() }
                val dPopularM = async { repository.getPopularMovies() }
                val dExclusiveM = async { repository.getExclusiveStreamingMovies() }
                val dNetflixM = async { repository.getNetflixMovies() }
                val dAmazonM = async { repository.getAmazonPrimeMovies() }
                val dAiringTv = async { repository.getAiringTodayTv() }
                val dNewTv = async { repository.getNewTvSeries() }
                val dPopularTv = async { repository.getPopularTv() }
                val dTopTv = async { repository.getTopRatedTv() }

                val rNowPlaying = dNowPlaying.await()
                val rPopularM = dPopularM.await()
                val rExclusiveM = dExclusiveM.await()
                val rNetflixM = dNetflixM.await()
                val rAmazonM = dAmazonM.await()
                val rAiringTv = dAiringTv.await()
                val rNewTv = dNewTv.await()
                val rPopularTv = dPopularTv.await()
                val rTopTv = dTopTv.await()

                state.nowPlayingMovies = rNowPlaying.getOrDefault(emptyList())
                state.popularMovies = rPopularM.getOrDefault(emptyList())
                state.exclusiveMovies = rExclusiveM.getOrDefault(emptyList())
                state.netflixMovies = rNetflixM.getOrDefault(emptyList())
                state.amazonMovies = rAmazonM.getOrDefault(emptyList())
                state.airingTodayTv = rAiringTv.getOrDefault(emptyList())
                state.newSeriesTv = rNewTv.getOrDefault(emptyList())
                state.popularTv = rPopularTv.getOrDefault(emptyList())
                state.topRatedTv = rTopTv.getOrDefault(emptyList())

                val anyLoaded = state.nowPlayingMovies.isNotEmpty() || state.popularMovies.isNotEmpty() ||
                    state.exclusiveMovies.isNotEmpty() || state.netflixMovies.isNotEmpty() ||
                    state.amazonMovies.isNotEmpty() || state.airingTodayTv.isNotEmpty() ||
                    state.newSeriesTv.isNotEmpty() || state.popularTv.isNotEmpty() || state.topRatedTv.isNotEmpty()

                if (anyLoaded) {
                    state.hasLoadedOnce = true
                } else {
                    val firstFailure = listOf(
                        rNowPlaying, rPopularM, rExclusiveM, rNetflixM, rAmazonM,
                        rAiringTv, rNewTv, rPopularTv, rTopTv
                    ).firstNotNullOfOrNull { it.exceptionOrNull() }
                    errorMessage = firstFailure?.localizedMessage ?: "تعذر الاتصال بالخادم، يرجى التحقق من الإنترنت وإعادة المحاولة"
                }
            }
        } catch (e: Exception) {
            errorMessage = e.localizedMessage ?: "حدث خطأ أثناء تحميل البيانات"
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(reloadTrigger) {
        if (!state.hasLoadedOnce || reloadTrigger > 0) {
            loadAllData()
        }
    }

    // Populate unique real TMDB movie backdrops for every genre card in the strip
    LaunchedEffect(state.hasLoadedOnce, state.nowPlayingMovies, state.popularMovies, state.exclusiveMovies) {
        if (!state.hasLoadedOnce) return@LaunchedEffect
        val existing = state.genreBackdrops
        if (existing.size >= CURATED_BROWSE_GENRES.size) return@LaunchedEffect

        val localPool = (state.nowPlayingMovies + state.popularMovies + state.exclusiveMovies +
            state.netflixMovies + state.amazonMovies)
            .distinctBy { it.id }
            .filter { !it.backdropPath.isNullOrBlank() }

        val updated = existing.toMutableMap()
        val usedUrls = updated.values.toMutableSet()

        // Step 1: Fill immediately from already-loaded local movie lists
        CURATED_BROWSE_GENRES.forEach { genre ->
            if (!updated.containsKey(genre.movieGenreId)) {
                val match = localPool.firstOrNull { item ->
                    item.genreIds?.contains(genre.movieGenreId) == true &&
                        item.backdropUrl != null &&
                        item.backdropUrl !in usedUrls
                } ?: localPool.firstOrNull { item ->
                    item.genreIds?.contains(genre.movieGenreId) == true && item.backdropUrl != null
                }
                val url = match?.backdropUrl
                if (url != null) {
                    updated[genre.movieGenreId] = url
                    usedUrls.add(url)
                }
            }
        }
        state.genreBackdrops = updated.toMap()

        // Step 2: Fetch TMDB discover/movie backdrops for any genre still missing
        val missingGenres = CURATED_BROWSE_GENRES.filter { !updated.containsKey(it.movieGenreId) }
        if (missingGenres.isNotEmpty()) {
            val fetched = coroutineScope {
                missingGenres.map { genre ->
                    async {
                        val res = repository.discoverMovies(page = 1, genreId = genre.movieGenreId)
                        genre.movieGenreId to res.getOrDefault(emptyList())
                            .filter { !it.backdropPath.isNullOrBlank() }
                    }
                }.awaitAll()
            }
            val merged = updated.toMutableMap()
            fetched.forEach { (genreId, candidates) ->
                val url = candidates.firstOrNull { it.backdropUrl != null && it.backdropUrl !in usedUrls }?.backdropUrl
                    ?: candidates.firstOrNull { it.backdropUrl != null }?.backdropUrl
                if (url != null) {
                    merged[genreId] = url
                    usedUrls.add(url)
                }
            }
            state.genreBackdrops = merged.toMap()
        }
    }

    val scrollState = state.scrollState

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaBlack)
            .testTag("home_screen")
    ) {
        if (isLoading && heroItems.isEmpty() && state.popularMovies.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = CinemaGold)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = "جاري تحميل أحدث الأفلام والمسلسلات...", color = TextGray, fontSize = 13.sp)
                }
            }
        } else if (errorMessage != null && heroItems.isEmpty() && state.popularMovies.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = errorMessage ?: "", color = CinemaRed, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { reloadTrigger++ },
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                    ) {
                        Text("إعادة المحاولة")
                    }
                }
            }
        } else {
            val activeRows = listOf(
                HomeRowSpec(MediaCategory.NOW_PLAYING_MOVIES, "يعرض حالياً", "أحدث الإصدارات في صالات السينما", state.nowPlayingMovies, Icons.Default.PlayCircle, CinemaRed),
                HomeRowSpec(MediaCategory.POPULAR_MOVIES, "أفلام شائعة", "الأكثر مشاهدة وتفضيلاً هذا الأسبوع", state.popularMovies, Icons.Default.TrendingUp, CinemaGold),
                HomeRowSpec(MediaCategory.EXCLUSIVE_MOVIES, "أفلام حصرية", "جديدة ومتاحة حصرياً على منصات البث", state.exclusiveMovies, Icons.Default.Stream, CinemaCyan),
                HomeRowSpec(MediaCategory.NETFLIX_MOVIES, "أفلام نتفليكس", "أحدث إنتاجات ومكتبة Netflix المميزة", state.netflixMovies, Icons.Default.Movie, NetflixRed),
                HomeRowSpec(MediaCategory.AMAZON_MOVIES, "أفلام أمازون", "أفضل إصدارات Amazon Prime Video", state.amazonMovies, Icons.Default.VideoLibrary, AmazonBlue),
                HomeRowSpec(MediaCategory.AIRING_TODAY_TV, "مسلسلات تعرض اليوم", "حلقات جديدة تبث اليوم مباشرة", state.airingTodayTv, Icons.Default.LiveTv, CinemaGold),
                HomeRowSpec(MediaCategory.NEW_SERIES_TV, "مسلسلات جديدة", "أحدث المسلسلات التي بدأت حديثاً", state.newSeriesTv, Icons.Default.NewReleases, CinemaRed),
                HomeRowSpec(MediaCategory.POPULAR_TV, "مسلسلات شائعة", "المسلسلات الأكثر متابعة وتفاعلاً", state.popularTv, Icons.Default.Tv, CinemaCyan),
                HomeRowSpec(MediaCategory.TOP_RATED_TV, "مسلسلات الأعلى تقييماً", "تقييمات نقدية وجماهيرية استثنائية", state.topRatedTv, Icons.Default.Star, CinemaGold)
            ).filter { it.items.isNotEmpty() }

            val heroFocusRequester = remember { FocusRequester() }
            val cwFocusRequester = remember { FocusRequester() }
            val genresStripFocusRequester = remember { FocusRequester() }
            val seeAllRequesters = remember(activeRows.size) { List(activeRows.size) { FocusRequester() } }
            val cardsRequesters = remember(activeRows.size) { List(activeRows.size) { FocusRequester() } }

            val target = state.lastFocusTarget
            LaunchedEffect(state.pendingRestore, target, heroItems.isNotEmpty()) {
                if (state.pendingRestore && target is FocusTarget.Hero && heroItems.isNotEmpty()) {
                    withFrameNanos {}
                    withFrameNanos {}
                    runCatching { heroFocusRequester.requestFocus() }
                    state.pendingRestore = false
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                // Top Hero Carousel (first 5 Now Playing movies, Watch Now only)
                if (heroItems.isNotEmpty()) {
                    HeroCarouselBanner(
                        items = heroItems,
                        initialPage = state.lastHeroPage,
                        onPageChanged = { page -> state.lastHeroPage = page },
                        playFocusRequester = heroFocusRequester,
                        onPlayClick = { selectedHero ->
                            state.lastFocusTarget = FocusTarget.Hero
                            onPlayItem(selectedHero)
                        },
                        downFocusRequester = if (continueWatching.isNotEmpty()) cwFocusRequester else genresStripFocusRequester
                    )
                }

                // Netflix-style Continue Watching row
                if (continueWatching.isNotEmpty()) {
                    val cwTargetId = (target as? FocusTarget.ContinueWatching)?.itemId
                    ContinueWatchingRow(
                        items = continueWatching,
                        onItemClick = { h ->
                            state.lastFocusTarget = FocusTarget.ContinueWatching(h.id)
                            onContinueWatchingClick(h)
                        },
                        onRemoveClick = onRemoveContinueWatching,
                        cardsFocusRequester = cwFocusRequester,
                        downFocusRequester = genresStripFocusRequester,
                        listState = state.cwListState,
                        restoreFocusItemId = cwTargetId,
                        pendingRestore = state.pendingRestore && cwTargetId != null,
                        onFocusRestored = { state.pendingRestore = false }
                    )
                }

                // Full-width slim horizontal Genres strip with real TMDB movie backdrops
                val genreTargetId = (target as? FocusTarget.GenreBanner)?.genreId
                GenresStrip(
                    backdrops = state.genreBackdrops,
                    onGenreClick = { genre ->
                        state.lastFocusTarget = FocusTarget.GenreBanner(genre.movieGenreId)
                        onGenreClick(genre)
                    },
                    cardsFocusRequester = genresStripFocusRequester,
                    upFocusRequester = if (continueWatching.isNotEmpty()) cwFocusRequester else if (heroItems.isNotEmpty()) heroFocusRequester else null,
                    downFocusRequester = seeAllRequesters.firstOrNull(),
                    listState = state.genresStripState,
                    restoreFocusGenreId = genreTargetId,
                    pendingRestore = state.pendingRestore && genreTargetId != null,
                    onFocusRestored = { state.pendingRestore = false }
                )

                activeRows.forEachIndexed { index, row ->
                    val rowCardTargetId = (target as? FocusTarget.RowCard)
                        ?.takeIf { it.category == row.category }?.itemId
                    val rowSeeAllTarget = (target is FocusTarget.SeeAll) && target.category == row.category
                    MediaRow(
                        title = row.title,
                        subtitle = row.subtitle,
                        items = row.items,
                        onItemClick = { clickedItem ->
                            state.lastFocusTarget = FocusTarget.RowCard(row.category, clickedItem.id)
                            onItemClick(clickedItem)
                        },
                        icon = row.icon,
                        iconTint = row.iconTint,
                        onSeeAllClick = {
                            state.lastFocusTarget = FocusTarget.SeeAll(row.category)
                            onSeeAllClick(row.category, row.title, row.items)
                        },
                        seeAllFocusRequester = seeAllRequesters[index],
                        cardsFocusRequester = cardsRequesters[index],
                        upFromSeeAllFocusRequester = if (index > 0) cardsRequesters[index - 1] else genresStripFocusRequester,
                        downFromCardsFocusRequester = if (index < activeRows.lastIndex) seeAllRequesters[index + 1] else null,
                        listState = state.rowListState(row.category),
                        restoreFocusItemId = rowCardTargetId,
                        restoreSeeAll = rowSeeAllTarget,
                        pendingRestore = state.pendingRestore && (rowCardTargetId != null || rowSeeAllTarget),
                        onFocusRestored = { state.pendingRestore = false }
                    )
                }

                Spacer(modifier = Modifier.height(48.dp))
            }
        }
    }
}

private data class HomeRowSpec(
    val category: MediaCategory,
    val title: String,
    val subtitle: String,
    val items: List<TmdbItem>,
    val icon: ImageVector,
    val iconTint: Color
)
