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
import com.example.ui.components.HeroBanner
import com.example.ui.components.MediaRow
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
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
    modifier: Modifier = Modifier
) {
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reloadTrigger by remember { mutableStateOf(0) }
    var airingTodayTv by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var newSeriesTv by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var popularTv by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var topRatedTv by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }

    LaunchedEffect(reloadTrigger) {
        isLoading = true
        errorMessage = null
        try {
            coroutineScope {
                val d1 = async { repository.getAiringTodayTv() }
                val d2 = async { repository.getNewTvSeries() }
                val d3 = async { repository.getPopularTv() }
                val d4 = async { repository.getTopRatedTv() }

                val r1 = d1.await()
                val r2 = d2.await()
                val r3 = d3.await()
                val r4 = d4.await()

                airingTodayTv = r1.getOrDefault(emptyList())
                newSeriesTv = r2.getOrDefault(emptyList())
                popularTv = r3.getOrDefault(emptyList())
                topRatedTv = r4.getOrDefault(emptyList())

                val anyLoaded = airingTodayTv.isNotEmpty() || newSeriesTv.isNotEmpty() ||
                    popularTv.isNotEmpty() || topRatedTv.isNotEmpty()
                if (!anyLoaded) {
                    val firstFailure = listOf(r1, r2, r3, r4).firstNotNullOfOrNull { it.exceptionOrNull() }
                    errorMessage = firstFailure?.localizedMessage ?: "تعذر تحميل قائمة المسلسلات، يرجى إعادة المحاولة"
                }
            }
        } catch (e: Exception) {
            errorMessage = e.localizedMessage ?: "حدث خطأ أثناء تحميل المسلسلات"
        } finally {
            isLoading = false
        }
    }

    val heroItem = popularTv.firstOrNull { it.backdropPath != null } ?: airingTodayTv.firstOrNull()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaBlack)
            .testTag("tv_shows_screen")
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
                TvRowSpec(MediaCategory.AIRING_TODAY_TV, "مسلسلات تعرض اليوم", "حلقات جديدة تعرض اليوم على الشاشات", airingTodayTv, Icons.Default.LiveTv, CinemaGold),
                TvRowSpec(MediaCategory.NEW_SERIES_TV, "مسلسلات جديدة", "إنتاجات ومواسم أولى جديدة", newSeriesTv, Icons.Default.NewReleases, CinemaRed),
                TvRowSpec(MediaCategory.POPULAR_TV, "مسلسلات شائعة", "المسلسلات الأكثر شعبية ومتابعة", popularTv, Icons.Default.Tv, CinemaCyan),
                TvRowSpec(MediaCategory.TOP_RATED_TV, "مسلسلات الأعلى تقييماً", "روائع الدراما التلفزيونية العالمية", topRatedTv, Icons.Default.Star, CinemaGold)
            ).filter { it.items.isNotEmpty() }

            val seeAllRequesters = remember(activeRows.size) { List(activeRows.size) { FocusRequester() } }
            val cardsRequesters = remember(activeRows.size) { List(activeRows.size) { FocusRequester() } }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                if (heroItem != null) {
                    HeroBanner(
                        item = heroItem,
                        isFavorite = isFavorite(heroItem.id),
                        onPlayClick = { onPlayItem(heroItem) },
                        onDetailsClick = { onItemClick(heroItem) },
                        onServerClick = { onServerClick(heroItem) },
                        onFavoriteToggle = { onToggleFavorite(heroItem) },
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

private data class TvRowSpec(
    val category: MediaCategory,
    val title: String,
    val subtitle: String,
    val items: List<TmdbItem>,
    val icon: ImageVector,
    val iconTint: Color
)
