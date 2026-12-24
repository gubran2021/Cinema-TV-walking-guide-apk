package com.example.data.repository

import com.example.data.api.TmdbApiService
import com.example.data.api.TmdbClient
import com.example.data.model.CategoryFilters
import com.example.data.model.MediaCategory
import com.example.data.model.MediaTypeFilter
import com.example.data.model.MovieDetails
import com.example.data.model.SortOptionId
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
    private val movieDetailsCache = object : LinkedHashMap<Int, MovieDetails>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, MovieDetails>?): Boolean = size > 40
    }
    private val tvDetailsCache = object : LinkedHashMap<Int, TvDetails>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, TvDetails>?): Boolean = size > 40
    }
    private val seasonDetailsCache = object : LinkedHashMap<String, TvSeasonDetails>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TvSeasonDetails>?): Boolean = size > 40
    }

    fun getCachedMovieDetails(movieId: Int): MovieDetails? = synchronized(movieDetailsCache) {
        movieDetailsCache[movieId]
    }

    fun getCachedTvDetails(tvId: Int): TvDetails? = synchronized(tvDetailsCache) {
        tvDetailsCache[tvId]
    }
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

    suspend fun getLatestAnimeMovies(page: Int = 1): Result<List<TmdbItem>> = runCatching {
        withContext(Dispatchers.IO) {
            val res = api.getLatestAnimeMovies(language = "ar-SA", page = page, withKeywords = "210024", sortBy = "primary_release_date.desc")
            cleanResults(res.results, isTv = false)
        }
    }

    suspend fun getNewOnStreamingMovies(page: Int = 1): Result<List<TmdbItem>> = runCatching {
        withContext(Dispatchers.IO) {
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val now = Date()
            val today = dateFormat.format(now)
            val ninetyDaysAgo = dateFormat.format(Date(now.time - 90L * 24L * 60L * 60L * 1000L))
            val res = api.getNewOnStreamingMovies(
                language = "ar-SA",
                page = page,
                region = "US",
                watchRegion = "US",
                monetizationTypes = "flatrate|free|ads|rent|buy",
                releaseType = "4",
                releaseDateGte = ninetyDaysAgo,
                releaseDateLte = today,
                sortBy = "popularity.desc"
            )
            var items = cleanResults(res.results, isTv = false)
            if (items.isEmpty() && page == 1) {
                val fallback = api.getNewOnStreamingMovies(
                    language = "ar-SA",
                    page = page,
                    region = "US",
                    watchRegion = "US",
                    monetizationTypes = "flatrate|free|ads|rent|buy",
                    releaseType = null,
                    releaseDateGte = ninetyDaysAgo,
                    releaseDateLte = today,
                    sortBy = "popularity.desc"
                )
                items = cleanResults(fallback.results, isTv = false)
            }
            items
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

    suspend fun getNewOnStreamingTv(page: Int = 1): Result<List<TmdbItem>> = runCatching {
        withContext(Dispatchers.IO) {
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val now = Date()
            val today = dateFormat.format(now)
            val ninetyDaysAgo = dateFormat.format(Date(now.time - 90L * 24L * 60L * 60L * 1000L))
            val res = api.getNewOnStreamingTv(
                language = "ar-SA",
                page = page,
                watchRegion = "US",
                monetizationTypes = "flatrate|free|ads|rent|buy",
                airDateGte = ninetyDaysAgo,
                airDateLte = today,
                sortBy = "popularity.desc"
            )
            var items = cleanResults(res.results, isTv = true)
            if (items.isEmpty() && page == 1) {
                val fallback = api.getNewOnStreamingTv(
                    language = "ar-SA",
                    page = page,
                    watchRegion = "US",
                    monetizationTypes = null,
                    airDateGte = ninetyDaysAgo,
                    airDateLte = today,
                    sortBy = "popularity.desc"
                )
                items = cleanResults(fallback.results, isTv = true)
            }
            items
        }
    }

    suspend fun getLatestAnimeTv(page: Int = 1): Result<List<TmdbItem>> = runCatching {
        withContext(Dispatchers.IO) {
            val res = api.getLatestAnimeTv(language = "ar-SA", page = page, withKeywords = "210024", sortBy = "first_air_date.desc")
            cleanResults(res.results, isTv = true)
        }
    }

    suspend fun getCategoryItems(category: MediaCategory, page: Int = 1): Result<List<TmdbItem>> {
        return when (category) {
            MediaCategory.NOW_PLAYING_MOVIES -> getNowPlayingMovies(page)
            MediaCategory.LATEST_ANIME_MOVIES -> getLatestAnimeMovies(page)
            MediaCategory.POPULAR_MOVIES -> getPopularMovies(page)
            MediaCategory.EXCLUSIVE_MOVIES -> getExclusiveStreamingMovies(page)
            MediaCategory.NEW_ON_STREAMING_MOVIES -> getNewOnStreamingMovies(page)
            MediaCategory.NETFLIX_MOVIES -> getNetflixMovies(page)
            MediaCategory.AMAZON_MOVIES -> getAmazonPrimeMovies(page)
            MediaCategory.AIRING_TODAY_TV -> getAiringTodayTv(page)
            MediaCategory.LATEST_ANIME_TV -> getLatestAnimeTv(page)
            MediaCategory.NEW_SERIES_TV -> getNewTvSeries(page)
            MediaCategory.NEW_ON_STREAMING_TV -> getNewOnStreamingTv(page)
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
                val fourteenDaysAgo = dateFormat.format(Date(now.time - 14L * 24L * 60L * 60L * 1000L))
                val thirtyDaysAgo = dateFormat.format(Date(now.time - 30L * 24L * 60L * 60L * 1000L))
                val sixtyDaysAgo = dateFormat.format(Date(now.time - 60L * 24L * 60L * 60L * 1000L))
                val ninetyDaysAgo = dateFormat.format(Date(now.time - 90L * 24L * 60L * 60L * 1000L))
                val sixMonthsAgo = dateFormat.format(Date(now.time - 180L * 24L * 60L * 60L * 1000L))

                val year = filters.year
                val countryCode = filters.country?.code
                val languageCode = filters.language?.code
                val selectedNetwork = filters.network
                val sortId = filters.sort?.id
                val effectiveIsTv = filters.effectiveIsTv(category)
                val hasNarrowingFilters = filters.genre != null || year != null || countryCode != null || languageCode != null || selectedNetwork != null

                if (effectiveIsTv) {
                    val isGeneralCategory = category != MediaCategory.TOP_RATED_TV
                    if (sortId == SortOptionId.TRENDING && !hasNarrowingFilters && isGeneralCategory) {
                        val res = api.getTrendingTv(language = "ar-SA", page = page)
                        return@withContext cleanResults(res.results, isTv = true)
                    }

                    val primaryGenre = if (useTvGenreFallback && !filters.genre?.tvFallbackGenres.isNullOrBlank()) {
                        filters.genre?.tvFallbackGenres
                    } else {
                        filters.genre?.tvGenreId?.toString()
                    }
                    val withTvKeywordsParam = filters.effectiveKeyword(category)
                    val sortBy = when (sortId) {
                        SortOptionId.LATEST -> "first_air_date.desc"
                        SortOptionId.MOST_WATCHED -> "vote_count.desc"
                        SortOptionId.TRENDING -> "popularity.desc"
                        SortOptionId.MOST_POPULAR -> "popularity.desc"
                        SortOptionId.TOP_RATED -> "vote_average.desc"
                        SortOptionId.NOW_PLAYING -> "popularity.desc"
                        null -> when {
                            category == MediaCategory.LATEST_ANIME_TV || filters.mediaType == MediaTypeFilter.ANIME_TV -> "first_air_date.desc"
                            category == MediaCategory.NEW_SERIES_TV -> "first_air_date.desc"
                            category == MediaCategory.TOP_RATED_TV -> "vote_average.desc"
                            else -> "popularity.desc"
                        }
                    }
                    val airDateGte = when {
                        sortId == SortOptionId.NOW_PLAYING && year == null -> fourteenDaysAgo
                        sortId == null && category == MediaCategory.AIRING_TODAY_TV && !hasNarrowingFilters -> thirtyDaysAgo
                        else -> null
                    }
                    val airDateLte = when {
                        sortId == SortOptionId.NOW_PLAYING && year == null -> today
                        sortId == null && category == MediaCategory.AIRING_TODAY_TV && !hasNarrowingFilters -> today
                        else -> null
                    }
                    val firstAirDateGte = when {
                        year?.startDate != null -> year.startDate
                        sortId == SortOptionId.TRENDING && year == null && hasNarrowingFilters -> sixMonthsAgo
                        else -> null
                    }
                    val firstAirDateLte = when {
                        year?.endDate != null -> year.endDate
                        sortId == SortOptionId.LATEST && year == null -> today
                        sortId == SortOptionId.TRENDING && year == null && hasNarrowingFilters -> today
                        sortId == null && category == MediaCategory.NEW_SERIES_TV && year == null -> today
                        else -> null
                    }
                    val voteCountGte = when {
                        sortId == SortOptionId.TOP_RATED -> if (hasNarrowingFilters) 20 else 200
                        sortId == null && category == MediaCategory.TOP_RATED_TV -> if (hasNarrowingFilters) 20 else 150
                        withTvKeywordsParam != null -> 1
                        else -> null
                    }

                    val effectiveTvNetwork = selectedNetwork?.tvNetworkId ?: when (category) {
                        MediaCategory.NETFLIX_MOVIES -> "213"
                        MediaCategory.AMAZON_MOVIES -> "1024"
                        else -> null
                    }

                    suspend fun callTv(
                        lang: String = "ar-SA",
                        networks: String? = effectiveTvNetwork,
                        providers: String? = null,
                        region: String? = null,
                        originCountry: String? = countryCode,
                        originalLang: String? = languageCode
                    ): List<TmdbItem> {
                        val res = api.discoverTv(
                            language = lang,
                            page = page,
                            sortBy = sortBy,
                            withGenres = primaryGenre,
                            firstAirDateYear = year?.exactYear,
                            firstAirDateGte = firstAirDateGte,
                            firstAirDateLte = firstAirDateLte,
                            airDateGte = airDateGte,
                            airDateLte = airDateLte,
                            withOriginCountry = originCountry,
                            withOriginalLanguage = originalLang,
                            withNetworks = networks,
                            withWatchProviders = providers,
                            watchRegion = region,
                            withKeywords = withTvKeywordsParam,
                            voteCountGte = voteCountGte
                        )
                        return cleanResults(res.results, isTv = true)
                    }

                    var items = callTv()
                    if (selectedNetwork != null && items.isEmpty() && page == 1) {
                        if (!selectedNetwork.watchProviderId.isNullOrBlank()) {
                            items = callTv(
                                networks = null,
                                providers = selectedNetwork.watchProviderId,
                                region = selectedNetwork.watchRegion
                            )
                        }
                        if (items.isEmpty() && !selectedNetwork.tvNetworkId.isNullOrBlank()) {
                            items = callTv(lang = "en-US", networks = selectedNetwork.tvNetworkId)
                        }
                        if (items.isEmpty() && countryCode == null && !selectedNetwork.fallbackOriginCountry.isNullOrBlank()) {
                            items = callTv(
                                networks = null,
                                originCountry = selectedNetwork.fallbackOriginCountry,
                                originalLang = languageCode ?: selectedNetwork.fallbackLanguage
                            )
                        }
                    }
                    items
                } else {
                    val isPlatformCategory = category == MediaCategory.NETFLIX_MOVIES ||
                        category == MediaCategory.AMAZON_MOVIES ||
                        category == MediaCategory.EXCLUSIVE_MOVIES ||
                        category == MediaCategory.NEW_ON_STREAMING_MOVIES ||
                        category == MediaCategory.LATEST_ANIME_MOVIES ||
                        filters.mediaType == MediaTypeFilter.ANIME_MOVIES

                    if (sortId == SortOptionId.TRENDING && !hasNarrowingFilters && !isPlatformCategory) {
                        val res = api.getTrendingMovies(language = "ar-SA", page = page)
                        return@withContext cleanResults(res.results, isTv = false)
                    }

                    val withGenres = filters.genre?.movieGenreId?.toString()
                    val withKeywordsParam = filters.effectiveKeyword(category)
                    val providers = selectedNetwork?.watchProviderId ?: when (category) {
                        MediaCategory.NETFLIX_MOVIES -> "8"
                        MediaCategory.AMAZON_MOVIES -> "9|119"
                        else -> null
                    }
                    val watchRegion = selectedNetwork?.watchRegion ?: when (category) {
                        MediaCategory.EXCLUSIVE_MOVIES,
                        MediaCategory.NEW_ON_STREAMING_MOVIES,
                        MediaCategory.NETFLIX_MOVIES,
                        MediaCategory.AMAZON_MOVIES -> "US"
                        else -> null
                    }
                    val monetizationTypes = if (selectedNetwork == null && (category == MediaCategory.EXCLUSIVE_MOVIES || category == MediaCategory.NEW_ON_STREAMING_MOVIES)) {
                        "flatrate|free|ads|rent|buy"
                    } else null
                    val sortBy = when (sortId) {
                        SortOptionId.LATEST -> "primary_release_date.desc"
                        SortOptionId.MOST_WATCHED -> "vote_count.desc"
                        SortOptionId.TRENDING -> "popularity.desc"
                        SortOptionId.MOST_POPULAR -> "popularity.desc"
                        SortOptionId.TOP_RATED -> "vote_average.desc"
                        SortOptionId.NOW_PLAYING -> "popularity.desc"
                        null -> when {
                            category == MediaCategory.LATEST_ANIME_MOVIES || filters.mediaType == MediaTypeFilter.ANIME_MOVIES -> "primary_release_date.desc"
                            category == MediaCategory.NEW_SERIES_TV -> "first_air_date.desc"
                            category == MediaCategory.TOP_RATED_TV -> "vote_average.desc"
                            else -> "popularity.desc"
                        }
                    }
                    val isNewStreamingPreset = category == MediaCategory.NEW_ON_STREAMING_MOVIES &&
                        sortId == null && year == null && selectedNetwork == null
                    val withReleaseType = when {
                        sortId == SortOptionId.NOW_PLAYING -> "2|3"
                        sortId == null && (category == MediaCategory.NOW_PLAYING_MOVIES || category == MediaCategory.AIRING_TODAY_TV) && year == null && selectedNetwork == null -> "2|3"
                        isNewStreamingPreset -> "4"
                        else -> null
                    }
                    val releaseDateGte = when {
                        year?.startDate != null -> year.startDate
                        sortId == SortOptionId.NOW_PLAYING && year == null -> sixtyDaysAgo
                        sortId == SortOptionId.TRENDING && year == null && hasNarrowingFilters -> sixMonthsAgo
                        else -> null
                    }
                    val releaseDateLte = when {
                        year?.endDate != null -> year.endDate
                        sortId == SortOptionId.NOW_PLAYING && year == null -> today
                        sortId == SortOptionId.LATEST && year == null -> today
                        sortId == SortOptionId.TRENDING && year == null && hasNarrowingFilters -> today
                        sortId == null && (category == MediaCategory.NOW_PLAYING_MOVIES || category == MediaCategory.AIRING_TODAY_TV || category == MediaCategory.NEW_SERIES_TV) && year == null && selectedNetwork == null -> today
                        else -> null
                    }
                    val regionalReleaseRegion = if (isNewStreamingPreset) "US" else null
                    val regionalReleaseDateGte = if (isNewStreamingPreset) ninetyDaysAgo else null
                    val regionalReleaseDateLte = if (isNewStreamingPreset) today else null
                    val voteCountGte = when {
                        sortId == SortOptionId.TOP_RATED -> if (hasNarrowingFilters) 30 else 250
                        sortId == null && category == MediaCategory.TOP_RATED_TV -> if (hasNarrowingFilters) 30 else 200
                        withKeywordsParam != null -> 1
                        else -> null
                    }

                    suspend fun callMovies(
                        lang: String = "ar-SA",
                        activeProviders: String? = providers,
                        activeRegion: String? = watchRegion,
                        originCountry: String? = countryCode,
                        originalLang: String? = languageCode
                    ): List<TmdbItem> {
                        val res = api.discoverMovies(
                            language = lang,
                            page = page,
                            sortBy = sortBy,
                            withGenres = withGenres,
                            withKeywords = withKeywordsParam,
                            primaryReleaseYear = year?.exactYear,
                            primaryReleaseDateGte = releaseDateGte,
                            primaryReleaseDateLte = releaseDateLte,
                            withOriginCountry = originCountry,
                            withOriginalLanguage = originalLang,
                            withWatchProviders = activeProviders,
                            watchRegion = activeRegion,
                            withWatchMonetizationTypes = monetizationTypes,
                            withReleaseType = withReleaseType,
                            region = regionalReleaseRegion,
                            releaseDateGte = regionalReleaseDateGte,
                            releaseDateLte = regionalReleaseDateLte,
                            voteCountGte = voteCountGte
                        )
                        return cleanResults(res.results, isTv = false)
                    }

                    var items = callMovies()
                    if (selectedNetwork != null && items.isEmpty() && page == 1) {
                        items = callMovies(lang = "en-US")
                        if (items.isEmpty() && selectedNetwork.watchRegion != "US" && !selectedNetwork.watchProviderId.isNullOrBlank()) {
                            items = callMovies(activeProviders = selectedNetwork.watchProviderId, activeRegion = "US")
                        }
                        if (items.isEmpty() && countryCode == null && !selectedNetwork.fallbackOriginCountry.isNullOrBlank()) {
                            items = callMovies(
                                activeProviders = null,
                                activeRegion = null,
                                originCountry = selectedNetwork.fallbackOriginCountry,
                                originalLang = languageCode ?: selectedNetwork.fallbackLanguage
                            )
                        }
                    }
                    items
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
        getCachedMovieDetails(movieId)?.let { return@runCatching it }
        withContext(Dispatchers.IO) {
            api.getMovieDetails(movieId = movieId, language = "ar-SA").also { details ->
                synchronized(movieDetailsCache) { movieDetailsCache[movieId] = details }
            }
        }
    }

    suspend fun getTvDetails(tvId: Int): Result<TvDetails> = runCatching {
        getCachedTvDetails(tvId)?.let { return@runCatching it }
        withContext(Dispatchers.IO) {
            api.getTvDetails(tvId = tvId, language = "ar-SA").also { details ->
                synchronized(tvDetailsCache) { tvDetailsCache[tvId] = details }
            }
        }
    }

    suspend fun getSeasonDetails(tvId: Int, seasonNumber: Int): Result<TvSeasonDetails> = runCatching {
        val key = "${tvId}_$seasonNumber"
        synchronized(seasonDetailsCache) { seasonDetailsCache[key] }?.let { return@runCatching it }
        withContext(Dispatchers.IO) {
            api.getSeasonDetails(tvId = tvId, seasonNumber = seasonNumber, language = "ar-SA").also { details ->
                synchronized(seasonDetailsCache) { seasonDetailsCache[key] = details }
            }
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
            .filter { !it.posterPath.isNullOrBlank() || !it.backdropPath.isNullOrBlank() }
            .sortedByDescending { !it.posterPath.isNullOrBlank() }
            .map { item ->
                if (isTv && item.mediaType == null) item.copy(mediaType = "tv")
                else if (!isTv && item.mediaType == null) item.copy(mediaType = "movie")
                else item
            }
    }
}
