package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MediaCategory
import com.example.data.model.TmdbItem
import com.example.data.repository.TmdbRepository
import com.example.ui.components.FocusableCard
import com.example.ui.state.FocusTarget
import com.example.ui.state.MoviesScreenState
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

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
    val columnCount = 6
    val rowsPerBatch = 6
    val itemsPerBatch = columnCount * rowsPerBatch // 36 posters (6 rows x 6 posters)

    val scope = rememberCoroutineScope()
    var activeLoadJob by remember { mutableStateOf<Job?>(null) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    val restoreFocusRequester = remember { FocusRequester() }
    val gridState = state.gridState

    fun loadBatch(targetTotalAligned: Int, cancelExisting: Boolean = false) {
        if (cancelExisting) {
            activeLoadJob?.cancel()
            activeLoadJob = null
        } else if (activeLoadJob?.isActive == true) {
            return
        }

        loadError = null
        isLoadingMore = true
        activeLoadJob = scope.launch {
            try {
                var pagesFetched = 0
                while (state.hasMoreNewOnStreaming && pagesFetched < 6) {
                    val alignedCount = (state.newOnStreamingMovies.size / columnCount) * columnCount
                    if (alignedCount >= targetTotalAligned) break

                    val nextPage = state.newOnStreamingPage + 1
                    val result = repository.getNewOnStreamingMovies(page = nextPage)
                    if (result.isFailure) {
                        loadError = result.exceptionOrNull()?.localizedMessage
                            ?: "تعذر تحميل قائمة الأفلام، يرجى إعادة المحاولة"
                        break
                    }
                    val fetched = result.getOrDefault(emptyList())
                    if (fetched.isEmpty()) {
                        state.hasMoreNewOnStreaming = false
                        break
                    }
                    val prevSize = state.newOnStreamingMovies.size
                    state.newOnStreamingMovies = (state.newOnStreamingMovies + fetched).distinctBy { it.id }
                    state.newOnStreamingPage = nextPage
                    state.hasLoadedOnce = true
                    pagesFetched++
                    if (state.newOnStreamingMovies.size == prevSize && pagesFetched >= 2) break
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                loadError = e.localizedMessage ?: "حدث خطأ أثناء تحميل الأفلام"
            } finally {
                isLoadingMore = false
                activeLoadJob = null
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeLoadJob?.cancel()
        }
    }

    LaunchedEffect(Unit) {
        val currentAligned = (state.newOnStreamingMovies.size / columnCount) * columnCount
        if (state.hasMoreNewOnStreaming && currentAligned < itemsPerBatch) {
            loadBatch(targetTotalAligned = itemsPerBatch)
        }
    }

    // Keep full aligned rows of 6 before the "عرض المزيد من الأفلام" button while more pages exist
    val displayedItems by remember(state.newOnStreamingMovies, state.hasMoreNewOnStreaming) {
        derivedStateOf {
            if (state.hasMoreNewOnStreaming && state.newOnStreamingMovies.size >= columnCount) {
                val alignedCount = (state.newOnStreamingMovies.size / columnCount) * columnCount
                state.newOnStreamingMovies.take(alignedCount)
            } else {
                state.newOnStreamingMovies
            }
        }
    }

    val targetCardId = (state.lastFocusTarget as? FocusTarget.RowCard)
        ?.takeIf { it.category == MediaCategory.NEW_ON_STREAMING_MOVIES }
        ?.itemId

    LaunchedEffect(state.pendingRestore, targetCardId, displayedItems.isNotEmpty()) {
        if (state.pendingRestore && targetCardId != null && displayedItems.isNotEmpty()) {
            val targetIdx = displayedItems.indexOfFirst { it.id == targetCardId }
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaBlack)
            .padding(horizontal = 24.dp)
            .testTag("movies_screen")
    ) {
        if (isLoadingMore && displayedItems.isEmpty() && loadError == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CinemaGold)
            }
        } else if (loadError != null && displayedItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = loadError ?: "", color = CinemaRed, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            state.hasMoreNewOnStreaming = true
                            loadBatch(targetTotalAligned = itemsPerBatch, cancelExisting = true)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                        modifier = Modifier.testTag("movies_retry_button")
                    ) {
                        Text("إعادة المحاولة")
                    }
                }
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                val defaultCardWidth = 145.dp
                val defaultCardHeight = 220.dp
                val spacingDp = if (maxWidth >= 720.dp) 14.dp else 8.dp
                val naturalGridWidth = defaultCardWidth * columnCount + spacingDp * (columnCount - 1)
                val useExactHomeSize = maxWidth >= naturalGridWidth
                val cardWidthDp = if (useExactHomeSize) {
                    defaultCardWidth
                } else {
                    ((maxWidth - spacingDp * (columnCount - 1)) / columnCount).coerceAtLeast(48.dp)
                }
                val cardHeightDp = if (useExactHomeSize) {
                    defaultCardHeight
                } else {
                    cardWidthDp * (defaultCardHeight / defaultCardWidth)
                }
                val cardWidthInt = cardWidthDp.value.toInt()
                val cardHeightInt = cardHeightDp.value.toInt()
                val gridWidthModifier = if (useExactHomeSize) {
                    Modifier.width(naturalGridWidth)
                } else {
                    Modifier.fillMaxWidth()
                }

                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(columnCount),
                    horizontalArrangement = Arrangement.spacedBy(spacingDp),
                    verticalArrangement = Arrangement.spacedBy(spacingDp),
                    contentPadding = PaddingValues(top = 14.dp, bottom = 36.dp),
                    modifier = gridWidthModifier.fillMaxHeight()
                ) {
                    itemsIndexed(displayedItems, key = { _, item -> item.id }) { _, item ->
                        FocusableCard(
                            item = item,
                            onClick = {
                                state.lastFocusTarget = FocusTarget.RowCard(
                                    MediaCategory.NEW_ON_STREAMING_MOVIES,
                                    item.id
                                )
                                onItemClick(item)
                            },
                            modifier = Modifier.then(
                                if (targetCardId == item.id) {
                                    Modifier.focusRequester(restoreFocusRequester)
                                } else {
                                    Modifier
                                }
                            ),
                            width = cardWidthInt,
                            height = cardHeightInt
                        )
                    }

                    if (state.hasMoreNewOnStreaming) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (loadError != null && !isLoadingMore) {
                                    Text(
                                        text = loadError ?: "",
                                        color = CinemaRed,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                }

                                if (isLoadingMore) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = CinemaGold,
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.5.dp
                                        )
                                        Text(
                                            text = "جاري تحميل المزيد...",
                                            color = TextGray,
                                            fontSize = 12.sp
                                        )
                                    }
                                } else {
                                    var isLoadMoreFocused by remember { mutableStateOf(false) }
                                    Button(
                                        onClick = {
                                            val currentAligned = (state.newOnStreamingMovies.size / columnCount) * columnCount
                                            loadBatch(targetTotalAligned = currentAligned + itemsPerBatch)
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isLoadMoreFocused) CinemaGold else CinemaRed,
                                            contentColor = if (isLoadMoreFocused) CinemaBlack else Color.White
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .onFocusChanged { isLoadMoreFocused = it.isFocused }
                                            .border(
                                                width = if (isLoadMoreFocused) 2.dp else 0.dp,
                                                color = if (isLoadMoreFocused) FocusBorderGlow else Color.Transparent,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .testTag("movies_load_more_button")
                                    ) {
                                        Text(
                                            text = "عرض المزيد من الأفلام",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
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
}
