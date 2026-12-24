package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import com.example.data.model.MediaCategory
import com.example.data.model.TmdbItem
import com.example.data.repository.TmdbRepository
import com.example.data.storage.HistoryItem
import com.example.ui.components.ContinueWatchingRow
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
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    repository: TmdbRepository,
    onItemClick: (TmdbItem) -> Unit,
    onPlayItem: (TmdbItem) -> Unit,
    onServerClick: (TmdbItem) -> Unit,
    isFavorite: (Int) -> Boolean,
    onToggleFavorite: (TmdbItem) -> Unit,
    onSeeAllClick: (MediaCategory, String, List<TmdbItem>) -> Unit = { _, _, _ -> },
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
                val dLatestAnime = async { repository.getLatestAnimeMovies() }
                val dLatestAnimeTv = async { repository.getLatestAnimeTv() }
                val dNewStreaming = async { repository.getNewOnStreamingMovies() }
                val dNowPlaying = async { repository.getNowPlayingMovies() }
                val dPopularM = async { repository.getPopularMovies() }
                val dExclusiveM = async { repository.getExclusiveStreamingMovies() }
                val dNetflixM = async { repository.getNetflixMovies() }
                val dAmazonM = async { repository.getAmazonPrimeMovies() }
                val dNewStreamingTv = async { repository.getNewOnStreamingTv() }
                val dAiringTv = async { repository.getAiringTodayTv() }
                val dNewTv = async { repository.getNewTvSeries() }
                val dPopularTv = async { repository.getPopularTv() }
                val dTopTv = async { repository.getTopRatedTv() }

                val rLatestAnime = dLatestAnime.await()
                val rLatestAnimeTv = dLatestAnimeTv.await()
                val rNewStreaming = dNewStreaming.await()
                val rNowPlaying = dNowPlaying.await()
                val rPopularM = dPopularM.await()
                val rExclusiveM = dExclusiveM.await()
                val rNetflixM = dNetflixM.await()
                val rAmazonM = dAmazonM.await()
                val rNewStreamingTv = dNewStreamingTv.await()
                val rAiringTv = dAiringTv.await()
                val rNewTv = dNewTv.await()
                val rPopularTv = dPopularTv.await()
                val rTopTv = dTopTv.await()

                state.latestAnimeMovies = rLatestAnime.getOrDefault(emptyList())
                state.latestAnimeTv = rLatestAnimeTv.getOrDefault(emptyList())
                state.newOnStreamingMovies = rNewStreaming.getOrDefault(emptyList())
                state.nowPlayingMovies = rNowPlaying.getOrDefault(emptyList())
                state.popularMovies = rPopularM.getOrDefault(emptyList())
                state.exclusiveMovies = rExclusiveM.getOrDefault(emptyList())
                state.netflixMovies = rNetflixM.getOrDefault(emptyList())
                state.amazonMovies = rAmazonM.getOrDefault(emptyList())
                state.newOnStreamingTv = rNewStreamingTv.getOrDefault(emptyList())
                state.airingTodayTv = rAiringTv.getOrDefault(emptyList())
                state.newSeriesTv = rNewTv.getOrDefault(emptyList())
                state.popularTv = rPopularTv.getOrDefault(emptyList())
                state.topRatedTv = rTopTv.getOrDefault(emptyList())

                val anyLoaded = state.latestAnimeMovies.isNotEmpty() || state.latestAnimeTv.isNotEmpty() || state.newOnStreamingMovies.isNotEmpty() || state.nowPlayingMovies.isNotEmpty() ||
                    state.popularMovies.isNotEmpty() || state.exclusiveMovies.isNotEmpty() ||
                    state.netflixMovies.isNotEmpty() || state.amazonMovies.isNotEmpty() ||
                    state.newOnStreamingTv.isNotEmpty() || state.airingTodayTv.isNotEmpty() ||
                    state.newSeriesTv.isNotEmpty() || state.popularTv.isNotEmpty() || state.topRatedTv.isNotEmpty()

                if (anyLoaded) {
                    state.hasLoadedOnce = true
                } else {
                    val firstFailure = listOf(
                        rLatestAnime, rLatestAnimeTv, rNewStreaming, rNowPlaying, rPopularM, rExclusiveM, rNetflixM, rAmazonM,
                        rNewStreamingTv, rAiringTv, rNewTv, rPopularTv, rTopTv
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
        if (!state.hasLoadedOnce || reloadTrigger > 0 || state.latestAnimeTv.isEmpty() || state.latestAnimeMovies.isEmpty()) {
            loadAllData()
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
                HomeRowSpec(MediaCategory.NEW_ON_STREAMING_MOVIES, "جديد على منصات البث", "أحدث الأفلام المتاحة للبث الرقمي", state.newOnStreamingMovies, Icons.Default.NewReleases, CinemaCyan),
                HomeRowSpec(MediaCategory.NOW_PLAYING_MOVIES, "يعرض حالياً", "أحدث الإصدارات في صالات السينما", state.nowPlayingMovies, Icons.Default.PlayCircle, CinemaRed),
                HomeRowSpec(MediaCategory.POPULAR_MOVIES, "أفلام شائعة", "الأكثر مشاهدة وتفضيلاً هذا الأسبوع", state.popularMovies, Icons.Default.TrendingUp, CinemaGold),
                HomeRowSpec(MediaCategory.EXCLUSIVE_MOVIES, "أفلام حصرية", "جديدة ومتاحة حصرياً على منصات البث", state.exclusiveMovies, Icons.Default.Stream, CinemaCyan),
                HomeRowSpec(MediaCategory.NETFLIX_MOVIES, "أفلام نتفليكس", "أحدث إنتاجات ومكتبة Netflix المميزة", state.netflixMovies, Icons.Default.Movie, NetflixRed),
                HomeRowSpec(MediaCategory.AMAZON_MOVIES, "أفلام أمازون", "أفضل إصدارات Amazon Prime Video", state.amazonMovies, Icons.Default.VideoLibrary, AmazonBlue),
                HomeRowSpec(MediaCategory.LATEST_ANIME_MOVIES, "أفلام أنيمي", "أحدث أفلام الأنمي والإصدارات الجديدة", state.latestAnimeMovies, Icons.Default.NewReleases, CinemaGold),
                HomeRowSpec(MediaCategory.NEW_ON_STREAMING_TV, "مسلسلات جديدة على منصات البث", "أحدث المسلسلات المتاحة للبث الرقمي", state.newOnStreamingTv, Icons.Default.NewReleases, CinemaCyan),
                HomeRowSpec(MediaCategory.AIRING_TODAY_TV, "مسلسلات تعرض اليوم", "حلقات جديدة تبث اليوم مباشرة", state.airingTodayTv, Icons.Default.LiveTv, CinemaGold),
                HomeRowSpec(MediaCategory.NEW_SERIES_TV, "مسلسلات جديدة", "أحدث المسلسلات التي بدأت حديثاً", state.newSeriesTv, Icons.Default.NewReleases, CinemaRed),
                HomeRowSpec(MediaCategory.POPULAR_TV, "مسلسلات شائعة", "المسلسلات الأكثر متابعة وتفاعلاً", state.popularTv, Icons.Default.Tv, CinemaCyan),
                HomeRowSpec(MediaCategory.TOP_RATED_TV, "مسلسلات الأعلى تقييماً", "تقييمات نقدية وجماهيرية استثنائية", state.topRatedTv, Icons.Default.Star, CinemaGold),
                HomeRowSpec(MediaCategory.LATEST_ANIME_TV, "مسلسلات أنيمي", "آخر مسلسلات الأنمي والأعلى تقييماً", state.latestAnimeTv, Icons.Default.NewReleases, CinemaGold)
            ).filter { it.items.isNotEmpty() }

            val heroFocusRequester = remember { FocusRequester() }
            val cwFocusRequester = remember { FocusRequester() }
            val seeAllRequesterMap = remember { mutableMapOf<MediaCategory, FocusRequester>() }
            val cardsRequesterMap = remember { mutableMapOf<MediaCategory, FocusRequester>() }
            val seeAllRequesters = activeRows.map { seeAllRequesterMap.getOrPut(it.category) { FocusRequester() } }
            val cardsRequesters = activeRows.map { cardsRequesterMap.getOrPut(it.category) { FocusRequester() } }

            val target = state.lastFocusTarget
            var didRequestInitialHeroFocus by remember { mutableStateOf(false) }
            LaunchedEffect(state.pendingRestore, target, heroItems.isNotEmpty()) {
                if (state.pendingRestore && target is FocusTarget.Hero && heroItems.isNotEmpty()) {
                    withFrameNanos {}
                    withFrameNanos {}
                    runCatching { heroFocusRequester.requestFocus() }
                    state.pendingRestore = false
                    didRequestInitialHeroFocus = true
                } else if (!didRequestInitialHeroFocus && !state.pendingRestore && target == null && heroItems.isNotEmpty()) {
                    withFrameNanos {}
                    withFrameNanos {}
                    runCatching { heroFocusRequester.requestFocus() }
                    didRequestInitialHeroFocus = true
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val heroHeight = (maxWidth * 9f / 16f).coerceIn(370.dp, maxHeight)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                ) {
                    // Top Hero Carousel (full 16:9 banner image on the home screen)
                    if (heroItems.isNotEmpty()) {
                        var isHeroPlayFocused by remember { mutableStateOf(false) }

                        LaunchedEffect(isHeroPlayFocused) {
                            if (!isHeroPlayFocused) return@LaunchedEffect
                            // Match the same smooth scroll-to-top whether entering from above or below
                            withFrameNanos {}
                            withFrameNanos {}
                            if (scrollState.value > 0) {
                                scrollState.animateScrollTo(0)
                            }
                            delay(150)
                            if (isHeroPlayFocused && scrollState.value > 0) {
                                scrollState.animateScrollTo(0)
                            }
                        }

                        HeroCarouselBanner(
                            items = heroItems,
                            initialPage = state.lastHeroPage,
                            onPageChanged = { page -> state.lastHeroPage = page },
                            onPlayFocusChanged = { focused -> isHeroPlayFocused = focused },
                            bannerHeight = heroHeight,
                            playFocusRequester = heroFocusRequester,
                            onPlayClick = { selectedHero ->
                                state.lastFocusTarget = FocusTarget.Hero
                                onPlayItem(selectedHero)
                            },
                            downFocusRequester = if (continueWatching.isNotEmpty()) cwFocusRequester else cardsRequesters.firstOrNull()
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
                        downFocusRequester = cardsRequesters.firstOrNull(),
                        listState = state.cwListState,
                        restoreFocusItemId = cwTargetId,
                        pendingRestore = state.pendingRestore && cwTargetId != null,
                        onFocusRestored = { state.pendingRestore = false }
                    )
                }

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
                        upFromCardsFocusRequester = cardsRequesters.getOrNull(index - 1) ?: if (continueWatching.isNotEmpty()) cwFocusRequester else if (heroItems.isNotEmpty()) heroFocusRequester else null,
                        downFromCardsFocusRequester = cardsRequesters.getOrNull(index + 1),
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
}

private data class HomeRowSpec(
    val category: MediaCategory,
    val title: String,
    val subtitle: String,
    val items: List<TmdbItem>,
    val icon: ImageVector,
    val iconTint: Color
)
