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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.extractor.ServerStreamResolver
import com.example.data.model.MediaCategory
import com.example.data.model.PlayerEpisodeRef
import com.example.data.model.PlayerSession
import com.example.data.model.StreamServer
import com.example.data.model.TmdbItem
import com.example.data.repository.TmdbRepository
import com.example.data.storage.FavoritesStorage
import com.example.ui.components.AppDestination
import com.example.ui.components.LocalOpenSideMenu
import com.example.ui.components.NavigationSoundPlayer
import com.example.ui.components.TvRightSideDrawer
import com.example.ui.components.keepAliveHidden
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
import kotlinx.coroutines.launch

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
        initCoilImageLoader()
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                CinemaApp()
            }
        }
    }

    private fun initCoilImageLoader() {
        if (isImageLoaderInitialized) return
        isImageLoaderInitialized = true
        val imageLoader = ImageLoader.Builder(applicationContext)
            .memoryCache {
                MemoryCache.Builder(applicationContext)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(applicationContext.cacheDir.resolve("image_cache"))
                    .maxSizeBytes(150L * 1024L * 1024L)
                    .build()
            }
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
        Coil.setImageLoader(imageLoader)
    }

    companion object {
        @Volatile
        private var isImageLoaderInitialized = false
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

    var currentDestination by remember { mutableStateOf(AppDestination.HOME) }
    var visitedDestinations by remember { mutableStateOf(setOf(AppDestination.HOME)) }
    var selectedCategoryForAll by remember { mutableStateOf<CategoryAllLaunchData?>(null) }
    var selectedItemForDetails by remember { mutableStateOf<TmdbItem?>(null) }
    var playerSession by remember { mutableStateOf<PlayerSession?>(null) }
    var resolveNonce by remember { mutableStateOf(0) }

    val isMainObscured = selectedCategoryForAll != null || selectedItemForDetails != null || playerSession != null

    LaunchedEffect(playerSession != null) {
        NavigationSoundPlayer.isInVideoPlayer = (playerSession != null)
    }

    // Resolve stream whenever a new session starts or server/episode changes
    LaunchedEffect(
        resolveNonce,
        playerSession?.tmdbId,
        playerSession?.season,
        playerSession?.episode,
        playerSession?.activeServerIndex,
        playerSession?.customUrl
    ) {
        val current = playerSession ?: return@LaunchedEffect
        if (!current.isResolving) return@LaunchedEffect
        val resolved = ServerStreamResolver.resolve(current)
        if (playerSession?.tmdbId == current.tmdbId &&
            playerSession?.season == current.season &&
            playerSession?.episode == current.episode &&
            playerSession?.activeServerIndex == current.activeServerIndex &&
            playerSession?.customUrl == current.customUrl
        ) {
            playerSession = playerSession?.copy(
                isResolving = false,
                resolution = resolved
            )
        }
    }

    fun launchPlayer(
        tmdbId: Int,
        title: String,
        isTv: Boolean,
        season: Int = 1,
        episode: Int = 1,
        customUrl: String? = null,
        initialServerId: String? = null,
        posterPath: String? = null,
        backdropPath: String? = null,
        episodes: List<PlayerEpisodeRef> = emptyList(),
        initialPositionMs: Long = 0L
    ) {
        val orderedServers = StreamServer.orderedWithFavorite(favoriteServerId)
        val initialIdx = initialServerId?.let { id ->
            orderedServers.indexOfFirst { it.id == id }.takeIf { it >= 0 }
        } ?: 0
        val safeSeason = season.coerceAtLeast(1)
        val safeEpisode = episode.coerceAtLeast(1)
        val epIndex = if (isTv && episodes.isNotEmpty()) {
            episodes.indexOfFirst { it.season == safeSeason && it.episode == safeEpisode }
        } else {
            -1
        }
        val subtitle = if (isTv) "الموسم $safeSeason • الحلقة $safeEpisode" else ""
        playerSession = PlayerSession(
            tmdbId = tmdbId,
            title = title,
            subtitle = subtitle,
            isTv = isTv,
            season = safeSeason,
            episode = safeEpisode,
            posterPath = posterPath,
            backdropPath = backdropPath,
            customUrl = customUrl,
            servers = orderedServers,
            activeServerIndex = initialIdx,
            episodes = episodes,
            currentEpisodeIndex = epIndex,
            resumePositionMs = initialPositionMs,
            isResolving = true,
            resolution = null,
            failedDirectUrls = emptySet()
        )
        resolveNonce++
    }

    // Preserved screen states & D-Pad focus memory across navigation
    val homeState = remember { HomeScreenState() }
    val moviesState = remember { MoviesScreenState() }
    val tvShowsState = remember { TvShowsScreenState() }
    val favoritesState = remember { FavoritesScreenState() }
    val searchState = remember { SearchScreenState() }

    fun markDestinationPendingRestore(dest: AppDestination) {
        when (dest) {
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

    fun markActiveDestinationPendingRestore() {
        markDestinationPendingRestore(currentDestination)
    }

    fun switchDestination(dest: AppDestination) {
        visitedDestinations = visitedDestinations + dest
        if (dest != currentDestination) {
            sideMenuReturnFocusRequester = null
            NavigationSoundPlayer.suppressFocusMoveSound()
            currentDestination = dest
            markDestinationPendingRestore(dest)
        }
    }

    LaunchedEffect(isSideMenuOpen) {
        if (wasSideMenuOpen && !isSideMenuOpen) {
            val target = sideMenuReturnFocusRequester
            if (target != null) {
                NavigationSoundPlayer.suppressFocusMoveSound()
                withFrameNanos {}
                NavigationSoundPlayer.suppressFocusMoveSound()
                runCatching { target.requestFocus() }
            }
        }
        wasSideMenuOpen = isSideMenuOpen
    }

    val homeCoroutineScope = rememberCoroutineScope()
    var lastBackPressTime by remember { mutableStateOf(0L) }

    // Base BackHandler for main tabs (lowest priority; overlays composed below override it)
    BackHandler(enabled = !isMainObscured && !isSideMenuOpen) {
        if (currentDestination != AppDestination.HOME) {
            switchDestination(AppDestination.HOME)
        } else {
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

    BackHandler(enabled = !isMainObscured && isSideMenuOpen) {
        NavigationSoundPlayer.suppressFocusMoveSound()
        isSideMenuOpen = false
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

    // Layered root container keeps visited tabs, CategoryAllScreen, and MediaDetailsScreen alive
    // in memory via keepAliveHidden so pressing Back never tears down or recomposes heavy lists.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBlack)
    ) {
        // Layer 1: Main Leanback TV Scaffold with kept-alive tabs & right-side navigation drawer
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .keepAliveHidden(isMainObscured),
            containerColor = CinemaBlack
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(CinemaBlack)
            ) {
                CompositionLocalProvider(LocalOpenSideMenu provides openSideMenu) {
                    if (AppDestination.HOME in visitedDestinations) {
                        val isHomeVisible = currentDestination == AppDestination.HOME
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .keepAliveHidden(!isHomeVisible)
                        ) {
                            HomeScreen(
                                repository = repository,
                                onItemClick = { item -> selectedItemForDetails = item },
                                onPlayItem = { item ->
                                    val resumePos = storage.getSavedPosition(item.id, item.isTvShow, 1, 1)
                                    storage.addToHistory(item, 1, 1)
                                    launchPlayer(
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
                                    launchPlayer(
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
                                state = homeState,
                                isVisible = isHomeVisible && !isMainObscured
                            )
                        }
                    }

                    if (AppDestination.MOVIES in visitedDestinations) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .keepAliveHidden(currentDestination != AppDestination.MOVIES)
                        ) {
                            MoviesScreen(
                                repository = repository,
                                onItemClick = { item -> selectedItemForDetails = item },
                                onPlayItem = { item ->
                                    val resumePos = storage.getSavedPosition(item.id, false, 1, 1)
                                    storage.addToHistory(item, 1, 1)
                                    launchPlayer(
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
                        }
                    }

                    if (AppDestination.TV_SHOWS in visitedDestinations) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .keepAliveHidden(currentDestination != AppDestination.TV_SHOWS)
                        ) {
                            TvShowsScreen(
                                repository = repository,
                                onItemClick = { item -> selectedItemForDetails = item },
                                onPlayItem = { item ->
                                    val resumePos = storage.getSavedPosition(item.id, true, 1, 1)
                                    storage.addToHistory(item, 1, 1)
                                    launchPlayer(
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
                        }
                    }

                    if (AppDestination.SEARCH in visitedDestinations) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .keepAliveHidden(currentDestination != AppDestination.SEARCH)
                        ) {
                            SearchScreen(
                                repository = repository,
                                onItemClick = { item -> selectedItemForDetails = item },
                                state = searchState
                            )
                        }
                    }

                    if (AppDestination.FAVORITES in visitedDestinations) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .keepAliveHidden(currentDestination != AppDestination.FAVORITES)
                        ) {
                            FavoritesScreen(
                                storage = storage,
                                onItemClick = { item -> selectedItemForDetails = item },
                                state = favoritesState
                            )
                        }
                    }

                    if (currentDestination == AppDestination.EXTRACTOR) {
                        ExtractorScreen(
                            onPlayCustomUrl = { url, title ->
                                launchPlayer(
                                    tmdbId = 0,
                                    title = title,
                                    isTv = false,
                                    customUrl = url
                                )
                            },
                            onPlayTmdb = { tmdbId, isTv, season, episode, title, serverId ->
                                val resumePos = storage.getSavedPosition(tmdbId, isTv, season, episode)
                                launchPlayer(
                                    tmdbId = tmdbId,
                                    title = title,
                                    isTv = isTv,
                                    season = season,
                                    episode = episode,
                                    initialServerId = serverId,
                                    initialPositionMs = resumePos
                                )
                            },
                            favoriteServerId = favoriteServerId,
                            onSaveFavoriteServer = { server -> storage.setFavoriteServer(server.id) }
                        )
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
                        isSideMenuOpen = false
                        switchDestination(dest)
                    },
                    onDismiss = {
                        NavigationSoundPlayer.suppressFocusMoveSound()
                        isSideMenuOpen = false
                    }
                )
            }
        }

        // Layer 2: CategoryAllScreen (kept alive when MediaDetailsScreen or PlayerScreen opens on top)
        val catData = selectedCategoryForAll
        if (catData != null) {
            val isCatVisible = selectedItemForDetails == null && playerSession == null
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CinemaBlack)
                    .keepAliveHidden(!isCatVisible)
            ) {
                CategoryAllScreen(
                    category = catData.category,
                    title = catData.title,
                    initialItems = catData.initialItems,
                    repository = repository,
                    state = catData.state,
                    isVisible = isCatVisible,
                    onItemClick = { item -> selectedItemForDetails = item },
                    onBack = {
                        NavigationSoundPlayer.suppressFocusMoveSound()
                        selectedCategoryForAll = null
                        markActiveDestinationPendingRestore()
                    }
                )
            }
        }

        // Layer 3: MediaDetailsScreen (kept alive when PlayerScreen opens on top)
        val detailsItem = selectedItemForDetails
        if (detailsItem != null) {
            val isDetailsVisible = playerSession == null
            val closeDetails = {
                NavigationSoundPlayer.suppressFocusMoveSound()
                selectedItemForDetails = null
                val openCategory = selectedCategoryForAll
                if (openCategory != null) {
                    if (openCategory.state.lastFocusedItemId != null) {
                        openCategory.state.pendingRestore = true
                    }
                } else {
                    markActiveDestinationPendingRestore()
                }
            }
            BackHandler(enabled = isDetailsVisible) {
                closeDetails()
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CinemaBlack)
                    .keepAliveHidden(!isDetailsVisible)
            ) {
                MediaDetailsScreen(
                    item = detailsItem,
                    isFavorite = favorites.any { it.id == detailsItem.id },
                    repository = repository,
                    favoriteServerId = favoriteServerId,
                    onSaveFavoriteServer = { server -> storage.setFavoriteServer(server.id) },
                    onBack = { closeDetails() },
                    onPlay = { season, episode, serverId, episodes ->
                        val resumePos = storage.getSavedPosition(detailsItem.id, detailsItem.isTvShow, season, episode)
                        storage.addToHistory(detailsItem, season, episode, serverId)
                        launchPlayer(
                            tmdbId = detailsItem.id,
                            title = detailsItem.displayTitle,
                            isTv = detailsItem.isTvShow,
                            season = season,
                            episode = episode,
                            initialServerId = serverId,
                            posterPath = detailsItem.posterPath,
                            backdropPath = detailsItem.backdropPath,
                            episodes = episodes,
                            initialPositionMs = resumePos
                        )
                    },
                    onToggleFavorite = {
                        storage.toggleFavorite(detailsItem)
                    },
                    onItemClick = { newItem ->
                        selectedItemForDetails = newItem
                    },
                    isVisible = isDetailsVisible
                )
            }
        }

        // Layer 4: New Dual-Mode PlayerScreen
        val activeSession = playerSession
        if (activeSession != null) {
            PlayerScreen(
                session = activeSession,
                autoPlayNext = true,
                onBack = {
                    storage.flushHistoryToUi()
                    NavigationSoundPlayer.suppressFocusMoveSound()
                    playerSession = null
                    if (selectedItemForDetails == null && selectedCategoryForAll == null) {
                        markActiveDestinationPendingRestore()
                    }
                },
                onSwitchServer = { serverIdx ->
                    val current = playerSession ?: return@PlayerScreen
                    if (serverIdx in current.servers.indices) {
                        playerSession = current.copy(
                            activeServerIndex = serverIdx,
                            isResolving = true,
                            resolution = null,
                            failedDirectUrls = emptySet(),
                            failedDirectServerIds = emptySet()
                        )
                        resolveNonce++
                    }
                },
                onStreamIntercepted = { directResolution ->
                    val current = playerSession ?: return@PlayerScreen
                    val activeServerId = current.activeServer?.id.orEmpty()
                    val effectiveServerId = directResolution.serverId.ifBlank { activeServerId }
                    val matchesCurrent = current.customUrl != null && effectiveServerId == "custom" ||
                        effectiveServerId == activeServerId ||
                        activeServerId.isBlank()
                    val baseUrl = ServerStreamResolver.stripQueryParams(directResolution.streamUrl)
                    if (matchesCurrent &&
                        current.resolution is com.example.data.model.StreamResolution.WebEmbed &&
                        (effectiveServerId.isBlank() || effectiveServerId !in current.failedDirectServerIds) &&
                        directResolution.streamUrl !in current.failedDirectUrls &&
                        baseUrl !in current.failedDirectUrls
                    ) {
                        playerSession = current.copy(
                            isResolving = false,
                            resolution = directResolution
                        )
                    }
                },
                onFallbackToWeb = { failedUrl ->
                    val current = playerSession ?: return@PlayerScreen
                    val updatedFailed = if (!failedUrl.isNullOrBlank()) {
                        current.failedDirectUrls + failedUrl + ServerStreamResolver.stripQueryParams(failedUrl)
                    } else {
                        current.failedDirectUrls
                    }
                    val activeServerId = current.activeServer?.id
                    val updatedFailedServers = if (!activeServerId.isNullOrBlank()) {
                        current.failedDirectServerIds + activeServerId
                    } else {
                        current.failedDirectServerIds
                    }
                    val webFallback = ServerStreamResolver.buildFallbackWebResolution(current)
                    playerSession = current.copy(
                        isResolving = false,
                        resolution = webFallback,
                        failedDirectUrls = updatedFailed,
                        failedDirectServerIds = updatedFailedServers
                    )
                },
                onNextEpisode = {
                    val current = playerSession ?: return@PlayerScreen false
                    val nextIdx = current.currentEpisodeIndex + 1
                    val nextEp = current.episodes.getOrNull(nextIdx) ?: return@PlayerScreen false
                    val nextResume = storage.getSavedPosition(current.tmdbId, true, nextEp.season, nextEp.episode)
                    playerSession = current.copy(
                        season = nextEp.season,
                        episode = nextEp.episode,
                        subtitle = "الموسم ${nextEp.season} • الحلقة ${nextEp.episode}",
                        currentEpisodeIndex = nextIdx,
                        resumePositionMs = nextResume,
                        isResolving = true,
                        resolution = null,
                        failedDirectUrls = emptySet(),
                        failedDirectServerIds = emptySet()
                    )
                    resolveNonce++
                    true
                },
                onSaveProgress = { positionMs, durationMs ->
                    val current = playerSession ?: return@PlayerScreen
                    if (current.tmdbId > 0) {
                        storage.updateWatchProgress(
                            tmdbId = current.tmdbId,
                            title = current.title,
                            isTv = current.isTv,
                            season = current.season,
                            episode = current.episode,
                            positionMs = positionMs,
                            durationMs = durationMs,
                            posterPath = current.posterPath,
                            backdropPath = current.backdropPath,
                            serverId = current.activeServer?.id,
                            emitUiUpdate = false
                        )
                    }
                },
                onResolveImdbId = { tmdbId, isTv ->
                    repository.getImdbId(tmdbId, isTv)
                }
            )
        }
    }
}
