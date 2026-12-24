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
import androidx.compose.material.icons.rounded.ChevronLeft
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
import androidx.compose.ui.focus.focusProperties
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
 * presses D-Pad Right at the rightmost edge of any screen.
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
    onOpen: () -> Unit,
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

    // Use LTR for outer positioning so the drawer and handle are ALWAYS pinned to the physical right edge
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val drawerWidth = if (maxWidth >= 900.dp) 268.dp else 232.dp

            // Subtle collapsed edge handle (touch/mouse trigger; ignored by D-Pad focus)
            AnimatedVisibility(
                visible = !isOpen,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                Box(
                    modifier = Modifier
                        .width(20.dp)
                        .height(88.dp)
                        .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp))
                        .background(CinemaDark.copy(alpha = 0.58f))
                        .border(
                            width = 1.dp,
                            color = CinemaGold.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)
                        )
                        .focusProperties { canFocus = false }
                        .clickable { onOpen() }
                        .testTag("side_menu_edge_handle"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "فتح القائمة",
                        tint = CinemaGold.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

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

            // Sliding right-side navigation panel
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
                            .padding(horizontal = 16.dp, vertical = 22.dp)
                            .testTag("right_side_drawer"),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            // Brand logo header (always reads CINEMA TV left-to-right)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tv,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Row {
                                        Text(
                                            text = "CINEMA",
                                            color = TextWhite,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 22.sp,
                                            letterSpacing = 1.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "TV",
                                            color = CinemaGold,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 22.sp,
                                            letterSpacing = 1.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                            Spacer(modifier = Modifier.height(16.dp))

                            // Navigation destination items
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                            .height(52.dp)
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
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                when {
                                                    isSelected -> CinemaRed
                                                    isFocused -> CinemaSurfaceVariant
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .border(
                                                width = if (isFocused) 2.5.dp else if (isSelected) 1.5.dp else 0.dp,
                                                color = when {
                                                    isFocused -> FocusBorderGlow
                                                    isSelected -> CinemaGold
                                                    else -> Color.Transparent
                                                },
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .onFocusChanged {
                                                if (it.isFocused && !isFocused) {
                                                    NavigationSoundPlayer.playMove(fromFocusChange = true)
                                                }
                                                isFocused = it.isFocused
                                            }
                                            .clickable { onNavigate(dest) }
                                            .padding(horizontal = 14.dp)
                                            .testTag("nav_item_${dest.name.lowercase()}")
                                    ) {
                                        Icon(
                                            imageVector = dest.icon,
                                            contentDescription = dest.title,
                                            tint = if (isSelected || isFocused) TextWhite else TextGray,
                                            modifier = Modifier.size(23.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = dest.title,
                                            color = if (isSelected || isFocused) TextWhite else TextGray,
                                            fontSize = 18.sp,
                                            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "اضغط يسار أو رجوع للإغلاق",
                            color = TextGray.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
