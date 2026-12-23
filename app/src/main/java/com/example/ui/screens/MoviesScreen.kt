package com.example.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.data.model.MediaCategory
import com.example.data.model.TmdbItem
import com.example.data.repository.TmdbRepository
import com.example.ui.state.FocusTarget
import com.example.ui.state.MoviesScreenState

@Composable
fun MoviesScreen(
    repository: TmdbRepository,
    onItemClick: (TmdbItem) -> Unit,
    onPlayItem: (TmdbItem) -> Unit,
    onServerClick: (TmdbItem) -> Unit,
    isFavorite: (Int) -> Boolean,
    onToggleFavorite: (TmdbItem) -> Unit,
    onSeeAllClick: (MediaCategory, String, List<TmdbItem>) -> Unit = { _, _, _ -> },
    state: MoviesScreenState = remember { MoviesScreenState() },
    modifier: Modifier = Modifier
) {
    LaunchedEffect(state.pendingRestore) {
        if (state.pendingRestore) {
            if (state.categoryAllState.lastFocusedItemId != null) {
                state.categoryAllState.pendingRestore = true
            }
            state.pendingRestore = false
        }
    }

    CategoryAllScreen(
        category = MediaCategory.NEW_ON_STREAMING_MOVIES,
        title = "جديد على منصات البث",
        initialItems = state.categoryAllState.defaultItems,
        repository = repository,
        onItemClick = { item ->
            state.categoryAllState.lastFocusedItemId = item.id
            state.lastFocusTarget = FocusTarget.RowCard(
                MediaCategory.NEW_ON_STREAMING_MOVIES,
                item.id
            )
            onItemClick(item)
        },
        onBack = {},
        state = state.categoryAllState,
        modifier = modifier.testTag("movies_screen"),
        showBackButton = false,
        enableBackHandler = false,
        applyStatusBarsPadding = false
    )
}
