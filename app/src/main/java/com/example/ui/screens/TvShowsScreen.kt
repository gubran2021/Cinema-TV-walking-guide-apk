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
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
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
import com.example.ui.state.TvShowsScreenState
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.TextGray
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

@Composable
fun TvShowsScreen(
    repository: TmdbRepository,
    onItemClick: (TmdbItem) -> Unit,
    onPlayItem: (TmdbItem) -> Unit,
    onServerClick: (TmdbItem) -> Unit,
    isFavorite: (Int) -> Boolean,
    onToggleFavorite: (TmdbItem) -> Unit,
    onSeeAllClick: (MediaCategory, String, List<TmdbItem>) -> Unit = { _, _, _ -> },
    state: TvShowsScreenState = remember { TvShowsScreenState() },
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
                val dLatestAnimeTv = async { repository.getLatestAnimeTv() }
                val dNewStreaming = async { repository.getNewOnStreamingTv() }
                val dAiringToday = async { repository.getAiringTodayTv() }
                val dNewSeries = async { repository.getNewTvSeries() }
                val dPopular = async { repository.getPopularTv() }
                val dTopRated = async { repository.getTopRatedTv() }

                val rLatestAnimeTv = dLatestAnimeTv.await()
                val rNewStreaming = dNewStreaming.await()
                val rAiringToday = dAiringToday.await()
                val rNewSeries = dNewSeries.await()
                val rPopular = dPopular.await()
                val rTopRated = dTopRated.await()

                state.latestAnimeTv = rLatestAnimeTv.getOrDefault(emptyList())
                state.newOnStreamingTv = rNewStreaming.getOrDefault(emptyList())
                state.airingTodayTv = rAiringToday.getOrDefault(emptyList())
                state.newSeriesTv = rNewSeries.getOrDefault(emptyList())
                state.popularTv = rPopular.getOrDefault(emptyList())
                state.topRatedTv = rTopRated.getOrDefault(emptyList())

                val anyLoaded = state.latestAnimeTv.isNotEmpty() ||
                    state.newOnStreamingTv.isNotEmpty() ||
                    state.airingTodayTv.isNotEmpty() ||
                    state.newSeriesTv.isNotEmpty() ||
                    state.popularTv.isNotEmpty() ||
                    state.topRatedTv.isNotEmpty()

                if (anyLoaded) {
                    state.hasLoadedOnce = true
                } else {
                    val firstFailure = listOf(
                        rLatestAnimeTv, rNewStreaming, rAiringToday, rNewSeries, rPopular, rTopRated
                    ).firstNotNullOfOrNull { it.exceptionOrNull() }
                    errorMessage = firstFailure?.localizedMessage ?: "تعذر تحميل قائمة المسلسلات، يرجى إعادة المحاولة"
                }
            }
        } catch (e: Exception) {
            errorMessage = e.localizedMessage ?: "حدث خطأ أثناء تحميل المسلسلات"
        } finally {
            isLoading = false
        }
    }

    val hasAnyTv = state.newOnStreamingTv.isNotEmpty() ||
        state.airingTodayTv.isNotEmpty() ||
        state.newSeriesTv.isNotEmpty() ||
        state.popularTv.isNotEmpty() ||
        state.topRatedTv.isNotEmpty()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaBlack)
            .testTag("tv_shows_screen")
    ) {
        if (isLoading && !hasAnyTv) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = CinemaGold)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = "جاري تحميل أحدث المسلسلات...", color = TextGray, fontSize = 13.sp)
                }
            }
        } else if (errorMessage != null && !hasAnyTv) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = errorMessage ?: "", color = CinemaRed, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { reloadTrigger++ },
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                        modifier = Modifier.testTag("tv_shows_retry_button")
                    ) {
                        Text("إعادة المحاولة")
                    }
                }
            }
        } else {
            val activeRows = listOf(
                TvRowSpec(MediaCategory.NEW_ON_STREAMING_TV, "مسلسلات جديدة على منصات البث", "أحدث المسلسلات المتاحة للبث الرقمي", state.newOnStreamingTv, Icons.Default.NewReleases, CinemaCyan),
                TvRowSpec(MediaCategory.AIRING_TODAY_TV, "مسلسلات تعرض اليوم", "حلقات جديدة تبث اليوم مباشرة", state.airingTodayTv, Icons.Default.LiveTv, CinemaGold),
                TvRowSpec(MediaCategory.NEW_SERIES_TV, "مسلسلات جديدة", "أحدث المسلسلات التي بدأت حديثاً", state.newSeriesTv, Icons.Default.NewReleases, CinemaRed),
                TvRowSpec(MediaCategory.POPULAR_TV, "مسلسلات شائعة", "المسلسلات الأكثر متابعة وتفاعلاً", state.popularTv, Icons.Default.Tv, CinemaCyan),
                TvRowSpec(MediaCategory.TOP_RATED_TV, "مسلسلات الأعلى تقييماً", "تقييمات نقدية وجماهيرية استثنائية", state.topRatedTv, Icons.Default.Star, CinemaGold),
                TvRowSpec(MediaCategory.LATEST_ANIME_TV, "مسلسلات أنيمي", "آخر مسلسلات الأنمي والأعلى تقييماً", state.latestAnimeTv, Icons.Default.NewReleases, CinemaGold)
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
                item(key = "tv_top_spacer") {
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

                item(key = "tv_bottom_spacer") {
                    Spacer(modifier = Modifier.height(48.dp))
                }
            }
        }
    }
}

private data class TvRowSpec(
    val category: MediaCategory,
    val title: String,
    val subtitle: String,
    val items: List<TmdbItem>,
    val icon: ImageVector,
    val iconTint: Color
)
