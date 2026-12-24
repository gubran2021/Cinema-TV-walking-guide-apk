package com.example

import android.app.Activity
import android.media.AudioManager
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.MediaCategory
import com.example.data.model.StreamServer
import com.example.data.model.TmdbItem
import com.example.data.repository.TmdbRepository
import com.example.data.storage.FavoritesStorage
import com.example.ui.components.AppDestination
import com.example.ui.components.LocalOpenSideMenu
import com.example.ui.components.NavigationSoundPlayer
import com.example.ui.components.TvRightSideDrawer
import com.example.ui.screens.CategoryAllScreen
import com.example.ui.screens.ExtractorScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MediaDetailsScreen
import com.example.ui.screens.MoviesScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.TvShowsScreen
import com.example.ui.state.CategoryAllState
import com.example.ui.state.FavoritesScreenState
import com.example.ui.state.HomeScreenState
import com.example.ui.state.MoviesScreenState
import com.example.ui.state.SearchScreenState
import com.example.ui.state.TvShowsScreenState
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
    val initialItems: List<TmdbItem>,
    val state: CategoryAllState = CategoryAllState(initialItems)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            android.util.Log.e("CinemaApp", "Crash intercepted on thread ${thread.name}", throwable)
            if (thread == android.os.Looper.getMainLooper().thread) {
                defaultHandler?.uncaughtException(thread, throwable)
            } else {
                android.util.Log.w("CinemaApp", "Suppressed non-fatal background crash: ${throwable.message}")
            }
        }

        NavigationSoundPlayer.init(this)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                CinemaApp()
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            NavigationSoundPlayer.release()
        }
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val isDpad = event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN ||
            event.keyCode == KeyEvent.KEYCODE_DPAD_UP ||
            event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
            event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (isDpad || event.keyCode == KeyEvent.KEYCODE_TAB) {
                val effect = when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> AudioManager.FX_FOCUS_NAVIGATION_UP
                    KeyEvent.KEYCODE_DPAD_DOWN -> AudioManager.FX_FOCUS_NAVIGATION_DOWN
                    KeyEvent.KEYCODE_DPAD_LEFT -> AudioManager.FX_FOCUS_NAVIGATION_LEFT
                    else -> AudioManager.FX_FOCUS_NAVIGATION_RIGHT
                }
                NavigationSoundPlayer.playMove(effectType = effect)
            } else if (event.repeatCount == 0 &&
                (event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                    event.keyCode == KeyEvent.KEYCODE_ENTER ||
                    event.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER)
            ) {
                NavigationSoundPlayer.playClick()
            }
        }
        return if (isDpad) {
            try {
                super.dispatchKeyEvent(event)
            } catch (e: Exception) {
                android.util.Log.e("CinemaApp", "Suppressed D-Pad focus crash for key ${event.keyCode}", e)
                true
            }
        } else {
            super.dispatchKeyEvent(event)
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
    val savedHwAccelMode by storage.hwAccelMode.collectAsState()

    var currentDestination by remember { mutableStateOf(AppDestination.HOME) }
    var selectedCategoryForAll by remember { mutableStateOf<CategoryAllLaunchData?>(null) }
    var selectedItemForDetails by remember { mutableStateOf<TmdbItem?>(null) }
    var playerData by remember { mutableStateOf<PlayerLaunchData?>(null) }

    LaunchedEffect(playerData != null) {
        NavigationSoundPlayer.isInVideoPlayer = (playerData != null)
    }

    // Preserved screen states & D-Pad focus memory across navigation
    val homeState = remember { HomeScreenState() }
    val moviesState = remember { MoviesScreenState() }
    val tvShowsState = remember { TvShowsScreenState() }
    val favoritesState = remember { FavoritesScreenState() }
    val searchState = remember { SearchScreenState() }

    fun markActiveDestinationPendingRestore() {
        when (currentDestination) {
            AppDestination.HOME -> if (homeState.lastFocusTarget != null) homeState.pendingRestore = true
            AppDestination.MOVIES -> if (moviesState.lastFocusTarget != null) moviesState.pendingRestore = true
            AppDestination.TV_SHOWS -> if (tvShowsState.lastFocusTarget != null) tvShowsState.pendingRestore = true
            AppDestination.FAVORITES -> if (favoritesState.lastFocusedItemId != null) favoritesState.pendingRestore = true
            AppDestination.SEARCH -> if (searchState.lastFocusedItemId != null) searchState.pendingRestore = true
            AppDestination.EXTRACTOR -> Unit
        }
    }

    var isSideMenuOpen by remember { mutableStateOf(false) }
    var wasSideMenuOpen by remember { mutableStateOf(false) }
    var sideMenuReturnFocusRequester by remember { mutableStateOf<FocusRequester?>(null) }

    LaunchedEffect(isSideMenuOpen) {
        if (wasSideMenuOpen && !isSideMenuOpen) {
            val target = sideMenuReturnFocusRequester
            if (target != null) {
                NavigationSoundPlayer.suppressFocusMoveSound()
                withFrameNanos {}
                withFrameNanos {}
                NavigationSoundPlayer.suppressFocusMoveSound()
                runCatching { target.requestFocus() }
            }
        }
        wasSideMenuOpen = isSideMenuOpen
    }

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
            initialHwAccelMode = savedHwAccelMode,
            onSaveHwAccelMode = { modeName -> storage.setHwAccelMode(modeName) },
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
            onBack = {
                playerData = null
                if (selectedItemForDetails == null && selectedCategoryForAll == null) {
                    markActiveDestinationPendingRestore()
                }
            }
        )
        return
    }

    // When in MediaDetailsScreen
    if (selectedItemForDetails != null) {
        val item = selectedItemForDetails!!
        val closeDetails = {
            selectedItemForDetails = null
            val catData = selectedCategoryForAll
            if (catData != null) {
                if (catData.state.lastFocusedItemId != null) {
                    catData.state.pendingRestore = true
                }
            } else {
                markActiveDestinationPendingRestore()
            }
        }
        BackHandler {
            closeDetails()
        }

        MediaDetailsScreen(
            item = item,
            isFavorite = favorites.any { it.id == item.id },
            repository = repository,
            favoriteServerId = favoriteServerId,
            onSaveFavoriteServer = { server -> storage.setFavoriteServer(server.id) },
            onBack = { closeDetails() },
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
            state = catData.state,
            onItemClick = { item -> selectedItemForDetails = item },
            onBack = {
                selectedCategoryForAll = null
                markActiveDestinationPendingRestore()
            }
        )
        return
    }

    val homeCoroutineScope = rememberCoroutineScope()
    var lastBackPressTime by remember { mutableStateOf(0L) }

    // BackHandler for secondary tabs -> return to HOME
    if (currentDestination != AppDestination.HOME) {
        BackHandler {
            currentDestination = AppDestination.HOME
        }
    } else {
        // Prevent accidental sudden exit from Home screen
        BackHandler {
            if (homeState.scrollState.value > 150) {
                homeCoroutineScope.launch {
                    homeState.scrollState.animateScrollTo(0)
                }
            } else {
                val now = System.currentTimeMillis()
                if (now - lastBackPressTime < 2000L) {
                    (context as? Activity)?.finish()
                } else {
                    lastBackPressTime = now
                    Toast.makeText(context, "اضغط مرة أخرى للخروج من التطبيق", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    if (isSideMenuOpen) {
        BackHandler {
            isSideMenuOpen = false
        }
    }

    val openSideMenu: (FocusRequester?) -> Unit = { returnTarget ->
        if (!isSideMenuOpen) {
            if (returnTarget != null) {
                sideMenuReturnFocusRequester = returnTarget
            }
            NavigationSoundPlayer.suppressFocusMoveSound()
            isSideMenuOpen = true
        }
    }

    // Main Leanback TV Layout with hidden right-side navigation drawer
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = CinemaBlack
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(CinemaBlack)
        ) {
            CompositionLocalProvider(LocalOpenSideMenu provides openSideMenu) {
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
                        },
                        state = homeState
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
                        },
                        state = moviesState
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
                        },
                        state = tvShowsState
                    )

                    AppDestination.SEARCH -> SearchScreen(
                        repository = repository,
                        onItemClick = { item -> selectedItemForDetails = item },
                        state = searchState
                    )

                    AppDestination.FAVORITES -> FavoritesScreen(
                        storage = storage,
                        onItemClick = { item -> selectedItemForDetails = item },
                        state = favoritesState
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

            TvRightSideDrawer(
                isOpen = isSideMenuOpen,
                currentDestination = currentDestination,
                onNavigate = { dest ->
                    selectedCategoryForAll = null
                    homeState.pendingRestore = false
                    moviesState.pendingRestore = false
                    tvShowsState.pendingRestore = false
                    favoritesState.pendingRestore = false
                    searchState.pendingRestore = false
                    if (dest != currentDestination) {
                        sideMenuReturnFocusRequester = null
                    }
                    isSideMenuOpen = false
                    currentDestination = dest
                },
                onDismiss = {
                    NavigationSoundPlayer.suppressFocusMoveSound()
                    isSideMenuOpen = false
                }
            )
        }
    }
}
