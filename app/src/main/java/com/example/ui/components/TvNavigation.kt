package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.TextWhite

/**
 * Provides an action to reveal the floating translucent right-side TV navigation menu
 * when pressing D-Pad Right past the rightmost movie/series poster, remembering the
 * [FocusRequester] to restore when closing the menu.
 */
val LocalOpenSideMenu = compositionLocalOf<((FocusRequester?) -> Unit)?> { null }

enum class AppDestination(val title: String, val icon: ImageVector) {
    HOME("الرئيسية", Icons.Default.Home),
    MOVIES("أفلام", Icons.Default.Movie),
    TV_SHOWS("مسلسلات", Icons.Default.Tv),
    SEARCH("البحث", Icons.Default.Search),
    FAVORITES("المفضلة", Icons.Default.Bookmark),
    EXTRACTOR("إعداد السيرفرات", Icons.Default.Dns)
}

@Composable
fun TvRightSideDrawer(
    isOpen: Boolean,
    currentDestination: AppDestination,
    onNavigate: (AppDestination) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val itemRequesters = remember { AppDestination.entries.associateWith { FocusRequester() } }

    LaunchedEffect(isOpen) {
        if (isOpen) {
            NavigationSoundPlayer.suppressFocusMoveSound()
            withFrameNanos {}
            withFrameNanos {}
            NavigationSoundPlayer.suppressFocusMoveSound()
            runCatching { itemRequesters[currentDestination]?.requestFocus() }
        }
    }

    // Use LTR for outer positioning so the floating menu ALWAYS appears on the physical right edge
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val drawerWidth = if (maxWidth >= 900.dp) 168.dp else 158.dp
            val cardShape = RoundedCornerShape(26.dp)
            val extraHeight = (maxHeight - 380.dp).coerceAtLeast(24.dp)
            val cardVerticalPadding = (extraHeight * 0.40f).coerceIn(48.dp, 92.dp)

            // Very light scrim so the content behind the translucent menu remains visible
            AnimatedVisibility(
                visible = isOpen,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.22f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss
                        )
                )
            }

            // Floating translucent rounded navigation panel (reference-style)
            AnimatedVisibility(
                visible = isOpen,
                enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp, top = 6.dp, bottom = 6.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(drawerWidth)
                            .wrapContentHeight()
                    ) {
                        // Compact brand logo floating neatly above the rounded panel
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tv,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row {
                                    Text(
                                        text = "CINEMA",
                                        color = TextWhite,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 15.sp,
                                        letterSpacing = 0.6.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "TV",
                                        color = CinemaGold,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 15.sp,
                                        letterSpacing = 0.6.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // Translucent rounded glass container
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardShape)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFF141824).copy(alpha = 0.72f),
                                            Color(0xFF1A1D26).copy(alpha = 0.62f),
                                            Color(0xFF12151E).copy(alpha = 0.68f)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = cardShape
                                )
                                .padding(horizontal = 9.dp, vertical = cardVerticalPadding)
                                .testTag("right_side_drawer"),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AppDestination.entries.forEachIndexed { index, dest ->
                                val isSelected = currentDestination == dest
                                var isFocused by remember { mutableStateOf(false) }
                                val requester = itemRequesters.getValue(dest)
                                val isFirst = index == 0
                                val isLast = index == AppDestination.entries.lastIndex
                                val itemShape = RoundedCornerShape(50)

                                // Subtle dividers matching the floating card rhythm
                                if (dest == AppDestination.EXTRACTOR) {
                                    HorizontalDivider(
                                        color = Color.White.copy(alpha = 0.18f),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .focusRequester(requester)
                                        .onPreviewKeyEvent { keyEvent ->
                                            if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                            when (keyEvent.key) {
                                                Key.DirectionLeft -> {
                                                    onDismiss()
                                                    true
                                                }
                                                Key.DirectionRight -> true
                                                Key.DirectionUp -> isFirst
                                                Key.DirectionDown -> isLast
                                                else -> false
                                            }
                                        }
                                        .clip(itemShape)
                                        .background(
                                            when {
                                                isFocused -> Color.White
                                                isSelected -> Color.White.copy(alpha = 0.18f)
                                                else -> Color.Transparent
                                            }
                                        )
                                        .border(
                                            width = if (isFocused) 1.5.dp else 0.dp,
                                            color = if (isFocused) Color.White else Color.Transparent,
                                            shape = itemShape
                                        )
                                        .onFocusChanged {
                                            if (it.isFocused && !isFocused) {
                                                NavigationSoundPlayer.playMove(fromFocusChange = true)
                                            }
                                            isFocused = it.isFocused
                                        }
                                        .clickable {
                                            NavigationSoundPlayer.playClick(fromUiClick = true)
                                            onNavigate(dest)
                                        }
                                        .padding(horizontal = 10.dp)
                                        .testTag("nav_item_${dest.name.lowercase()}")
                                ) {
                                    val contentColor = when {
                                        isFocused -> CinemaBlack
                                        isSelected -> Color.White
                                        else -> Color.White.copy(alpha = 0.88f)
                                    }
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = dest.title,
                                        tint = contentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Text(
                                        text = dest.title,
                                        color = contentColor,
                                        fontSize = 14.sp,
                                        fontWeight = if (isFocused || isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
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
