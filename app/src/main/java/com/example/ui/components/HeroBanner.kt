package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.TmdbItem
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HeroCarouselBanner(
    items: List<TmdbItem>,
    onPlayClick: (TmdbItem) -> Unit,
    modifier: Modifier = Modifier,
    downFocusRequester: FocusRequester? = null,
    initialPage: Int = 0,
    onPageChanged: (Int) -> Unit = {},
    onPlayFocusChanged: (Boolean) -> Unit = {},
    bannerHeight: Dp = 370.dp,
    playFocusRequester: FocusRequester = remember { FocusRequester() }
) {
    if (items.isEmpty()) return

    val safeInitialPage = initialPage.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitialPage, pageCount = { items.size })
    val coroutineScope = rememberCoroutineScope()
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val openSideMenu = LocalOpenSideMenu.current
    var isPlayFocused by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage) {
        onPageChanged(pagerState.currentPage)
    }

    fun moveSlide(step: Int) {
        if (items.size <= 1) return
        val target = (pagerState.currentPage + step + items.size) % items.size
        coroutineScope.launch {
            pagerState.animateScrollToPage(target)
        }
    }

    // Gentle auto-advance only when user is not focused on the hero button
    LaunchedEffect(items.size, isPlayFocused) {
        if (items.size > 1 && !isPlayFocused) {
            while (true) {
                delay(7000)
                val next = (pagerState.currentPage + 1) % items.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(bannerHeight)
            .background(CinemaBlack)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown) {
                    when (keyEvent.key) {
                        Key.DirectionLeft -> {
                            if (items.size > 1) {
                                moveSlide(if (isRtl) 1 else -1)
                                true
                            } else {
                                false
                            }
                        }
                        Key.DirectionRight -> {
                            if (isRtl && pagerState.currentPage == 0 && openSideMenu != null) {
                                if (keyEvent.nativeKeyEvent.repeatCount == 0) {
                                    openSideMenu(playFocusRequester)
                                }
                                true
                            } else if (items.size > 1) {
                                moveSlide(if (isRtl) -1 else 1)
                                true
                            } else if (openSideMenu != null) {
                                if (keyEvent.nativeKeyEvent.repeatCount == 0) {
                                    openSideMenu(playFocusRequester)
                                }
                                true
                            } else {
                                false
                            }
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .testTag("home_hero_carousel")
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val item = items[page]
            Box(modifier = Modifier.fillMaxSize()) {
                if (!item.backdropUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.backdropUrl,
                        contentDescription = item.displayTitle,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Cinematic Vignette and Gradient overlays
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0x0D090A0F),
                                    Color(0x55090A0F),
                                    CinemaBlack
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = if (isRtl) {
                                    listOf(
                                        Color.Transparent,
                                        CinemaBlack.copy(alpha = 0.65f),
                                        CinemaBlack.copy(alpha = 0.95f)
                                    )
                                } else {
                                    listOf(
                                        CinemaBlack.copy(alpha = 0.95f),
                                        CinemaBlack.copy(alpha = 0.65f),
                                        Color.Transparent
                                    )
                                }
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(CinemaRed)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "يعرض حالياً • ${page + 1}/${items.size}",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (item.voteAverage != null && item.voteAverage > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(CinemaSurfaceVariant)
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Rating",
                                    tint = CinemaGold,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = String.format("%.1f", item.voteAverage),
                                    color = TextWhite,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (item.year.isNotBlank()) {
                            Text(
                                text = item.year,
                                color = TextGray,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = item.displayTitle,
                        color = TextWhite,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 32.sp
                    )

                    if (!item.overview.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = item.overview,
                            color = TextGray,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 30.sp,
                            modifier = Modifier.fillMaxWidth(0.88f)
                        )
                    }

                    // Reserve bottom spacing for the overlay Watch Now button & slide indicators
                    Spacer(modifier = Modifier.height(64.dp))
                }
            }
        }

        // Fixed Watch Now button + 5 slide dots (without Servers, Details, or Favorites)
        val currentItem = items[pagerState.currentPage]
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 18.dp)
        ) {
            Button(
                onClick = { onPlayClick(currentItem) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPlayFocused) CinemaGold else CinemaRed,
                    contentColor = if (isPlayFocused) CinemaBlack else Color.White
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .focusRequester(playFocusRequester)
                    .onFocusChanged {
                        val focused = it.isFocused
                        if (focused != isPlayFocused) {
                            isPlayFocused = focused
                            onPlayFocusChanged(focused)
                        }
                    }
                    .safeDpadVerticalFocus(down = downFocusRequester)
                    .border(
                        width = if (isPlayFocused) 2.5.dp else 0.dp,
                        color = if (isPlayFocused) FocusBorderGlow else Color.Transparent,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .testTag("hero_play_button")
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "مشاهدة الآن",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }

            if (items.size > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(CinemaBlack.copy(alpha = 0.65f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    repeat(items.size) { index ->
                        val active = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .size(width = if (active) 20.dp else 8.dp, height = 8.dp)
                                .clip(CircleShape)
                                .background(if (active) CinemaGold else Color.White.copy(alpha = 0.4f))
                        )
                    }
                }
            }
        }

        // Touch-only side arrows (excluded from D-Pad focus so Left/Right stays locked on the banner)
        if (items.size > 1) {
            IconButton(
                onClick = { moveSlide(-1) },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .focusProperties { canFocus = false }
                    .clip(CircleShape)
                    .background(CinemaBlack.copy(alpha = 0.45f))
                    .testTag("hero_arrow_start")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "السابق",
                    tint = Color.White
                )
            }

            IconButton(
                onClick = { moveSlide(1) },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .focusProperties { canFocus = false }
                    .clip(CircleShape)
                    .background(CinemaBlack.copy(alpha = 0.45f))
                    .testTag("hero_arrow_end")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "التالي",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
fun HeroBanner(
    item: TmdbItem?,
    isFavorite: Boolean,
    onPlayClick: () -> Unit,
    onDetailsClick: () -> Unit,
    onServerClick: () -> Unit,
    onFavoriteToggle: () -> Unit,
    modifier: Modifier = Modifier,
    downFocusRequester: FocusRequester? = null,
    playFocusRequester: FocusRequester = remember { FocusRequester() },
    serversFocusRequester: FocusRequester = remember { FocusRequester() },
    detailsFocusRequester: FocusRequester = remember { FocusRequester() },
    favoriteFocusRequester: FocusRequester = remember { FocusRequester() }
) {
    if (item == null) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(370.dp)
            .background(CinemaBlack)
    ) {
        // Backdrop Image
        if (!item.backdropUrl.isNullOrBlank()) {
            AsyncImage(
                model = item.backdropUrl,
                contentDescription = item.displayTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Cinematic Vignette and Gradient overlays
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x33090A0F),
                            Color(0x88090A0F),
                            CinemaBlack
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            CinemaBlack.copy(alpha = 0.95f),
                            CinemaBlack.copy(alpha = 0.65f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Hero Content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.Bottom
        ) {
            // Badges row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // TV or Movie Badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (item.isTvShow) CinemaRed else CinemaGold)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (item.isTvShow) "مسلسل TV" else "فيلم MOVIE",
                        color = if (item.isTvShow) Color.White else CinemaBlack,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Rating
                if (item.voteAverage != null && item.voteAverage > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(CinemaSurfaceVariant)
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Rating",
                            tint = CinemaGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = String.format("%.1f", item.voteAverage),
                            color = TextWhite,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Year
                if (item.year.isNotBlank()) {
                    Text(
                        text = item.year,
                        color = TextGray,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Title
            Text(
                text = item.displayTitle,
                color = TextWhite,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 32.sp
            )

            // Overview
            if (!item.overview.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.overview,
                    color = TextGray,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 30.sp,
                    modifier = Modifier.fillMaxWidth(0.88f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Action Buttons Row with TV Remote Focus support
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Play Button
                var isPlayFocused by remember { mutableStateOf(false) }
                Button(
                    onClick = onPlayClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isPlayFocused) CinemaGold else CinemaRed,
                        contentColor = if (isPlayFocused) CinemaBlack else Color.White
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .focusRequester(playFocusRequester)
                        .onFocusChanged { isPlayFocused = it.isFocused }
                        .safeDpadVerticalFocus(down = downFocusRequester)
                        .border(
                            width = if (isPlayFocused) 2.5.dp else 0.dp,
                            color = if (isPlayFocused) FocusBorderGlow else Color.Transparent,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .testTag("hero_play_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "مشاهدة الآن",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                // Servers / Extractor Button
                var isServerFocused by remember { mutableStateOf(false) }
                OutlinedButton(
                    onClick = onServerClick,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = TextWhite
                    ),
                    modifier = Modifier
                        .focusRequester(serversFocusRequester)
                        .onFocusChanged { isServerFocused = it.isFocused }
                        .border(
                            width = if (isServerFocused) 2.dp else 1.dp,
                            color = if (isServerFocused) FocusBorderGlow else Color.White.copy(alpha = 0.3f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .testTag("hero_servers_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Dns,
                        contentDescription = null,
                        tint = CinemaGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "السيرفرات",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                // Details Button
                var isDetailsFocused by remember { mutableStateOf(false) }
                OutlinedButton(
                    onClick = onDetailsClick,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = TextWhite
                    ),
                    modifier = Modifier
                        .focusRequester(detailsFocusRequester)
                        .onFocusChanged { isDetailsFocused = it.isFocused }
                        .border(
                            width = if (isDetailsFocused) 2.dp else 1.dp,
                            color = if (isDetailsFocused) FocusBorderGlow else Color.White.copy(alpha = 0.3f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .testTag("hero_details_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "التفاصيل",
                        fontSize = 13.sp
                    )
                }

                // Favorite Toggle
                var isFavFocused by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isFavorite) CinemaRed.copy(alpha = 0.2f) else CinemaSurfaceVariant)
                        .border(
                            width = 1.5.dp,
                            color = if (isFavFocused) FocusBorderGlow else Color.Transparent,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .focusRequester(favoriteFocusRequester)
                        .onFocusChanged { isFavFocused = it.isFocused }
                        .clickable(onClick = onFavoriteToggle)
                        .padding(10.dp)
                        .testTag("hero_favorite_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) CinemaGold else TextWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
