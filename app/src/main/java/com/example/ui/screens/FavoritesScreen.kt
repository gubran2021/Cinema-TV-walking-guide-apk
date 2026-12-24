package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.Color
import com.example.ui.components.LocalOpenSideMenu
import com.example.ui.components.openSideMenuOnRightEdge
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TmdbItem
import com.example.data.storage.FavoritesStorage
import com.example.ui.components.FocusableCard
import com.example.ui.state.FavoritesScreenState
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite

@Composable
fun FavoritesScreen(
    storage: FavoritesStorage,
    onItemClick: (TmdbItem) -> Unit,
    state: FavoritesScreenState = remember { FavoritesScreenState() },
    modifier: Modifier = Modifier
) {
    val favorites by storage.favorites.collectAsState()
    val history by storage.history.collectAsState()
    val selectedTab = state.selectedTab
    val restoreFocusRequester = remember(state.lastFocusedItemId, state.lastFocusedTab) { FocusRequester() }

    LaunchedEffect(state.pendingRestore, state.lastFocusedItemId, selectedTab, favorites, history) {
        val targetId = state.lastFocusedItemId
        if (state.pendingRestore && targetId != null && selectedTab == state.lastFocusedTab) {
            val gridState = if (selectedTab == 0) state.favGridState else state.histGridState
            val targetIdx = if (selectedTab == 0) {
                favorites.indexOfFirst { it.id == targetId }
            } else {
                history.indexOfFirst { it.id == targetId }
            }
            if (targetIdx >= 0) {
                val isVisible = gridState.layoutInfo.visibleItemsInfo.any { it.index == targetIdx }
                if (!isVisible) {
                    gridState.scrollToItem(targetIdx)
                }
                withFrameNanos {}
                withFrameNanos {}
                runCatching { restoreFocusRequester.requestFocus() }
                state.pendingRestore = false
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaBlack)
            .padding(horizontal = 24.dp)
            .testTag("favorites_screen")
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Tabs Row (Favorites / History)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            // Favorites tab
            var isFavFocused by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selectedTab == 0) CinemaRed else CinemaSurface)
                    .border(
                        width = 1.dp,
                        color = if (isFavFocused) FocusBorderGlow else Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .onFocusChanged { isFavFocused = it.isFocused }
                    .clickable { state.selectedTab = 0 }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("tab_favorites")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Bookmark,
                        contentDescription = null,
                        tint = if (selectedTab == 0) Color.White else TextGray,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "قائمة المفضلة (${favorites.size})",
                        color = if (selectedTab == 0) Color.White else TextGray,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // History tab
            var isHistFocused by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selectedTab == 1) CinemaRed else CinemaSurface)
                    .border(
                        width = 1.dp,
                        color = if (isHistFocused) FocusBorderGlow else Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .onFocusChanged { isHistFocused = it.isFocused }
                    .clickable { state.selectedTab = 1 }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("tab_history")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = if (selectedTab == 1) Color.White else TextGray,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "سجل المشاهدة (${history.size})",
                        color = if (selectedTab == 1) Color.White else TextGray,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Content
        if (selectedTab == 0) {
            if (favorites.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.BookmarkBorder,
                            contentDescription = null,
                            tint = TextGray,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "قائمة المفضلة فارغة حالياً",
                            color = TextWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "أضف أفلامك ومسلسلاتك المفضلة بالنقر على أيقونة الإشارة المرجعية",
                            color = TextGray,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                val openSideMenu = LocalOpenSideMenu.current
                val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    val colCount = ((maxWidth.value + 14f) / (135f + 14f)).toInt().coerceAtLeast(1)
                    LazyVerticalGrid(
                        state = state.favGridState,
                        columns = GridCells.Fixed(colCount),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(bottom = 30.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(favorites.distinctBy { it.id }, key = { _, it -> it.id }) { index, item ->
                            val isRightEdge = if (isRtl) index % colCount == 0 else index % colCount == colCount - 1
                            val edgeRequester = remember(item.id) { FocusRequester() }
                            FocusableCard(
                                item = item.toTmdbItem(),
                                onClick = {
                                    state.lastFocusedTab = 0
                                    state.lastFocusedItemId = item.id
                                    onItemClick(item.toTmdbItem())
                                },
                                modifier = Modifier
                                    .then(
                                        if (isRightEdge) {
                                            Modifier
                                                .focusRequester(edgeRequester)
                                                .openSideMenuOnRightEdge(openSideMenu, edgeRequester)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .then(
                                        if (state.lastFocusedTab == 0 && state.lastFocusedItemId == item.id) {
                                            Modifier.focusRequester(restoreFocusRequester)
                                        } else {
                                            Modifier
                                        }
                                    ),
                                width = 135,
                                height = 210
                            )
                        }
                    }
                }
            }
        } else {
            // History
            if (history.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = TextGray,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "لا توجد مشاهدات سابقة",
                            color = TextWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "أي فيلم أو حلقة تبدأ بمشاهدتها ستظهر هنا تلقائياً",
                            color = TextGray,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                val openSideMenu = LocalOpenSideMenu.current
                val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    val colCount = ((maxWidth.value + 14f) / (135f + 14f)).toInt().coerceAtLeast(1)
                    LazyVerticalGrid(
                        state = state.histGridState,
                        columns = GridCells.Fixed(colCount),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(bottom = 30.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(history.distinctBy { it.id }, key = { _, it -> it.id }) { index, h ->
                            val isRightEdge = if (isRtl) index % colCount == 0 else index % colCount == colCount - 1
                            val edgeRequester = remember(h.id) { FocusRequester() }
                            val tmdbItem = TmdbItem(
                                id = h.id,
                                title = if (!h.isTv) h.title else null,
                                name = if (h.isTv) h.title else null,
                                posterPath = h.posterPath,
                                mediaType = if (h.isTv) "tv" else "movie"
                            )
                            FocusableCard(
                                item = tmdbItem,
                                onClick = {
                                    state.lastFocusedTab = 1
                                    state.lastFocusedItemId = h.id
                                    onItemClick(tmdbItem)
                                },
                                modifier = Modifier
                                    .then(
                                        if (isRightEdge) {
                                            Modifier
                                                .focusRequester(edgeRequester)
                                                .openSideMenuOnRightEdge(openSideMenu, edgeRequester)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .then(
                                        if (state.lastFocusedTab == 1 && state.lastFocusedItemId == h.id) {
                                            Modifier.focusRequester(restoreFocusRequester)
                                        } else {
                                            Modifier
                                        }
                                    ),
                                width = 135,
                                height = 210
                            )
                        }
                    }
                }
            }
        }
    }
}
