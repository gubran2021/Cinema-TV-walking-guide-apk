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
import com.example.ui.theme.AmazonBlue
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.NetflixRed
import com.example.ui.theme.TextGray
import kotlinx.coroutines.async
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
    continueWatching: List<HistoryItem> = emptyList(),
    onContinueWatchingClick: (HistoryItem) -> Unit = {},
    onRemoveContinueWatching: (HistoryItem) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reloadTrigger by remember { mutableStateOf(0) }

    // Categories states
    var nowPlayingMovies by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var popularMovies by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var exclusiveMovies by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var netflixMovies by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var amazonMovies by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var airingTodayTv by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var newSeriesTv by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var popularTv by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var topRatedTv by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }

    val heroItems = remember(nowPlayingMovies) {
        val withBackdrop = nowPlayingMovies.filter { !it.backdropPath.isNullOrBlank() }
        (if (withBackdrop.isNotEmpty()) withBackdrop else nowPlayingMovies).take(5)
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

                nowPlayingMovies = rNowPlaying.getOrDefault(emptyList())
                popularMovies = rPopularM.getOrDefault(emptyList())
                exclusiveMovies = rExclusiveM.getOrDefault(emptyList())
                netflixMovies = rNetflixM.getOrDefault(emptyList())
                amazonMovies = rAmazonM.getOrDefault(emptyList())
                airingTodayTv = rAiringTv.getOrDefault(emptyList())
                newSeriesTv = rNewTv.getOrDefault(emptyList())
                popularTv = rPopularTv.getOrDefault(emptyList())
                topRatedTv = rTopTv.getOrDefault(emptyList())

                val anyLoaded = nowPlayingMovies.isNotEmpty() || popularMovies.isNotEmpty() ||
                    exclusiveMovies.isNotEmpty() || netflixMovies.isNotEmpty() ||
                    amazonMovies.isNotEmpty() || airingTodayTv.isNotEmpty() ||
                    newSeriesTv.isNotEmpty() || popularTv.isNotEmpty() || topRatedTv.isNotEmpty()

                if (!anyLoaded) {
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
        loadAllData()
    }

    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaBlack)
            .testTag("home_screen")
    ) {
        if (isLoading && heroItems.isEmpty() && popularMovies.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = CinemaGold)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = "جاري تحميل أحدث الأفلام والمسلسلات...", color = TextGray, fontSize = 13.sp)
                }
            }
        } else if (errorMessage != null && heroItems.isEmpty() && popularMovies.isEmpty()) {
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
                HomeRowSpec(MediaCategory.NOW_PLAYING_MOVIES, "يعرض حالياً", "أحدث الإصدارات في صالات السينما", nowPlayingMovies, Icons.Default.PlayCircle, CinemaRed),
                HomeRowSpec(MediaCategory.POPULAR_MOVIES, "أفلام شائعة", "الأكثر مشاهدة وتفضيلاً هذا الأسبوع", popularMovies, Icons.Default.TrendingUp, CinemaGold),
                HomeRowSpec(MediaCategory.EXCLUSIVE_MOVIES, "أفلام حصرية", "جديدة ومتاحة حصرياً على منصات البث", exclusiveMovies, Icons.Default.Stream, CinemaCyan),
                HomeRowSpec(MediaCategory.NETFLIX_MOVIES, "أفلام نتفليكس", "أحدث إنتاجات ومكتبة Netflix المميزة", netflixMovies, Icons.Default.Movie, NetflixRed),
                HomeRowSpec(MediaCategory.AMAZON_MOVIES, "أفلام أمازون", "أفضل إصدارات Amazon Prime Video", amazonMovies, Icons.Default.VideoLibrary, AmazonBlue),
                HomeRowSpec(MediaCategory.AIRING_TODAY_TV, "مسلسلات تعرض اليوم", "حلقات جديدة تبث اليوم مباشرة", airingTodayTv, Icons.Default.LiveTv, CinemaGold),
                HomeRowSpec(MediaCategory.NEW_SERIES_TV, "مسلسلات جديدة", "أحدث المسلسلات التي بدأت حديثاً", newSeriesTv, Icons.Default.NewReleases, CinemaRed),
                HomeRowSpec(MediaCategory.POPULAR_TV, "مسلسلات شائعة", "المسلسلات الأكثر متابعة وتفاعلاً", popularTv, Icons.Default.Tv, CinemaCyan),
                HomeRowSpec(MediaCategory.TOP_RATED_TV, "مسلسلات الأعلى تقييماً", "تقييمات نقدية وجماهيرية استثنائية", topRatedTv, Icons.Default.Star, CinemaGold)
            ).filter { it.items.isNotEmpty() }

            val cwFocusRequester = remember { FocusRequester() }
            val seeAllRequesters = remember(activeRows.size) { List(activeRows.size) { FocusRequester() } }
            val cardsRequesters = remember(activeRows.size) { List(activeRows.size) { FocusRequester() } }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                // Top Hero Carousel (first 5 Now Playing movies, Watch Now only)
                if (heroItems.isNotEmpty()) {
                    HeroCarouselBanner(
                        items = heroItems,
                        onPlayClick = { selectedHero -> onPlayItem(selectedHero) },
                        downFocusRequester = if (continueWatching.isNotEmpty()) cwFocusRequester else seeAllRequesters.firstOrNull()
                    )
                }

                // Netflix-style Continue Watching row
                if (continueWatching.isNotEmpty()) {
                    ContinueWatchingRow(
                        items = continueWatching,
                        onItemClick = onContinueWatchingClick,
                        onRemoveClick = onRemoveContinueWatching,
                        cardsFocusRequester = cwFocusRequester,
                        downFocusRequester = seeAllRequesters.firstOrNull()
                    )
                }

                activeRows.forEachIndexed { index, row ->
                    MediaRow(
                        title = row.title,
                        subtitle = row.subtitle,
                        items = row.items,
                        onItemClick = onItemClick,
                        icon = row.icon,
                        iconTint = row.iconTint,
                        onSeeAllClick = {
                            onSeeAllClick(row.category, row.title, row.items)
                        },
                        seeAllFocusRequester = seeAllRequesters[index],
                        cardsFocusRequester = cardsRequesters[index],
                        upFromSeeAllFocusRequester = if (index > 0) cardsRequesters[index - 1] else null,
                        downFromCardsFocusRequester = if (index < activeRows.lastIndex) seeAllRequesters[index + 1] else null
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
