package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.MediaCategory
import com.example.data.model.StreamServer
import com.example.data.model.TmdbItem
import com.example.data.repository.TmdbRepository
import com.example.data.storage.FavoritesStorage
import com.example.ui.components.AppDestination
import com.example.ui.components.TvTopBar
import com.example.ui.screens.CategoryAllScreen
import com.example.ui.screens.ExtractorScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MediaDetailsScreen
import com.example.ui.screens.MoviesScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.TvShowsScreen
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.MyApplicationTheme

data class PlayerLaunchData(
    val tmdbId: Int = 0,
    val title: String,
    val isTv: Boolean = false,
    val season: Int = 1,
    val episode: Int = 1,
    val customUrl: String? = null,
    val initialServerId: String? = null,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val initialPositionMs: Long = 0L
)

data class CategoryAllLaunchData(
    val category: MediaCategory,
    val title: String,
    val initialItems: List<TmdbItem>
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                CinemaApp()
            }
        }
    }
}

@Composable
fun CinemaApp() {
    val context = LocalContext.current
    val repository = remember { TmdbRepository() }
    val storage = remember { FavoritesStorage(context) }
    val favorites by storage.favorites.collectAsState()
    val history by storage.history.collectAsState()
    val favoriteServerId by storage.favoriteServerId.collectAsState()

    var currentDestination by remember { mutableStateOf(AppDestination.HOME) }
    var selectedCategoryForAll by remember { mutableStateOf<CategoryAllLaunchData?>(null) }
    var selectedItemForDetails by remember { mutableStateOf<TmdbItem?>(null) }
    var playerData by remember { mutableStateOf<PlayerLaunchData?>(null) }

    // When in PlayerScreen
    if (playerData != null) {
        val data = playerData!!
        PlayerScreen(
            title = data.title,
            tmdbId = data.tmdbId,
            isTv = data.isTv,
            initialSeason = data.season,
            initialEpisode = data.episode,
            customStreamUrl = data.customUrl,
            favoriteServerId = favoriteServerId,
            initialServerId = data.initialServerId,
            initialPositionMs = data.initialPositionMs,
            onSaveProgress = { season, episode, positionMs, durationMs, serverId ->
                storage.updateWatchProgress(
                    tmdbId = data.tmdbId,
                    title = data.title,
                    isTv = data.isTv,
                    season = season,
                    episode = episode,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    posterPath = data.posterPath,
                    backdropPath = data.backdropPath,
                    serverId = serverId
                )
            },
            onBack = { playerData = null }
        )
        return
    }

    // When in MediaDetailsScreen
    if (selectedItemForDetails != null) {
        val item = selectedItemForDetails!!
        BackHandler {
            selectedItemForDetails = null
        }

        MediaDetailsScreen(
            item = item,
            isFavorite = favorites.any { it.id == item.id },
            repository = repository,
            favoriteServerId = favoriteServerId,
            onSaveFavoriteServer = { server -> storage.setFavoriteServer(server.id) },
            onBack = { selectedItemForDetails = null },
            onPlay = { season, episode, serverId ->
                val resumePos = storage.getSavedPosition(item.id, item.isTvShow, season, episode)
                storage.addToHistory(item, season, episode, serverId)
                playerData = PlayerLaunchData(
                    tmdbId = item.id,
                    title = item.displayTitle,
                    isTv = item.isTvShow,
                    season = season,
                    episode = episode,
                    initialServerId = serverId,
                    posterPath = item.posterPath,
                    backdropPath = item.backdropPath,
                    initialPositionMs = resumePos
                )
            },
            onToggleFavorite = {
                storage.toggleFavorite(item)
            },
            onItemClick = { newItem ->
                selectedItemForDetails = newItem
            }
        )
        return
    }

    // When browsing All Movies / TV Shows for a row category
    if (selectedCategoryForAll != null) {
        val catData = selectedCategoryForAll!!
        CategoryAllScreen(
            category = catData.category,
            title = catData.title,
            initialItems = catData.initialItems,
            repository = repository,
            onItemClick = { item -> selectedItemForDetails = item },
            onBack = { selectedCategoryForAll = null }
        )
        return
    }

    // BackHandler for secondary tabs -> return to HOME
    if (currentDestination != AppDestination.HOME) {
        BackHandler {
            currentDestination = AppDestination.HOME
        }
    }

    // Main Leanback TV Layout
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = CinemaBlack,
        topBar = {
            TvTopBar(
                currentDestination = currentDestination,
                onNavigate = { dest ->
                    selectedCategoryForAll = null
                    currentDestination = dest
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(CinemaBlack)
        ) {
            AnimatedContent(
                targetState = currentDestination,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "screen_transition"
            ) { dest ->
                when (dest) {
                    AppDestination.HOME -> HomeScreen(
                        repository = repository,
                        onItemClick = { item -> selectedItemForDetails = item },
                        onPlayItem = { item ->
                            val resumePos = storage.getSavedPosition(item.id, item.isTvShow, 1, 1)
                            storage.addToHistory(item, 1, 1)
                            playerData = PlayerLaunchData(
                                tmdbId = item.id,
                                title = item.displayTitle,
                                isTv = item.isTvShow,
                                posterPath = item.posterPath,
                                backdropPath = item.backdropPath,
                                initialPositionMs = resumePos
                            )
                        },
                        onServerClick = { item -> selectedItemForDetails = item },
                        isFavorite = { id -> favorites.any { it.id == id } },
                        onToggleFavorite = { item -> storage.toggleFavorite(item) },
                        onSeeAllClick = { category, title, items ->
                            selectedCategoryForAll = CategoryAllLaunchData(category, title, items)
                        },
                        continueWatching = history,
                        onContinueWatchingClick = { h ->
                            val resumePos = storage.getSavedPosition(h.id, h.isTv, h.season, h.episode)
                            playerData = PlayerLaunchData(
                                tmdbId = h.id,
                                title = h.title,
                                isTv = h.isTv,
                                season = h.season,
                                episode = h.episode,
                                initialServerId = h.serverId,
                                posterPath = h.posterPath,
                                backdropPath = h.backdropPath,
                                initialPositionMs = resumePos
                            )
                        },
                        onRemoveContinueWatching = { h ->
                            storage.removeFromHistory(h.id)
                        }
                    )

                    AppDestination.MOVIES -> MoviesScreen(
                        repository = repository,
                        onItemClick = { item -> selectedItemForDetails = item },
                        onPlayItem = { item ->
                            val resumePos = storage.getSavedPosition(item.id, false, 1, 1)
                            storage.addToHistory(item, 1, 1)
                            playerData = PlayerLaunchData(
                                tmdbId = item.id,
                                title = item.displayTitle,
                                isTv = false,
                                posterPath = item.posterPath,
                                backdropPath = item.backdropPath,
                                initialPositionMs = resumePos
                            )
                        },
                        onServerClick = { item -> selectedItemForDetails = item },
                        isFavorite = { id -> favorites.any { it.id == id } },
                        onToggleFavorite = { item -> storage.toggleFavorite(item) },
                        onSeeAllClick = { category, title, items ->
                            selectedCategoryForAll = CategoryAllLaunchData(category, title, items)
                        }
                    )

                    AppDestination.TV_SHOWS -> TvShowsScreen(
                        repository = repository,
                        onItemClick = { item -> selectedItemForDetails = item },
                        onPlayItem = { item ->
                            val resumePos = storage.getSavedPosition(item.id, true, 1, 1)
                            storage.addToHistory(item, 1, 1)
                            playerData = PlayerLaunchData(
                                tmdbId = item.id,
                                title = item.displayTitle,
                                isTv = true,
                                posterPath = item.posterPath,
                                backdropPath = item.backdropPath,
                                initialPositionMs = resumePos
                            )
                        },
                        onServerClick = { item -> selectedItemForDetails = item },
                        isFavorite = { id -> favorites.any { it.id == id } },
                        onToggleFavorite = { item -> storage.toggleFavorite(item) },
                        onSeeAllClick = { category, title, items ->
                            selectedCategoryForAll = CategoryAllLaunchData(category, title, items)
                        }
                    )

                    AppDestination.SEARCH -> SearchScreen(
                        repository = repository,
                        onItemClick = { item -> selectedItemForDetails = item }
                    )

                    AppDestination.FAVORITES -> FavoritesScreen(
                        storage = storage,
                        onItemClick = { item -> selectedItemForDetails = item }
                    )

                    AppDestination.EXTRACTOR -> ExtractorScreen(
                        onPlayCustomUrl = { url, title ->
                            playerData = PlayerLaunchData(
                                title = title,
                                customUrl = url
                            )
                        },
                        onPlayTmdb = { tmdbId, isTv, season, episode, title ->
                            playerData = PlayerLaunchData(
                                tmdbId = tmdbId,
                                title = title,
                                isTv = isTv,
                                season = season,
                                episode = episode
                            )
                        },
                        favoriteServerId = favoriteServerId,
                        onSaveFavoriteServer = { server -> storage.setFavoriteServer(server.id) }
                    )
                }
            }
        }
    }
}
