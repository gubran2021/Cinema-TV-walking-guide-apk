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
    modifier: Modifier = Modifier
) {
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reloadTrigger by remember { mutableStateOf(0) }
    var nowPlayingMovies by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var popularMovies by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var exclusiveMovies by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var netflixMovies by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var amazonMovies by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }

    LaunchedEffect(reloadTrigger) {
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

                nowPlayingMovies = r1.getOrDefault(emptyList())
                popularMovies = r2.getOrDefault(emptyList())
                exclusiveMovies = r3.getOrDefault(emptyList())
                netflixMovies = r4.getOrDefault(emptyList())
                amazonMovies = r5.getOrDefault(emptyList())

                val anyLoaded = nowPlayingMovies.isNotEmpty() || popularMovies.isNotEmpty() ||
                    exclusiveMovies.isNotEmpty() || netflixMovies.isNotEmpty() || amazonMovies.isNotEmpty()
                if (!anyLoaded) {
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

    val heroItem = popularMovies.firstOrNull { it.backdropPath != null } ?: nowPlayingMovies.firstOrNull()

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
                MovieRowSpec(MediaCategory.NOW_PLAYING_MOVIES, "يعرض حالياً في السينما", "أحدث وأقوى الأفلام في شباك التذاكر", nowPlayingMovies, Icons.Default.PlayCircle, CinemaRed),
                MovieRowSpec(MediaCategory.POPULAR_MOVIES, "أفلام شائعة", "الأعلى طلباً ومتابعة عالمياً", popularMovies, Icons.Default.TrendingUp, CinemaGold),
                MovieRowSpec(MediaCategory.EXCLUSIVE_MOVIES, "أفلام حصرية على منصات البث", "إصدارات جديدة للشاشات المنزلية", exclusiveMovies, Icons.Default.Stream, CinemaCyan),
                MovieRowSpec(MediaCategory.NETFLIX_MOVIES, "أفلام نتفليكس الحصرية", "مكتبة نتفليكس المختارة", netflixMovies, Icons.Default.Movie, NetflixRed),
                MovieRowSpec(MediaCategory.AMAZON_MOVIES, "أفلام أمازون برايم", "أفلام Prime Video الحصرية", amazonMovies, Icons.Default.VideoLibrary, AmazonBlue)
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

private data class MovieRowSpec(
    val category: MediaCategory,
    val title: String,
    val subtitle: String,
    val items: List<TmdbItem>,
    val icon: ImageVector,
    val iconTint: Color
)
