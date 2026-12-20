package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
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
    SEARCH("البحث", Icons.Default.Search),
    YEARS("السنة", Icons.Default.CalendarMonth),
    GENRES("الفئات", Icons.Default.Category),
    FAVORITES("المفضلة", Icons.Default.Bookmark),
    EXTRACTOR("إعداد السيرفرات", Icons.Default.Dns)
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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        CinemaDark,
                        CinemaDark.copy(alpha = 0.95f),
                        Color.Transparent
                    )
                )
            )
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // App Brand Logo
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(end = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CinemaRed),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Tv,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row {
                Text(
                    text = "CINEMA",
                    color = TextWhite,
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "TV",
                    color = CinemaGold,
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp,
                    letterSpacing = 0.8.sp
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Navigation Tabs with D-Pad TV Focus
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.horizontalScroll(rememberScrollState())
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
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("nav_item_${dest.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.title,
                            tint = if (isSelected || isFocused) TextWhite else TextGray,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = dest.title,
                            color = if (isSelected || isFocused) TextWhite else TextGray,
                            fontSize = 12.sp,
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
