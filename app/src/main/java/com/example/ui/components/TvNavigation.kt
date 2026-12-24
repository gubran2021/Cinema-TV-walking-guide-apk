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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.example.ui.theme.CinemaDark
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite

/**
 * Provides an action to reveal the hidden right-side TV navigation drawer when the user
 * presses D-Pad Right past the rightmost movie/series poster.
 */
val LocalOpenSideMenu = compositionLocalOf<(() -> Unit)?> { null }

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
            withFrameNanos {}
            withFrameNanos {}
            runCatching { itemRequesters[currentDestination]?.requestFocus() }
        }
    }

    // Use LTR for outer positioning so the drawer is ALWAYS pinned to the physical right edge
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            // Slim width fitted snugly to "إعداد السيرفرات"
            val drawerWidth = if (maxWidth >= 900.dp) 184.dp else 174.dp

            // Dimmed backdrop scrim while drawer is open
            AnimatedVisibility(
                visible = isOpen,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.62f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss
                        )
                )
            }

            // Sliding right-side navigation panel (no visible handle when collapsed)
            AnimatedVisibility(
                visible = isOpen,
                enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(
                        modifier = Modifier
                            .width(drawerWidth)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        CinemaDark.copy(alpha = 0.98f),
                                        CinemaDark.copy(alpha = 0.95f)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.12f)
                            )
                            .padding(horizontal = 10.dp, vertical = 18.dp)
                            .testTag("right_side_drawer"),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            // Compact brand logo header (always reads CINEMA TV left-to-right)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tv,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Row {
                                        Text(
                                            text = "CINEMA",
                                            color = TextWhite,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 15.sp,
                                            letterSpacing = 0.5.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "TV",
                                            color = CinemaGold,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 15.sp,
                                            letterSpacing = 0.5.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                            Spacer(modifier = Modifier.height(12.dp))

                            // Compact navigation destination items
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AppDestination.entries.forEachIndexed { index, dest ->
                                    val isSelected = currentDestination == dest
                                    var isFocused by remember { mutableStateOf(false) }
                                    val requester = itemRequesters.getValue(dest)
                                    val isFirst = index == 0
                                    val isLast = index == AppDestination.entries.lastIndex

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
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
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                when {
                                                    isSelected -> CinemaRed
                                                    isFocused -> CinemaSurfaceVariant
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .border(
                                                width = if (isFocused) 2.dp else if (isSelected) 1.dp else 0.dp,
                                                color = when {
                                                    isFocused -> FocusBorderGlow
                                                    isSelected -> CinemaGold
                                                    else -> Color.Transparent
                                                },
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .onFocusChanged {
                                                if (it.isFocused && !isFocused) {
                                                    NavigationSoundPlayer.playMove(fromFocusChange = true)
                                                }
                                                isFocused = it.isFocused
                                            }
                                            .clickable {
                                                NavigationSoundPlayer.playClick()
                                                onNavigate(dest)
                                            }
                                            .padding(horizontal = 10.dp)
                                            .testTag("nav_item_${dest.name.lowercase()}")
                                    ) {
                                        Icon(
                                            imageVector = dest.icon,
                                            contentDescription = dest.title,
                                            tint = if (isSelected || isFocused) TextWhite else TextGray,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = dest.title,
                                            color = if (isSelected || isFocused) TextWhite else TextGray,
                                            fontSize = 15.sp,
                                            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "يسار أو رجوع للإغلاق",
                            color = TextGray.copy(alpha = 0.7f),
                            fontSize = 10.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
