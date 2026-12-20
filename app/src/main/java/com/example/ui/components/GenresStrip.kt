package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.BrowseGenre
import com.example.data.model.CURATED_BROWSE_GENRES
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaDark
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextWhite

@Composable
fun GenresStrip(
    backdrops: Map<Int, String>,
    onGenreClick: (BrowseGenre) -> Unit,
    modifier: Modifier = Modifier,
    genres: List<BrowseGenre> = CURATED_BROWSE_GENRES,
    cardsFocusRequester: FocusRequester = remember { FocusRequester() },
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    listState: LazyListState = rememberLazyListState(),
    restoreFocusGenreId: Int? = null,
    pendingRestore: Boolean = false,
    onFocusRestored: () -> Unit = {}
) {
    val restoreCardRequester = remember(restoreFocusGenreId) { FocusRequester() }
    val anchorCardIndex = listState.firstVisibleItemIndex.coerceIn(0, (genres.lastIndex).coerceAtLeast(0))

    LaunchedEffect(pendingRestore, restoreFocusGenreId, genres) {
        if (!pendingRestore || restoreFocusGenreId == null) return@LaunchedEffect
        val targetIdx = genres.indexOfFirst { it.movieGenreId == restoreFocusGenreId }
        if (targetIdx >= 0) {
            val isVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == targetIdx }
            if (!isVisible) {
                listState.scrollToItem(targetIdx)
            }
            withFrameNanos {}
            withFrameNanos {}
            runCatching { restoreCardRequester.requestFocus() }
            onFocusRestored()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 6.dp)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        CinemaDark,
                        CinemaSurface.copy(alpha = 0.7f),
                        CinemaDark
                    )
                )
            )
            .testTag("genres_strip")
    ) {
        // Top slim gold-tinted hairline
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            CinemaGold.copy(alpha = 0.45f),
                            CinemaGold.copy(alpha = 0.45f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Compact RTL header labeled "الفئات"
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Category,
                    contentDescription = null,
                    tint = CinemaGold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "الفئات",
                    color = TextWhite,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    CinemaGold.copy(alpha = 0.4f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
        }

        // Full-width LTR slim horizontal strip of movie backdrop genre cards
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("genres_strip_list")
            ) {
                itemsIndexed(genres, key = { _, genre -> genre.movieGenreId }) { index, genre ->
                    GenreStripCard(
                        genre = genre,
                        backdropUrl = backdrops[genre.movieGenreId],
                        onClick = { onGenreClick(genre) },
                        modifier = Modifier
                            .then(
                                if (index == anchorCardIndex) Modifier.focusRequester(cardsFocusRequester)
                                else Modifier
                            )
                            .then(
                                if (restoreFocusGenreId != null && genre.movieGenreId == restoreFocusGenreId) {
                                    Modifier.focusRequester(restoreCardRequester)
                                } else {
                                    Modifier
                                }
                            )
                            .focusProperties {
                                if (upFocusRequester != null) {
                                    up = upFocusRequester
                                }
                                if (downFocusRequester != null) {
                                    down = downFocusRequester
                                }
                            }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Bottom slim gold-tinted hairline
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.14f),
                            CinemaGold.copy(alpha = 0.35f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

@Composable
private fun GenreStripCard(
    genre: BrowseGenre,
    backdropUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(targetValue = if (isFocused) 1.05f else 1f, label = "genre_strip_scale")
    val fallbackAccent = remember(genre.movieGenreId) { genreAccentColor(genre.movieGenreId) }

    Box(
        modifier = modifier
            .width(164.dp)
            .height(72.dp)
            .scale(scale)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        fallbackAccent.copy(alpha = 0.55f),
                        CinemaBlack
                    )
                )
            )
            .border(
                width = if (isFocused) 2.5.dp else 1.dp,
                color = if (isFocused) FocusBorderGlow else Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(10.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable { onClick() }
            .testTag("genre_strip_card_${genre.movieGenreId}"),
        contentAlignment = Alignment.BottomStart
    ) {
        if (!backdropUrl.isNullOrBlank()) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = genre.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Dark cinematic gradient scrim for sharp English title legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.18f),
                            Color.Black.copy(alpha = 0.50f),
                            Color.Black.copy(alpha = 0.88f)
                        )
                    )
                )
        )

        // Subtle gold highlight tint when focused
        if (isFocused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CinemaGold.copy(alpha = 0.12f))
            )
        }

        // Bottom accent bar
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(if (isFocused) 3.dp else 2.dp)
                .background(if (isFocused) CinemaGold else fallbackAccent.copy(alpha = 0.85f))
        )

        Text(
            text = genre.displayName,
            color = if (isFocused) CinemaGold else TextWhite,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

private fun genreAccentColor(genreId: Int): Color = when (genreId) {
    878 -> Color(0xFF0288D1) // Science Fiction
    28 -> CinemaRed          // Action
    80 -> Color(0xFF546E7A)  // Crime
    9648 -> Color(0xFF5E35B1) // Mystery
    53 -> Color(0xFFD84315)  // Thriller
    35 -> Color(0xFFF9A825)  // Comedy
    16 -> Color(0xFF00ACC1)  // Animation
    12 -> Color(0xFF2E7D32)  // Adventure
    14 -> Color(0xFF8E24AA)  // Fantasy
    27 -> Color(0xFF8B0000)  // Horror
    10751 -> Color(0xFF43A047) // Family
    18 -> Color(0xFF6D4C41)  // Drama
    10752 -> Color(0xFF4E342E) // War
    36 -> Color(0xFFA1887F)  // History
    99 -> Color(0xFF00897B)  // Documentary
    else -> CinemaGold
}
