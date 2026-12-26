package com.example.data.storage

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.TmdbItem
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors

data class SavedMediaItem(
    val id: Int,
    val title: String,
    val posterPath: String?,
    val backdropPath: String?,
    val isTv: Boolean,
    val year: String,
    val voteAverage: Double?
) {
    fun toTmdbItem(): TmdbItem = TmdbItem(
        id = id,
        title = if (!isTv) title else null,
        name = if (isTv) title else null,
        posterPath = posterPath,
        backdropPath = backdropPath,
        mediaType = if (isTv) "tv" else "movie",
        releaseDate = if (!isTv) year else null,
        firstAirDate = if (isTv) year else null,
        voteAverage = voteAverage
    )
}

data class HistoryItem(
    val id: Int,
    val title: String,
    val posterPath: String?,
    val isTv: Boolean,
    val season: Int = 1,
    val episode: Int = 1,
    val timestamp: Long = System.currentTimeMillis(),
    val backdropPath: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val serverId: String? = null
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val remainingMinutes: Int
        get() = if (durationMs > positionMs) ((durationMs - positionMs) / 60_000L).toInt().coerceAtLeast(1) else 0

    val displayImagePath: String?
        get() = backdropPath?.takeIf { it.isNotBlank() } ?: posterPath

    val fullImageUrl: String?
        get() = displayImagePath?.let { path ->
            if (backdropPath?.isNotBlank() == true) {
                "https://image.tmdb.org/t/p/w780$path"
            } else {
                "https://image.tmdb.org/t/p/w500$path"
            }
        }
}

