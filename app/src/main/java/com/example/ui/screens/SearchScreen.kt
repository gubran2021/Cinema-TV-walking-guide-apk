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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import com.example.ui.components.LocalOpenSideMenu
import com.example.ui.components.openSideMenuOnRightEdge
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TmdbItem
import com.example.data.repository.TmdbRepository
import com.example.ui.components.FocusableCard
import com.example.ui.state.SearchScreenState
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(
    repository: TmdbRepository,
    onItemClick: (TmdbItem) -> Unit,
    state: SearchScreenState = remember { SearchScreenState() },
    modifier: Modifier = Modifier
) {
    var isSearching by remember { mutableStateOf(false) }
    var lastQueriedText by remember { mutableStateOf(if (state.searchResults.isNotEmpty()) state.searchQuery.trim() else "") }
    val restoreFocusRequester = remember(state.lastFocusedItemId) { FocusRequester() }

    val quickTags = listOf(
        "Batman", "Spider-Man", "Fast", "Avatar", "Harry Potter",
        "Breaking Bad", "Game of Thrones", "Stranger Things", "Loki", "Wednesday"
    )

    // Debounced search (skips redundant re-query when returning to already-loaded results)
    LaunchedEffect(state.searchQuery) {
        val trimmed = state.searchQuery.trim()
        if (trimmed.length >= 2) {
            if (trimmed == lastQueriedText && state.searchResults.isNotEmpty()) return@LaunchedEffect
            delay(400)
            isSearching = true
            val res = repository.searchMulti(trimmed)
            state.searchResults = res.getOrDefault(emptyList())
            lastQueriedText = trimmed
            isSearching = false
        } else if (trimmed.isBlank()) {
            state.searchResults = emptyList()
            lastQueriedText = ""
            isSearching = false
        }
    }

    LaunchedEffect(state.pendingRestore, state.lastFocusedItemId, state.searchResults) {
        val targetId = state.lastFocusedItemId
        if (state.pendingRestore && targetId != null) {
            val targetIdx = state.searchResults.indexOfFirst { it.id == targetId }
            if (targetIdx >= 0) {
                val isVisible = state.gridState.layoutInfo.visibleItemsInfo.any { it.index == targetIdx }
                if (!isVisible) {
                    state.gridState.scrollToItem(targetIdx)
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
            .testTag("search_screen")
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Search Input Bar
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = { state.searchQuery = it },
            placeholder = { Text("ابحث عن أفلام، مسلسلات، عروض عالمية...", color = TextGray, fontSize = 14.sp) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = CinemaGold
                )
            },
            trailingIcon = {
                if (state.searchQuery.isNotBlank()) {
                    IconButton(onClick = { state.searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Clear",
                            tint = TextGray
                        )
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { /* triggered via debounce */ }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CinemaSurface,
                unfocusedContainerColor = CinemaSurface,
                focusedBorderColor = CinemaGold,
                unfocusedBorderColor = CinemaSurfaceVariant,
                focusedTextColor = TextWhite,
                unfocusedTextColor = TextWhite
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_input_field")
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Quick Suggestion Chips
        Text(
            text = "اقتراحات سريعة:",
            color = TextGray,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(6.dp))
        val openSideMenu = LocalOpenSideMenu.current
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(quickTags) { index, tag ->
                var isTagFocused by remember { mutableStateOf(false) }
                val isRightEdge = (isRtl && index == 0) || (!isRtl && index == quickTags.lastIndex)
                val edgeRequester = remember(tag) { FocusRequester() }
                Box(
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
                        .clip(RoundedCornerShape(8.dp))
                        .background(CinemaSurfaceVariant)
                        .border(
                            width = 1.dp,
                            color = if (isTagFocused) FocusBorderGlow else Color.Transparent,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .onFocusChanged { isTagFocused = it.isFocused }
                        .clickable { state.searchQuery = tag }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("search_tag_$tag")
                ) {
                    Text(
                        text = tag,
                        color = TextWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Results Section
        if (isSearching) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = CinemaGold)
            }
        } else if (state.searchQuery.isNotBlank() && state.searchResults.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = TextGray,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "لا توجد نتائج مطابقة لـ \"${state.searchQuery}\"",
                        color = TextWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "جرّب البحث باسم آخر أو عبر السيرفرات المباشرة",
                        color = TextGray,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val colCount = ((maxWidth.value + 14f) / (135f + 14f)).toInt().coerceAtLeast(1)
                LazyVerticalGrid(
                    state = state.gridState,
                    columns = GridCells.Fixed(colCount),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 30.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    gridItemsIndexed(
                        items = state.searchResults.distinctBy { "${it.isTvShow}_${it.id}" },
                        key = { _, it -> "${it.isTvShow}_${it.id}" }
                    ) { index, item ->
                        val isRightEdge = if (isRtl) index % colCount == 0 else index % colCount == colCount - 1
                        val edgeRequester = remember(item.id) { FocusRequester() }
                        FocusableCard(
                            item = item,
                            onClick = {
                                state.lastFocusedItemId = item.id
                                onItemClick(item)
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
                                    if (state.lastFocusedItemId == item.id) {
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
