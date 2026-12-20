package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CinemaDark
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite

enum class AppDestination(val title: String, val icon: ImageVector) {
    HOME("الرئيسية", Icons.Default.Home),
    MOVIES("أفلام", Icons.Default.Movie),
    TV_SHOWS("مسلسلات", Icons.Default.Tv),
    GENRES("الفئات", Icons.Default.Category),
    SEARCH("البحث", Icons.Default.Search),
    FAVORITES("المفضلة", Icons.Default.Bookmark),
    EXTRACTOR("السيرفرات", Icons.Default.Dns)
}

@Composable
fun TvTopBar(
    currentDestination: AppDestination,
    onNavigate: (AppDestination) -> Unit,
    autoFocusHome: Boolean = true,
    modifier: Modifier = Modifier
) {
    val homeFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (autoFocusHome && currentDestination == AppDestination.HOME) {
            runCatching { homeFocusRequester.requestFocus() }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        CinemaDark,
                        CinemaDark.copy(alpha = 0.96f),
                        CinemaDark.copy(alpha = 0.65f),
                        Color.Transparent
                    )
                )
            )
            .statusBarsPadding()
            .height(60.dp)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val showBrandText = maxWidth >= 760.dp
        val isCompact = maxWidth < 760.dp
        val tabPaddingH = if (isCompact) 8.dp else 11.dp
        val tabSpacing = if (isCompact) 3.dp else 5.dp
        val tabFontSize = if (isCompact) 11.sp else 12.5.sp
        val tabIconSize = if (isCompact) 14.dp else 15.dp

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // App Brand Logo
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(end = if (showBrandText) 12.dp else 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isCompact) 30.dp else 34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CinemaRed),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Tv,
                        contentDescription = "Cinema TV",
                        tint = Color.White,
                        modifier = Modifier.size(if (isCompact) 18.dp else 20.dp)
                    )
                }
                if (showBrandText) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Row {
                        Text(
                            text = "CINEMA",
                            color = TextWhite,
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            letterSpacing = 0.8.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "TV",
                            color = CinemaGold,
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            letterSpacing = 0.8.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Navigation Tabs with D-Pad TV Focus (all visible on TV, smoothly scrollable on narrow phones)
            Row(
                horizontalArrangement = Arrangement.spacedBy(tabSpacing, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
            ) {
                AppDestination.entries.forEach { dest ->
                    val isSelected = currentDestination == dest
                    var isFocused by remember { mutableStateOf(false) }

                    Box(
                        modifier = Modifier
                            .then(
                                if (dest == AppDestination.HOME) Modifier.focusRequester(homeFocusRequester)
                                else Modifier
                            )
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                when {
                                    isSelected -> CinemaRed
                                    isFocused -> CinemaSurfaceVariant
                                    else -> Color.Transparent
                                }
                            )
                            .border(
                                width = if (isFocused) 2.5.dp else 1.5.dp,
                                color = when {
                                    isFocused -> FocusBorderGlow
                                    isSelected -> CinemaGold
                                    else -> Color.Transparent
                                },
                                shape = RoundedCornerShape(18.dp)
                            )
                            .onFocusChanged { isFocused = it.isFocused }
                            .clickable { onNavigate(dest) }
                            .padding(horizontal = tabPaddingH, vertical = 6.dp)
                            .testTag("nav_item_${dest.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.title,
                                tint = if (isSelected || isFocused) TextWhite else TextGray,
                                modifier = Modifier.size(tabIconSize)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = dest.title,
                                color = if (isSelected || isFocused) TextWhite else TextGray,
                                fontSize = tabFontSize,
                                maxLines = 1,
                                softWrap = false,
                                fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
