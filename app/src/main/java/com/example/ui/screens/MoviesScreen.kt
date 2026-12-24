package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Stream
import androidx.compose.material.icons.filled.TrendingUp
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
import com.example.ui.components.MediaRow
import com.example.ui.state.FocusTarget
import com.example.ui.state.MoviesScreenState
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
fun MoviesScreen(
    repository: TmdbRepository,
    onItemClick: (TmdbItem) -> Unit,
    onPlayItem: (TmdbItem) -> Unit,
    onServerClick: (TmdbItem) -> Unit,
    isFavorite: (Int) -> Boolean,
    onToggleFavorite: (TmdbItem) -> Unit,
    onSeeAllClick: (MediaCategory, String, List<TmdbItem>) -> Unit = { _, _, _ -> },
    state: MoviesScreenState = remember { MoviesScreenState() },
    modifier: Modifier = Modifier
) {
    var isLoading by remember { mutableStateOf(!state.hasLoadedOnce) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reloadTrigger by remember { mutableStateOf(0) }

    LaunchedEffect(reloadTrigger) {
        if (state.hasLoadedOnce && reloadTrigger == 0) return@LaunchedEffect
        isLoading = true
        errorMessage = null
        try {
            coroutineScope {
                val dNewStreaming = async { repository.getNewOnStreamingMovies() }
                val dNowPlaying = async { repository.getNowPlayingMovies() }
                val dPopular = async { repository.getPopularMovies() }
                val dExclusive = async { repository.getExclusiveStreamingMovies() }
                val dNetflix = async { repository.getNetflixMovies() }
                val dAmazon = async { repository.getAmazonPrimeMovies() }

                val rNewStreaming = dNewStreaming.await()
                val rNowPlaying = dNowPlaying.await()
                val rPopular = dPopular.await()
                val rExclusive = dExclusive.await()
                val rNetflix = dNetflix.await()
                val rAmazon = dAmazon.await()

                state.newOnStreamingMovies = rNewStreaming.getOrDefault(emptyList())
                state.nowPlayingMovies = rNowPlaying.getOrDefault(emptyList())
                state.popularMovies = rPopular.getOrDefault(emptyList())
                state.exclusiveMovies = rExclusive.getOrDefault(emptyList())
                state.netflixMovies = rNetflix.getOrDefault(emptyList())
                state.amazonMovies = rAmazon.getOrDefault(emptyList())

                val anyLoaded = state.newOnStreamingMovies.isNotEmpty() ||
                    state.nowPlayingMovies.isNotEmpty() ||
                    state.popularMovies.isNotEmpty() ||
                    state.exclusiveMovies.isNotEmpty() ||
                    state.netflixMovies.isNotEmpty() ||
                    state.amazonMovies.isNotEmpty()

                if (anyLoaded) {
                    state.hasLoadedOnce = true
                } else {
                    val firstFailure = listOf(
                        rNewStreaming, rNowPlaying, rPopular, rExclusive, rNetflix, rAmazon
                    ).firstNotNullOfOrNull { it.exceptionOrNull() }
                    errorMessage = firstFailure?.localizedMessage ?: "تعذر تحميل قائمة الأفلام، يرجى إعادة المحاولة"
                }
            }
        } catch (e: Exception) {
            errorMessage = e.localizedMessage ?: "حدث خطأ أثناء تحميل الأفلام"
        } finally {
            isLoading = false
        }
    }

    val hasAnyMovies = state.newOnStreamingMovies.isNotEmpty() ||
        state.nowPlayingMovies.isNotEmpty() ||
        state.popularMovies.isNotEmpty() ||
        state.exclusiveMovies.isNotEmpty() ||
        state.netflixMovies.isNotEmpty() ||
        state.amazonMovies.isNotEmpty()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaBlack)
            .testTag("movies_screen")
    ) {
        if (isLoading && !hasAnyMovies) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = CinemaGold)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = "جاري تحميل أحدث الأفلام...", color = TextGray, fontSize = 13.sp)
                }
            }
        } else if (errorMessage != null && !hasAnyMovies) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = errorMessage ?: "", color = CinemaRed, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { reloadTrigger++ },
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                        modifier = Modifier.testTag("movies_retry_button")
                    ) {
                        Text("إعادة المحاولة")
                    }
                }
            }
        } else {
            val activeRows = listOf(
                MovieRowSpec(MediaCategory.NEW_ON_STREAMING_MOVIES, "جديد على منصات البث", "أحدث الأفلام المتاحة للبث الرقمي", state.newOnStreamingMovies, Icons.Default.NewReleases, CinemaCyan),
                MovieRowSpec(MediaCategory.NOW_PLAYING_MOVIES, "يعرض حالياً", "أحدث الإصدارات في صالات السينما", state.nowPlayingMovies, Icons.Default.PlayCircle, CinemaRed),
                MovieRowSpec(MediaCategory.POPULAR_MOVIES, "أفلام شائعة", "الأكثر مشاهدة وتفضيلاً هذا الأسبوع", state.popularMovies, Icons.Default.TrendingUp, CinemaGold),
                MovieRowSpec(MediaCategory.EXCLUSIVE_MOVIES, "أفلام حصرية", "جديدة ومتاحة حصرياً على منصات البث", state.exclusiveMovies, Icons.Default.Stream, CinemaCyan),
                MovieRowSpec(MediaCategory.NETFLIX_MOVIES, "أفلام نتفليكس", "أحدث إنتاجات ومكتبة Netflix المميزة", state.netflixMovies, Icons.Default.Movie, NetflixRed),
                MovieRowSpec(MediaCategory.AMAZON_MOVIES, "أفلام أمازون", "أفضل إصدارات Amazon Prime Video", state.amazonMovies, Icons.Default.VideoLibrary, AmazonBlue)
            ).filter { it.items.isNotEmpty() }

            val seeAllRequesterMap = remember { mutableMapOf<MediaCategory, FocusRequester>() }
            val cardsRequesterMap = remember { mutableMapOf<MediaCategory, FocusRequester>() }
            val seeAllRequesters = activeRows.map { seeAllRequesterMap.getOrPut(it.category) { FocusRequester() } }
            val cardsRequesters = activeRows.map { cardsRequesterMap.getOrPut(it.category) { FocusRequester() } }
            val target = state.lastFocusTarget

            LazyColumn(
                state = state.listState,
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "movies_top_spacer") {
                    Spacer(modifier = Modifier.height(12.dp))
                }

                itemsIndexed(
                    items = activeRows,
                    key = { _, row -> row.category.name }
                ) { index, row ->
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
                        upFromCardsFocusRequester = cardsRequesters.getOrNull(index - 1),
                        downFromCardsFocusRequester = cardsRequesters.getOrNull(index + 1),
                        listState = state.rowListState(row.category),
                        restoreFocusItemId = rowCardTargetId,
                        restoreSeeAll = rowSeeAllTarget,
                        pendingRestore = state.pendingRestore && (rowCardTargetId != null || rowSeeAllTarget),
                        onFocusRestored = { state.pendingRestore = false }
                    )
                }

                item(key = "movies_bottom_spacer") {
                    Spacer(modifier = Modifier.height(48.dp))
                }
            }
        }
    }
}

private data class MovieRowSpec(
    val category: MediaCategory,
    val title: String,
    val subtitle: String,
    val items: List<TmdbItem>,
    val icon: ImageVector,
    val iconTint: Color
)
