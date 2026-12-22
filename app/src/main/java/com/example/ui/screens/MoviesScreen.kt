package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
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
import com.example.ui.components.HeroBanner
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
                val d1 = async { repository.getNowPlayingMovies() }
                val d2 = async { repository.getPopularMovies() }
                val d3 = async { repository.getExclusiveStreamingMovies() }
                val d4 = async { repository.getNetflixMovies() }
                val d5 = async { repository.getAmazonPrimeMovies() }

                val r1 = d1.await()
                val r2 = d2.await()
                val r3 = d3.await()
                val r4 = d4.await()
                val r5 = d5.await()

                state.nowPlayingMovies = r1.getOrDefault(emptyList())
                state.popularMovies = r2.getOrDefault(emptyList())
                state.exclusiveMovies = r3.getOrDefault(emptyList())
                state.netflixMovies = r4.getOrDefault(emptyList())
                state.amazonMovies = r5.getOrDefault(emptyList())

                val anyLoaded = state.nowPlayingMovies.isNotEmpty() || state.popularMovies.isNotEmpty() ||
                    state.exclusiveMovies.isNotEmpty() || state.netflixMovies.isNotEmpty() || state.amazonMovies.isNotEmpty()
                if (anyLoaded) {
                    state.hasLoadedOnce = true
                } else {
                    val firstFailure = listOf(r1, r2, r3, r4, r5).firstNotNullOfOrNull { it.exceptionOrNull() }
                    errorMessage = firstFailure?.localizedMessage ?: "تعذر تحميل قائمة الأفلام، يرجى إعادة المحاولة"
                }
            }
        } catch (e: Exception) {
            errorMessage = e.localizedMessage ?: "حدث خطأ أثناء تحميل الأفلام"
        } finally {
            isLoading = false
        }
    }

    val heroItem = state.popularMovies.firstOrNull { it.backdropPath != null } ?: state.nowPlayingMovies.firstOrNull()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaBlack)
            .testTag("movies_screen")
    ) {
        if (isLoading && heroItem == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CinemaGold)
            }
        } else if (errorMessage != null && heroItem == null) {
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
                MovieRowSpec(MediaCategory.NOW_PLAYING_MOVIES, "يعرض حالياً في السينما", "أحدث وأقوى الأفلام في شباك التذاكر", state.nowPlayingMovies, Icons.Default.PlayCircle, CinemaRed),
                MovieRowSpec(MediaCategory.POPULAR_MOVIES, "أفلام شائعة", "الأعلى طلباً ومتابعة عالمياً", state.popularMovies, Icons.Default.TrendingUp, CinemaGold),
                MovieRowSpec(MediaCategory.EXCLUSIVE_MOVIES, "أفلام حصرية على منصات البث", "إصدارات جديدة للشاشات المنزلية", state.exclusiveMovies, Icons.Default.Stream, CinemaCyan),
                MovieRowSpec(MediaCategory.NETFLIX_MOVIES, "أفلام نتفليكس الحصرية", "مكتبة نتفليكس المختارة", state.netflixMovies, Icons.Default.Movie, NetflixRed),
                MovieRowSpec(MediaCategory.AMAZON_MOVIES, "أفلام أمازون برايم", "أفلام Prime Video الحصرية", state.amazonMovies, Icons.Default.VideoLibrary, AmazonBlue)
            ).filter { it.items.isNotEmpty() }

            val heroPlayRequester = remember { FocusRequester() }
            val heroServersRequester = remember { FocusRequester() }
            val heroDetailsRequester = remember { FocusRequester() }
            val heroFavRequester = remember { FocusRequester() }
            val seeAllRequesters = remember(activeRows.size) { List(activeRows.size) { FocusRequester() } }
            val cardsRequesters = remember(activeRows.size) { List(activeRows.size) { FocusRequester() } }

            val target = state.lastFocusTarget
            LaunchedEffect(state.pendingRestore, target, heroItem != null) {
                if (state.pendingRestore && target is FocusTarget.HeroAction && heroItem != null) {
                    withFrameNanos {}
                    withFrameNanos {}
                    val req = when (target.actionKey) {
                        "servers" -> heroServersRequester
                        "details" -> heroDetailsRequester
                        "fav" -> heroFavRequester
                        else -> heroPlayRequester
                    }
                    runCatching { req.requestFocus() }
                    state.pendingRestore = false
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(state.scrollState)
            ) {
                if (heroItem != null) {
                    HeroBanner(
                        item = heroItem,
                        isFavorite = isFavorite(heroItem.id),
                        onPlayClick = {
                            state.lastFocusTarget = FocusTarget.HeroAction("play")
                            onPlayItem(heroItem)
                        },
                        onDetailsClick = {
                            state.lastFocusTarget = FocusTarget.HeroAction("details")
                            onItemClick(heroItem)
                        },
                        onServerClick = {
                            state.lastFocusTarget = FocusTarget.HeroAction("servers")
                            onServerClick(heroItem)
                        },
                        onFavoriteToggle = {
                            state.lastFocusTarget = FocusTarget.HeroAction("fav")
                            onToggleFavorite(heroItem)
                        },
                        downFocusRequester = cardsRequesters.firstOrNull(),
                        playFocusRequester = heroPlayRequester,
                        serversFocusRequester = heroServersRequester,
                        detailsFocusRequester = heroDetailsRequester,
                        favoriteFocusRequester = heroFavRequester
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
                        upFromCardsFocusRequester = if (index > 0) cardsRequesters[index - 1] else heroPlayRequester,
                        downFromCardsFocusRequester = if (index < activeRows.lastIndex) cardsRequesters[index + 1] else null,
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

private data class MovieRowSpec(
    val category: MediaCategory,
    val title: String,
    val subtitle: String,
    val items: List<TmdbItem>,
    val icon: ImageVector,
    val iconTint: Color
)
