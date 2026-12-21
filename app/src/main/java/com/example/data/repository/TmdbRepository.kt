package com.example.data.repository

import com.example.data.api.TmdbApiService
import com.example.data.api.TmdbClient
import com.example.data.model.CategoryFilters
import com.example.data.model.MediaCategory
import com.example.data.model.MovieDetails
import com.example.data.model.TmdbItem
import com.example.data.model.TvDetails
import com.example.data.model.TvSeasonDetails
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    suspend fun getFilteredCategoryItems(
        category: MediaCategory,
        filters: CategoryFilters,
        page: Int = 1,
        useTvGenreFallback: Boolean = false
    ): Result<List<TmdbItem>> {
        if (!filters.hasAnyFilter) {
            return getCategoryItems(category, page)
        }
        return try {
            Result.success(withContext(Dispatchers.IO) {
                val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val now = Date()
                val today = dateFormat.format(now)
                val thirtyDaysAgo = dateFormat.format(Date(now.time - 30L * 24L * 60L * 60L * 1000L))
                val year = filters.year
                val countryCode = filters.country?.code

                if (category.isTv) {
                    val primaryGenre = if (useTvGenreFallback && !filters.genre?.tvFallbackGenres.isNullOrBlank()) {
                        filters.genre?.tvFallbackGenres
                    } else {
                        filters.genre?.tvGenreId?.toString()
                    }
                    val sortBy = when (category) {
                        MediaCategory.NEW_SERIES_TV -> "first_air_date.desc"
                        MediaCategory.TOP_RATED_TV -> "vote_average.desc"
                        else -> "popularity.desc"
                    }
                    val airDateGte = if (category == MediaCategory.AIRING_TODAY_TV && year == null && countryCode == null) thirtyDaysAgo else null
                    val airDateLte = if (category == MediaCategory.AIRING_TODAY_TV && year == null && countryCode == null) today else null
                    val firstAirDateGte = year?.startDate
                    val firstAirDateLte = when {
                        year?.endDate != null -> year.endDate
                        category == MediaCategory.NEW_SERIES_TV && year == null -> today
                        else -> null
                    }
                    val voteCountGte = if (category == MediaCategory.TOP_RATED_TV) {
                        if (year == null && countryCode == null) 150 else 20
                    } else null

                    val res = api.discoverTv(
                        language = "ar-SA",
                        page = page,
                        sortBy = sortBy,
                        withGenres = primaryGenre,
                        firstAirDateYear = year?.exactYear,
                        firstAirDateGte = firstAirDateGte,
                        firstAirDateLte = firstAirDateLte,
                        airDateGte = airDateGte,
                        airDateLte = airDateLte,
                        withOriginCountry = countryCode,
                        voteCountGte = voteCountGte
                    )
                    cleanResults(res.results, isTv = true)
                } else {
                    val withGenres = filters.genre?.movieGenreId?.toString()
                    val providers = when (category) {
                        MediaCategory.NETFLIX_MOVIES -> "8"
                        MediaCategory.AMAZON_MOVIES -> "9|119"
                        else -> null
                    }
                    val watchRegion = when (category) {
                        MediaCategory.EXCLUSIVE_MOVIES,
                        MediaCategory.NETFLIX_MOVIES,
                        MediaCategory.AMAZON_MOVIES -> "US"
                        else -> null
                    }
                    val monetizationTypes = if (category == MediaCategory.EXCLUSIVE_MOVIES) {
                        "flatrate|free|ads|rent|buy"
                    } else null
                    val withReleaseType = if (category == MediaCategory.NOW_PLAYING_MOVIES && year == null) {
                        "2|3"
                    } else null
                    val releaseDateGte = year?.startDate
                    val releaseDateLte = when {
                        year?.endDate != null -> year.endDate
                        category == MediaCategory.NOW_PLAYING_MOVIES && year == null -> today
                        else -> null
                    }

                    val res = api.discoverMovies(
                        language = "ar-SA",
                        page = page,
                        sortBy = "popularity.desc",
                        withGenres = withGenres,
                        primaryReleaseYear = year?.exactYear,
                        primaryReleaseDateGte = releaseDateGte,
                        primaryReleaseDateLte = releaseDateLte,
                        withOriginCountry = countryCode,
                        withWatchProviders = providers,
                        watchRegion = watchRegion,
                        withWatchMonetizationTypes = monetizationTypes,
                        withReleaseType = withReleaseType
                    )
                    cleanResults(res.results, isTv = false)
                }
            })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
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