class FavoritesStorage(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("cinema_tv_prefs", Context.MODE_PRIVATE)
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

    private val favoriteListType = Types.newParameterizedType(List::class.java, SavedMediaItem::class.java)
    private val favoriteAdapter = moshi.adapter<List<SavedMediaItem>>(favoriteListType)

    private val historyListType = Types.newParameterizedType(List::class.java, HistoryItem::class.java)
    private val historyAdapter = moshi.adapter<List<HistoryItem>>(historyListType)

    private val _favorites = MutableStateFlow<List<SavedMediaItem>>(emptyList())
    val favorites: StateFlow<List<SavedMediaItem>> = _favorites.asStateFlow()

    private val _history = MutableStateFlow<List<HistoryItem>>(emptyList())
    val history: StateFlow<List<HistoryItem>> = _history.asStateFlow()

    @Volatile
    private var latestHistory: List<HistoryItem> = emptyList()

    private val _favoriteServerId = MutableStateFlow<String?>(prefs.getString("favorite_server_id", null))
    val favoriteServerId: StateFlow<String?> = _favoriteServerId.asStateFlow()

    private val _hwAccelMode = MutableStateFlow(prefs.getString("hw_accel_mode", "HW_PLUS") ?: "HW_PLUS")
    val hwAccelMode: StateFlow<String> = _hwAccelMode.asStateFlow()

    private val _videoQualityMode = MutableStateFlow(prefs.getString("video_quality_mode", "AUTO") ?: "AUTO")
    val videoQualityMode: StateFlow<String> = _videoQualityMode.asStateFlow()

    private val _preferredQualityHeight = MutableStateFlow(prefs.getInt("preferred_quality_height", 0))
    val preferredQualityHeight: StateFlow<Int> = _preferredQualityHeight.asStateFlow()

    private val storageExecutor = Executors.newSingleThreadExecutor()

    init {
        loadFavorites()
        loadHistory()
    }

    private fun loadFavorites() {
        val json = prefs.getString("favorites_json", null)
        if (!json.isNullOrBlank()) {
            runCatching {
                favoriteAdapter.fromJson(json)?.let {
                    _favorites.value = it
                }
            }
        }
    }

    private fun loadHistory() {
        val json = prefs.getString("history_json", null)
        if (!json.isNullOrBlank()) {
            runCatching {
                historyAdapter.fromJson(json)?.let {
                    latestHistory = it
                    _history.value = it
                }
            }
        }
    }

    fun isFavorite(id: Int): Boolean {
        return _favorites.value.any { it.id == id }
    }

    fun toggleFavorite(item: TmdbItem) {
        val current = _favorites.value.toMutableList()
        val index = current.indexOfFirst { it.id == item.id }
        if (index >= 0) {
            current.removeAt(index)
        } else {
            current.add(
                0,
                SavedMediaItem(
                    id = item.id,
                    title = item.displayTitle,
                    posterPath = item.posterPath,
                    backdropPath = item.backdropPath,
                    isTv = item.isTvShow,
                    year = item.year,
                    voteAverage = item.voteAverage
                )
            )
        }
        _favorites.value = current
        saveFavorites(current)
    }

    fun addToHistory(item: TmdbItem, season: Int = 1, episode: Int = 1, serverId: String? = null) {
        val current = latestHistory.toMutableList()
        val existing = current.firstOrNull { it.id == item.id }
        val sameEpisode = existing != null &&
            existing.isTv == item.isTvShow &&
            existing.season == season &&
            existing.episode == episode
        current.removeAll { it.id == item.id }
        current.add(
            0,
            HistoryItem(
                id = item.id,
                title = item.displayTitle,
                posterPath = item.posterPath ?: existing?.posterPath,
                isTv = item.isTvShow,
                season = season,
                episode = episode,
                timestamp = System.currentTimeMillis(),
                backdropPath = item.backdropPath ?: existing?.backdropPath,
                positionMs = if (sameEpisode) existing.positionMs else 0L,
                durationMs = if (sameEpisode) existing.durationMs else 0L,
                serverId = serverId ?: if (sameEpisode) existing.serverId else null
            )
        )
        // Keep last 30
        val trimmed = current.take(30)
        latestHistory = trimmed
        _history.value = trimmed
        saveHistory(trimmed)
    }

    fun updateWatchProgress(
        tmdbId: Int,
        title: String,
        isTv: Boolean,
        season: Int,
        episode: Int,
        positionMs: Long,
        durationMs: Long,
        posterPath: String? = null,
        backdropPath: String? = null,
        serverId: String? = null,
        emitUiUpdate: Boolean = true
    ) {
        if (tmdbId <= 0 || positionMs < 3_000L) return
        val current = latestHistory.toMutableList()
        val existing = current.firstOrNull { it.id == tmdbId }
        current.removeAll { it.id == tmdbId }
        val safeDuration = if (durationMs > 0L) durationMs else (existing?.durationMs ?: 0L)
        current.add(
            0,
            HistoryItem(
                id = tmdbId,
                title = title.ifBlank { existing?.title ?: "" },
                posterPath = posterPath ?: existing?.posterPath,
                isTv = isTv,
                season = season,
                episode = episode,
                timestamp = System.currentTimeMillis(),
                backdropPath = backdropPath ?: existing?.backdropPath,
                positionMs = positionMs,
                durationMs = safeDuration,
                serverId = serverId ?: existing?.serverId
            )
        )
        val trimmed = current.take(30)
        latestHistory = trimmed
        if (emitUiUpdate) {
            _history.value = trimmed
        }
        saveHistory(trimmed)
    }

    fun flushHistoryToUi() {
        _history.value = latestHistory
    }

    fun getSavedPosition(tmdbId: Int, isTv: Boolean, season: Int = 1, episode: Int = 1): Long {
        if (tmdbId <= 0) return 0L
        val existing = latestHistory.firstOrNull { it.id == tmdbId } ?: return 0L
        if (existing.isTv != isTv) return 0L
        if (isTv && (existing.season != season || existing.episode != episode)) return 0L
        if (existing.durationMs > 0L && existing.positionMs >= (existing.durationMs * 0.95f).toLong()) {
            return 0L
        }
        return existing.positionMs.coerceAtLeast(0L)
    }

    fun removeFromHistory(id: Int) {
        val current = latestHistory.filterNot { it.id == id }
        latestHistory = current
        _history.value = current
        saveHistory(current)
    }

    private fun saveFavorites(list: List<SavedMediaItem>) {
        val snapshot = list.toList()
        storageExecutor.execute {
            runCatching {
                val json = favoriteAdapter.toJson(snapshot)
                prefs.edit().putString("favorites_json", json).apply()
            }
        }
    }

    private fun saveHistory(list: List<HistoryItem>) {
        val snapshot = list.toList()
        storageExecutor.execute {
            runCatching {
                val json = historyAdapter.toJson(snapshot)
                prefs.edit().putString("history_json", json).apply()
            }
        }
    }

    fun setFavoriteServer(serverId: String) {
        _favoriteServerId.value = serverId
        prefs.edit().putString("favorite_server_id", serverId).apply()
    }

    fun clearFavoriteServer() {
        _favoriteServerId.value = null
        prefs.edit().remove("favorite_server_id").apply()
    }

    fun setHwAccelMode(modeName: String) {
        _hwAccelMode.value = modeName
        prefs.edit().putString("hw_accel_mode", modeName).apply()
    }

    fun setVideoQualityMode(modeName: String) {
        _videoQualityMode.value = modeName
        prefs.edit().putString("video_quality_mode", modeName).apply()
    }

    fun setPreferredQualityHeight(height: Int) {
        _preferredQualityHeight.value = height
        prefs.edit().putInt("preferred_quality_height", height).apply()
    }
}
