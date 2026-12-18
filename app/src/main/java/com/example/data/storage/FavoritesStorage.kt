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
    val timestamp: Long = System.currentTimeMillis()
)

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

    private val _favoriteServerId = MutableStateFlow<String?>(prefs.getString("favorite_server_id", null))
    val favoriteServerId: StateFlow<String?> = _favoriteServerId.asStateFlow()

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

    fun addToHistory(item: TmdbItem, season: Int = 1, episode: Int = 1) {
        val current = _history.value.toMutableList()
        current.removeAll { it.id == item.id }
        current.add(
            0,
            HistoryItem(
                id = item.id,
                title = item.displayTitle,
                posterPath = item.posterPath,
                isTv = item.isTvShow,
                season = season,
                episode = episode,
                timestamp = System.currentTimeMillis()
            )
        )
        // Keep last 30
        val trimmed = current.take(30)
        _history.value = trimmed
        saveHistory(trimmed)
    }

    private fun saveFavorites(list: List<SavedMediaItem>) {
        runCatching {
            val json = favoriteAdapter.toJson(list)
            prefs.edit().putString("favorites_json", json).apply()
        }
    }

    private fun saveHistory(list: List<HistoryItem>) {
        runCatching {
            val json = historyAdapter.toJson(list)
            prefs.edit().putString("history_json", json).apply()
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
}
