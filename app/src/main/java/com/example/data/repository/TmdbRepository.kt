package com.example.data.repository

import com.example.data.api.TmdbApiService
import com.example.data.api.TmdbClient
import com.example.data.model.Genre
import com.example.data.model.MediaCategory
import com.example.data.model.MovieDetails
import com.example.data.model.TmdbItem
import com.example.data.model.TvDetails
import com.example.data.model.TvSeasonDetails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TmdbRepository(
    private val api: TmdbApiService = TmdbClient.apiService
) {
    suspend fun getNowPlayingMovies(page: Int = 1): Result<List<TmdbItem>> = runCatching {
        withContext(Dispatchers.IO) {
            val res = api.getNowPlayingMovies(language = "ar-SA", page = page)
            cleanResults(res.results, isTv = false)
        }
    }

    suspend fun getPopularMovies(page: Int = 1): Result<List<TmdbItem>> = runCatching {
        withContext(Dispatchers.IO) {
            val res = api.getPopularMovies(language = "ar-SA", page = page)
            cleanResults(res.results, isTv = false)
        }
    }

    suspend fun getExclusiveStreamingMovies(page: Int = 1): Result<List<TmdbItem>> = runCatching {
        withContext(Dispatchers.IO) {
            val res = api.getExclusiveStreamingMovies(language = "ar-SA", page = page)
            cleanResults(res.results, isTv = false)
        }
    }

    suspend fun getNetflixMovies(page: Int = 1): Result<List<TmdbItem>> = runCatching {
        withContext(Dispatchers.IO) {
            val res = api.getNetflixMovies(language = "ar-SA", page = page)
            cleanResults(res.results, isTv = false)
        }
    }

    suspend fun getAmazonPrimeMovies(page: Int = 1): Result<List<TmdbItem>> = runCatching {
        withContext(Dispatchers.IO) {
            val res = api.getAmazonPrimeMovies(language = "ar-SA", page = page)
            cleanResults(res.results, isTv = false)
        }
    }

    suspend fun getAiringTodayTv(page: Int = 1): Result<List<TmdbItem>> = runCatching {
        withContext(Dispatchers.IO) {
            val res = api.getAiringTodayTv(language = "ar-SA", page = page)
            cleanResults(res.results, isTv = true)
        }
    }

    suspend fun getNewTvSeries(page: Int = 1): Result<List<TmdbItem>> = runCatching {
        withContext(Dispatchers.IO) {
            val res = api.getNewTvSeries(language = "ar-SA", page = page)
            cleanResults(res.results, isTv = true)
        }
    }

    suspend fun getPopularTv(page: Int = 1): Result<List<TmdbItem>> = runCatching {
        withContext(Dispatchers.IO) {
            val res = api.getPopularTv(language = "ar-SA", page = page)
            cleanResults(res.results, isTv = true)
        }
    }

    suspend fun getTopRatedTv(page: Int = 1): Result<List<TmdbItem>> = runCatching {
        withContext(Dispatchers.IO) {
            val res = api.getTopRatedTv(language = "ar-SA", page = page)
            cleanResults(res.results, isTv = true)
        }
    }

    suspend fun getCategoryItems(category: MediaCategory, page: Int = 1): Result<List<TmdbItem>> {
        return when (category) {
            MediaCategory.NOW_PLAYING_MOVIES -> getNowPlayingMovies(page)
            MediaCategory.POPULAR_MOVIES -> getPopularMovies(page)
            MediaCategory.EXCLUSIVE_MOVIES -> getExclusiveStreamingMovies(page)
            MediaCategory.NETFLIX_MOVIES -> getNetflixMovies(page)
            MediaCategory.AMAZON_MOVIES -> getAmazonPrimeMovies(page)
            MediaCategory.AIRING_TODAY_TV -> getAiringTodayTv(page)
            MediaCategory.NEW_SERIES_TV -> getNewTvSeries(page)
            MediaCategory.POPULAR_TV -> getPopularTv(page)
            MediaCategory.TOP_RATED_TV -> getTopRatedTv(page)
        }
    }

    suspend fun searchMulti(query: String, page: Int = 1): Result<List<TmdbItem>> = runCatching {
        withContext(Dispatchers.IO) {
            val res = api.searchMulti(query = query, language = "ar-SA", page = page)
            // Filter out people (only movies and tv)
            res.results.filter { it.mediaType != "person" && (it.posterPath != null || it.backdropPath != null) }
        }
    }

    suspend fun getMovieDetails(movieId: Int): Result<MovieDetails> = runCatching {
        withContext(Dispatchers.IO) {
            api.getMovieDetails(movieId = movieId, language = "ar-SA")
        }
    }

    suspend fun getTvDetails(tvId: Int): Result<TvDetails> = runCatching {
        withContext(Dispatchers.IO) {
            api.getTvDetails(tvId = tvId, language = "ar-SA")
        }
    }

    suspend fun getSeasonDetails(tvId: Int, seasonNumber: Int): Result<TvSeasonDetails> = runCatching {
        withContext(Dispatchers.IO) {
            api.getSeasonDetails(tvId = tvId, seasonNumber = seasonNumber, language = "ar-SA")
        }
    }

    suspend fun getImdbId(tmdbId: Int, isTv: Boolean): String? = runCatching {
        withContext(Dispatchers.IO) {
            if (isTv) api.getTvExternalIds(tmdbId).imdbId
            else api.getMovieExternalIds(tmdbId).imdbId
        }
    }.getOrNull()

    suspend fun getMovieGenres(): Result<List<Genre>> = runCatching {
        withContext(Dispatchers.IO) {
            api.getMovieGenres(language = "ar-SA").genres
        }
    }

    suspend fun getTvGenres(): Result<List<Genre>> = runCatching {
        withContext(Dispatchers.IO) {
            api.getTvGenres(language = "ar-SA").genres
        }
    }

    suspend fun discoverMovies(
        page: Int = 1,
        genreId: Int? = null,
        year: Int? = null,
        genresQuery: String? = null
    ): Result<List<TmdbItem>> = runCatching {
        withContext(Dispatchers.IO) {
            val res = api.discoverMovies(
                language = "ar-SA",
                page = page,
                withGenres = genresQuery ?: genreId?.toString(),
                primaryReleaseYear = year
            )
            cleanResults(res.results, isTv = false)
        }
    }

    suspend fun discoverTv(
        page: Int = 1,
        genreId: Int? = null,
        year: Int? = null,
        genresQuery: String? = null
    ): Result<List<TmdbItem>> = runCatching {
        withContext(Dispatchers.IO) {
            val res = api.discoverTv(
                language = "ar-SA",
                page = page,
                withGenres = genresQuery ?: genreId?.toString(),
                firstAirDateYear = year
            )
            cleanResults(res.results, isTv = true)
        }
    }

    private fun cleanResults(items: List<TmdbItem>, isTv: Boolean): List<TmdbItem> {
        return items
            .filter { it.posterPath != null || it.backdropPath != null }
            .map { item ->
                if (isTv && item.mediaType == null) item.copy(mediaType = "tv")
                else if (!isTv && item.mediaType == null) item.copy(mediaType = "movie")
                else item
            }
    }
}
