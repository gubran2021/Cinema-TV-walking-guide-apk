package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.extractor.StreamExtractor
import com.example.data.model.MovieDetails
import com.example.data.model.PlayerEpisodeRef
import com.example.data.model.StreamServer
import com.example.data.model.TmdbItem
import com.example.data.model.TvDetails
import com.example.data.repository.TmdbRepository
import com.example.ui.components.EpisodePickerModal
import com.example.ui.components.MediaRow
import com.example.ui.components.NavigationSoundPlayer
import com.example.ui.components.ServerPickerModal
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaDark
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite

@Composable
fun MediaDetailsScreen(
    item: TmdbItem,
    isFavorite: Boolean,
    repository: TmdbRepository,
    favoriteServerId: String? = null,
    onSaveFavoriteServer: (StreamServer) -> Unit = {},
    onBack: () -> Unit,
    onPlay: (season: Int, episode: Int, serverId: String?, episodes: List<PlayerEpisodeRef>) -> Unit,
    onToggleFavorite: () -> Unit,
    onItemClick: (TmdbItem) -> Unit,
    isVisible: Boolean = true
) {
    val context = LocalContext.current
    val cachedMovie = remember(item.id, item.isTvShow) {
        if (!item.isTvShow) repository.getCachedMovieDetails(item.id) else null
    }
    val cachedTv = remember(item.id, item.isTvShow) {
        if (item.isTvShow) repository.getCachedTvDetails(item.id) else null
    }
    var movieDetails by remember(item.id) { mutableStateOf(cachedMovie) }
    var tvDetails by remember(item.id) { mutableStateOf(cachedTv) }
    var isLoading by remember(item.id) { mutableStateOf(cachedMovie == null && cachedTv == null) }

    var selectedSeason by remember(item.id) { mutableIntStateOf(1) }
    var selectedEpisode by remember(item.id) { mutableIntStateOf(1) }
    var showEpisodePicker by remember(item.id) { mutableStateOf(false) }
    var showServerPicker by remember(item.id) { mutableStateOf(false) }
    var showExtractorDialog by remember(item.id) { mutableStateOf(false) }
    var activeServer by remember(favoriteServerId) {
        mutableStateOf(StreamServer.resolvePreferredServer(favoriteServerId))
    }
    val playButtonFocusRequester = remember(item.id) { FocusRequester() }

    LaunchedEffect(isVisible, item.id) {
        if (isVisible) {
            NavigationSoundPlayer.suppressFocusMoveSound()
            withFrameNanos {}
            NavigationSoundPlayer.suppressFocusMoveSound()
            val focused = runCatching { playButtonFocusRequester.requestFocus() }.isSuccess
            if (!focused) {
                withFrameNanos {}
                NavigationSoundPlayer.suppressFocusMoveSound()
                runCatching { playButtonFocusRequester.requestFocus() }
            }
        }
    }

    LaunchedEffect(item.id) {
        if (item.isTvShow) {
            if (tvDetails == null) {
                isLoading = true
                tvDetails = repository.getTvDetails(item.id).getOrNull()
                isLoading = false
            }
        } else {
            if (movieDetails == null) {
                isLoading = true
                movieDetails = repository.getMovieDetails(item.id).getOrNull()
                isLoading = false
            }
        }
    }

    val displayTitle = movieDetails?.displayTitle ?: tvDetails?.displayTitle ?: item.displayTitle
    val backdropUrl = movieDetails?.backdropUrl ?: tvDetails?.backdropUrl ?: item.backdropUrl
    val posterUrl = movieDetails?.posterUrl ?: tvDetails?.posterUrl ?: item.posterUrl
    val overview = movieDetails?.overview ?: tvDetails?.overview ?: item.overview ?: ""
    val voteAverage = movieDetails?.voteAverage ?: tvDetails?.voteAverage ?: item.voteAverage
    val year = movieDetails?.releaseDate?.take(4) ?: tvDetails?.firstAirDate?.take(4) ?: item.year
    val genres = movieDetails?.genres ?: tvDetails?.genres ?: emptyList()
    val similarItems = remember(movieDetails, tvDetails) {
        (movieDetails?.similar?.results ?: tvDetails?.similar?.results ?: emptyList())
            .filter { it.posterPath != null }
    }

    val scrollState = remember(item.id) { androidx.compose.foundation.ScrollState(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBlack)
            .testTag("details_screen_${item.id}")
    ) {
        // Scrollable Content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            // Hero Backdrop section
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
            ) {
                if (!backdropUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = backdropUrl,
                        contentDescription = displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Gradients
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0x55090A0F),
                                    Color(0x99090A0F),
                                    CinemaBlack
                                )
                            )
                        )
                )

                // Back Button
                var isBackFocused by remember { mutableStateOf(false) }
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .padding(top = 24.dp, start = 24.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isBackFocused) CinemaGold else CinemaDark.copy(alpha = 0.8f))
                        .border(
                            width = if (isBackFocused) 2.dp else 0.dp,
                            color = if (isBackFocused) FocusBorderGlow else Color.Transparent,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .onFocusChanged { isBackFocused = it.isFocused }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = if (isBackFocused) CinemaBlack else Color.White
                    )
                }
            }

            // Info & Content Section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .offset(y = (-60).dp)
            ) {
                // Poster Card
                Box(
                    modifier = Modifier
                        .size(width = 160.dp, height = 240.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, CinemaGold.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .background(CinemaSurface)
                ) {
                    if (!posterUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = posterUrl,
                            contentDescription = displayTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(modifier = Modifier.width(24.dp))

                // Metadata Column
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 16.dp)
                ) {
                    // Title
                    Text(
                        text = displayTitle,
                        color = TextWhite,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 36.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Badges Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Rating
                        if (voteAverage != null && voteAverage > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(CinemaSurfaceVariant)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = CinemaGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = String.format("%.1f", voteAverage),
                                    color = CinemaGold,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Year
                        if (year.isNotBlank()) {
                            Text(
                                text = year,
                                color = TextGray,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        // Type / Duration
                        Text(
                            text = if (item.isTvShow) {
                                "${tvDetails?.numberOfSeasons ?: 1} مواسم"
                            } else {
                                movieDetails?.durationText ?: "فيلم"
                            },
                            color = TextGray,
                            fontSize = 13.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Genres (TV-readable from a distance)
                    if (genres.isNotEmpty()) {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            genres.take(4).forEach { g ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(CinemaSurfaceVariant)
                                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = g.name,
                                        color = TextWhite,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(18.dp))
                    }

                    // Action Buttons Row with TV Remote D-Pad support
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Build episode refs for Next Episode navigation in PlayerScreen
                        val buildEpisodeRefs: (Int) -> List<PlayerEpisodeRef> = { seasonNum ->
                            val epCount = tvDetails?.seasons
                                ?.firstOrNull { it.seasonNumber == seasonNum }
                                ?.episodeCount
                                ?: 0
                            if (epCount > 0) {
                                (1..epCount).map { ep ->
                                    PlayerEpisodeRef(season = seasonNum, episode = ep, title = "الحلقة $ep")
                                }
                            } else {
                                emptyList()
                            }
                        }

                        // Play Button
                        var isPlayFocused by remember { mutableStateOf(false) }
                        Button(
                            onClick = {
                                onPlay(
                                    selectedSeason,
                                    selectedEpisode,
                                    activeServer.id,
                                    if (item.isTvShow) buildEpisodeRefs(selectedSeason) else emptyList()
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isPlayFocused) CinemaGold else CinemaRed,
                                contentColor = if (isPlayFocused) CinemaBlack else Color.White
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .focusRequester(playButtonFocusRequester)
                                .onFocusChanged { isPlayFocused = it.isFocused }
                                .border(
                                    width = if (isPlayFocused) 2.5.dp else 0.dp,
                                    color = if (isPlayFocused) FocusBorderGlow else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .testTag("details_play_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (item.isTvShow) "تشغيل س${selectedSeason} ح${selectedEpisode}" else "مشاهدة الآن",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        // Seasons & Episodes Button (for TV Shows)
                        if (item.isTvShow && tvDetails != null) {
                            var isTvBtnFocused by remember { mutableStateOf(false) }
                            OutlinedButton(
                                onClick = { showEpisodePicker = true },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextWhite),
                                modifier = Modifier
                                    .onFocusChanged { isTvBtnFocused = it.isFocused }
                                    .border(
                                        width = if (isTvBtnFocused) 2.dp else 1.dp,
                                        color = if (isTvBtnFocused) FocusBorderGlow else Color.White.copy(alpha = 0.3f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .testTag("details_episodes_button")
                            ) {
                                Icon(Icons.Default.Tv, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("الحلقات والمواسم", fontSize = 13.sp)
                            }
                        }

                        // Servers Button
                        var isServerBtnFocused by remember { mutableStateOf(false) }
                        OutlinedButton(
                            onClick = { showServerPicker = true },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextWhite),
                            modifier = Modifier
                                .onFocusChanged { isServerBtnFocused = it.isFocused }
                                .border(
                                    width = if (isServerBtnFocused) 2.dp else 1.dp,
                                    color = if (isServerBtnFocused) FocusBorderGlow else Color.White.copy(alpha = 0.3f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .testTag("details_server_button")
                        ) {
                            Icon(Icons.Default.Dns, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "السيرفرات",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        // Extract Links Button
                        var isExtractBtnFocused by remember { mutableStateOf(false) }
                        OutlinedButton(
                            onClick = { showExtractorDialog = true },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextWhite),
                            modifier = Modifier
                                .onFocusChanged { isExtractBtnFocused = it.isFocused }
                                .border(
                                    width = if (isExtractBtnFocused) 2.dp else 1.dp,
                                    color = if (isExtractBtnFocused) FocusBorderGlow else Color.White.copy(alpha = 0.3f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .testTag("details_links_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "روابط مشاهدة",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        // Bookmark Favorite Button
                        var isFavBtnFocused by remember { mutableStateOf(false) }
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier
                                .onFocusChanged { isFavBtnFocused = it.isFocused }
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isFavorite) CinemaRed.copy(alpha = 0.2f) else CinemaSurfaceVariant)
                                .border(
                                    width = if (isFavBtnFocused) 2.dp else 0.dp,
                                    color = if (isFavBtnFocused) FocusBorderGlow else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .testTag("details_favorite_button")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Favorite",
                                tint = if (isFavorite) CinemaGold else TextWhite
                            )
                        }
                    }
                }
            }

            // Overview text (TV-readable from a distance)
            if (overview.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                        .offset(y = (-36).dp)
                ) {
                    Text(
                        text = "قصة العمل",
                        color = CinemaGold,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = overview,
                        color = TextWhite,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 30.sp
                    )
                }
            }

            // Similar Movies / Series
            if (similarItems.isNotEmpty()) {
                MediaRow(
                    title = "أعمال مشابهة قد تعجبك",
                    items = similarItems,
                    onItemClick = onItemClick,
                    titleColor = CinemaGold,
                    modifier = Modifier.offset(y = (-20).dp)
                )
            }

            Spacer(modifier = Modifier.height(40.dp))
        }

        // Server Picker Dialog
        if (showServerPicker) {
            ServerPickerModal(
                selectedServer = activeServer,
                servers = StreamServer.orderedWithFavorite(favoriteServerId),
                favoriteServerId = favoriteServerId,
                onSelectServer = { server ->
                    activeServer = server
                    Toast.makeText(context, "تم اختيار: ${server.name}", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { showServerPicker = false }
            )
        }

        // Episode Picker Dialog
        if (showEpisodePicker && tvDetails != null) {
            EpisodePickerModal(
                tvDetails = tvDetails!!,
                currentSeason = selectedSeason,
                currentEpisode = selectedEpisode,
                repository = repository,
                onSelectEpisode = { s, e ->
                    selectedSeason = s
                    selectedEpisode = e
                    showEpisodePicker = false
                    val epCount = tvDetails?.seasons
                        ?.firstOrNull { it.seasonNumber == s }
                        ?.episodeCount
                        ?: 0
                    val epRefs = if (epCount > 0) {
                        (1..epCount).map { ep -> PlayerEpisodeRef(season = s, episode = ep, title = "الحلقة $ep") }
                    } else {
                        emptyList()
                    }
                    onPlay(s, e, activeServer.id, epRefs)
                },
                onDismiss = { showEpisodePicker = false }
            )
        }

        // Persistent Server Links Dialog (stays open until user explicitly clicks Close)
        if (showExtractorDialog && isVisible) {
            val links = remember(
                item.id,
                item.isTvShow,
                displayTitle,
                selectedSeason,
                selectedEpisode,
                favoriteServerId
            ) {
                StreamExtractor.generateAllServerLinks(
                    tmdbId = item.id,
                    title = displayTitle,
                    isTv = item.isTvShow,
                    season = selectedSeason,
                    episode = selectedEpisode,
                    favoriteServerId = favoriteServerId
                )
            }
            val firstPlayFocusRequester = remember { FocusRequester() }
            var copiedLinkUrl by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(Unit) {
                withFrameNanos {}
                runCatching { firstPlayFocusRequester.requestFocus() }
            }

            Dialog(
                onDismissRequest = { /* Keep links open until user explicitly taps Close */ },
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false,
                    usePlatformDefaultWidth = false
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .widthIn(max = 760.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(CinemaDark.copy(alpha = 0.88f))
                        .border(1.5.dp, CinemaGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .padding(20.dp)
                        .testTag("details_links_dialog")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Dns,
                                contentDescription = null,
                                tint = CinemaGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "روابط السيرفرات (${links.size}) - $displayTitle",
                                color = TextWhite,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            var isHeaderCloseFocused by remember { mutableStateOf(false) }
                            IconButton(
                                onClick = { showExtractorDialog = false },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isHeaderCloseFocused) CinemaGold else CinemaSurfaceVariant.copy(alpha = 0.8f))
                                    .border(
                                        width = if (isHeaderCloseFocused) 2.dp else 1.dp,
                                        color = if (isHeaderCloseFocused) FocusBorderGlow else Color.White.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .onFocusChanged { isHeaderCloseFocused = it.isFocused }
                                    .testTag("details_links_close_icon")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "إغلاق روابط السيرفرات",
                                    tint = if (isHeaderCloseFocused) CinemaBlack else TextWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 180.dp, max = 380.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            links.forEachIndexed { index, link ->
                                val matchingServer = StreamServer.findById(link.serverId)
                                val isFavServer = favoriteServerId != null && favoriteServerId == link.serverId
                                val isCopied = copiedLinkUrl == link.embedUrl
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.Black.copy(alpha = 0.42f))
                                        .border(
                                            width = if (isFavServer) 1.5.dp else 1.dp,
                                            color = if (isFavServer) CinemaGold.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .padding(12.dp)
                                        .testTag("details_link_card_${link.serverId}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (isFavServer) "${link.serverName} ★" else link.serverName,
                                            color = CinemaGold,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (matchingServer != null) {
                                            var isStarFocused by remember { mutableStateOf(false) }
                                            IconButton(
                                                onClick = {
                                                    onSaveFavoriteServer(matchingServer)
                                                    Toast.makeText(
                                                        context,
                                                        "تم حفظ ${matchingServer.name} كسيرفر مفضل",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                },
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (isStarFocused) CinemaGold.copy(alpha = 0.25f) else Color.Transparent)
                                                    .border(
                                                        width = if (isStarFocused) 2.dp else 0.dp,
                                                        color = if (isStarFocused) FocusBorderGlow else Color.Transparent,
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .onFocusChanged { isStarFocused = it.isFocused }
                                            ) {
                                                Icon(
                                                    imageVector = if (isFavServer) Icons.Default.Star else Icons.Default.StarBorder,
                                                    contentDescription = "حفظ كمفضل",
                                                    tint = CinemaGold,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        var isCopyFocused by remember { mutableStateOf(false) }
                                        IconButton(
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("URL", link.embedUrl))
                                                copiedLinkUrl = link.embedUrl
                                                Toast.makeText(context, "تم نسخ الرابط", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isCopyFocused) CinemaGold.copy(alpha = 0.25f) else Color.Transparent)
                                                .border(
                                                    width = if (isCopyFocused) 2.dp else 0.dp,
                                                    color = if (isCopyFocused) FocusBorderGlow else Color.Transparent,
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                                .onFocusChanged { isCopyFocused = it.isFocused }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ContentCopy,
                                                contentDescription = "نسخ رابط ${link.serverName}",
                                                tint = if (isCopied) CinemaGold else TextWhite,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        var isPlayRowFocused by remember { mutableStateOf(false) }
                                        Button(
                                            onClick = {
                                                val epCount = tvDetails?.seasons
                                                    ?.firstOrNull { it.seasonNumber == selectedSeason }
                                                    ?.episodeCount
                                                    ?: 0
                                                val epRefs = if (item.isTvShow && epCount > 0) {
                                                    (1..epCount).map { ep -> PlayerEpisodeRef(season = selectedSeason, episode = ep, title = "الحلقة $ep") }
                                                } else {
                                                    emptyList()
                                                }
                                                onPlay(selectedSeason, selectedEpisode, link.serverId.ifBlank { null }, epRefs)
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isPlayRowFocused) CinemaGold else CinemaRed,
                                                contentColor = if (isPlayRowFocused) CinemaBlack else Color.White
                                            ),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .then(
                                                    if (index == 0) Modifier.focusRequester(firstPlayFocusRequester)
                                                    else Modifier
                                                )
                                                .onFocusChanged { isPlayRowFocused = it.isFocused }
                                                .border(
                                                    width = if (isPlayRowFocused) 2.dp else 0.dp,
                                                    color = if (isPlayRowFocused) FocusBorderGlow else Color.Transparent,
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("تشغيل", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(CinemaSurface.copy(alpha = 0.72f))
                                            .padding(horizontal = 10.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = link.embedUrl,
                                            color = TextWhite.copy(alpha = 0.9f),
                                            fontSize = 12.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isCopied) {
                                            Text(
                                                text = "تم النسخ",
                                                color = CinemaGold,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        var isCloseFocused by remember { mutableStateOf(false) }
                        Button(
                            onClick = { showExtractorDialog = false },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isCloseFocused) CinemaGold else CinemaSurfaceVariant,
                                contentColor = if (isCloseFocused) CinemaBlack else TextWhite
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .align(Alignment.End)
                                .onFocusChanged { isCloseFocused = it.isFocused }
                                .border(
                                    width = if (isCloseFocused) 2.dp else 1.dp,
                                    color = if (isCloseFocused) FocusBorderGlow else Color.White.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .testTag("details_links_close_button")
                        ) {
                            Text("إغلاق", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// Small extension for offset in DP
private fun Modifier.offset(y: androidx.compose.ui.unit.Dp) = this.then(
    Modifier.padding(top = if (y.value < 0) 0.dp else y)
)
