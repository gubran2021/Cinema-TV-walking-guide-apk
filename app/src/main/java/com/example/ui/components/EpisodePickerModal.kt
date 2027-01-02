package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.model.TvDetails
import com.example.data.model.TvEpisode
import com.example.data.repository.TmdbRepository
import com.example.ui.theme.CinemaDark
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite

@Composable
fun EpisodePickerModal(
    tvDetails: TvDetails,
    currentSeason: Int,
    currentEpisode: Int,
    repository: TmdbRepository,
    onSelectEpisode: (season: Int, episode: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedSeasonNum by remember { mutableIntStateOf(currentSeason) }
    var episodes by remember { mutableStateOf<List<TvEpisode>>(emptyList()) }
    var isLoadingEpisodes by remember { mutableStateOf(false) }

    // Use actual positive season numbers from TMDB when available, falling back to 1..numberOfSeasons
    val availableSeasonNumbers = remember(tvDetails.seasons, tvDetails.numberOfSeasons) {
        val realSeasons = tvDetails.seasons
            .filter { it.seasonNumber > 0 && it.episodeCount > 0 }
            .map { it.seasonNumber }
            .distinct()
            .sorted()
        realSeasons.ifEmpty { (1..maxOf(1, tvDetails.numberOfSeasons)).toList() }
    }

    LaunchedEffect(selectedSeasonNum) {
        isLoadingEpisodes = true
        val result = repository.getSeasonDetails(tvDetails.id, selectedSeasonNum)
        episodes = result.getOrNull()?.episodes ?: run {
            // Fallback generation if season details endpoint returns empty
            val epCount = tvDetails.seasons.find { it.seasonNumber == selectedSeasonNum }?.episodeCount ?: 10
            (1..maxOf(1, epCount)).map { epNum ->
                TvEpisode(
                    id = epNum,
                    episodeNumber = epNum,
                    seasonNumber = selectedSeasonNum,
                    name = "الحلقة $epNum",
                    overview = "حلقة رقم $epNum من الموسم $selectedSeasonNum"
                )
            }
        }
        isLoadingEpisodes = false
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .padding(12.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CinemaDark),
            border = androidx.compose.foundation.BorderStroke(1.dp, CinemaGold.copy(alpha = 0.4f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Tv,
                        contentDescription = null,
                        tint = CinemaGold,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "الحلقات والمواسم - ${tvDetails.displayTitle}",
                        color = TextWhite,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = TextGray
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Seasons Row
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(availableSeasonNumbers, key = { it }) { seasonNum ->
                        val isSeasonSelected = seasonNum == selectedSeasonNum
                        var isFocused by remember { mutableStateOf(false) }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSeasonSelected) CinemaRed else CinemaSurface)
                                .border(
                                    width = 1.dp,
                                    color = if (isFocused) FocusBorderGlow else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .onFocusChanged { isFocused = it.isFocused }
                                .focusable()
                                .clickable { selectedSeasonNum = seasonNum }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("season_tab_$seasonNum"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "الموسم $seasonNum",
                                color = TextWhite,
                                fontSize = 13.sp,
                                fontWeight = if (isSeasonSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Episodes list
                if (isLoadingEpisodes) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = CinemaGold)
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                    ) {
                        items(episodes, key = { "${it.seasonNumber}_${it.episodeNumber}" }) { ep ->
                            val isPlaying = selectedSeasonNum == currentSeason && ep.episodeNumber == currentEpisode
                            var isFocused by remember { mutableStateOf(false) }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isPlaying) CinemaSurfaceVariant else CinemaSurface)
                                    .border(
                                        width = 1.5.dp,
                                        color = when {
                                            isFocused -> FocusBorderGlow
                                            isPlaying -> CinemaGold
                                            else -> Color.Transparent
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .onFocusChanged { isFocused = it.isFocused }
                                    .focusable()
                                    .clickable {
                                        onSelectEpisode(selectedSeasonNum, ep.episodeNumber)
                                        onDismiss()
                                    }
                                    .padding(10.dp)
                                    .testTag("episode_item_${ep.episodeNumber}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    // Thumbnail or Episode Number Badge
                                    if (!ep.stillUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = ep.stillUrl,
                                            contentDescription = ep.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(width = 80.dp, height = 48.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(if (isPlaying) CinemaRed else CinemaDark),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${ep.episodeNumber}",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ep.name?.takeIf { it.isNotBlank() } ?: "الحلقة ${ep.episodeNumber}",
                                            color = TextWhite,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!ep.overview.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = ep.overview,
                                                color = TextGray,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Icon(
                                        imageVector = Icons.Default.PlayCircle,
                                        contentDescription = "Play",
                                        tint = if (isPlaying) CinemaGold else TextGray,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
