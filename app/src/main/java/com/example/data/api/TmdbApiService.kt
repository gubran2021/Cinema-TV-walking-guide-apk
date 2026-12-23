package com.example.data.api

import com.example.data.model.ExternalIdsResponse
import com.example.data.model.MovieDetails
import com.example.data.model.TmdbResponse
import com.example.data.model.TvDetails
import com.example.data.model.TvSeasonDetails
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApiService {

    // 1. يعرض حالياً
    @GET("movie/now_playing")
    suspend fun getNowPlayingMovies(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1
    ): TmdbResponse

    // 2. أفلام شائعة
    @GET("movie/popular")
    suspend fun getPopularMovies(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1
    ): TmdbResponse

    // 3. أفلام حصرية / جديدة على البث (discover/movie)
    @GET("discover/movie")
    suspend fun getExclusiveStreamingMovies(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1,
        @Query("watch_region") watchRegion: String = "US",
        @Query("with_watch_monetization_types") monetizationTypes: String = "flatrate|free|ads|rent|buy",
        @Query("sort_by") sortBy: String = "popularity.desc"
    ): TmdbResponse

    // آخر الأفلام (keyword 210024 - anime, sort by primary_release_date.desc)
    @GET("discover/movie")
    suspend fun getLatestAnimeMovies(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1,
        @Query("with_keywords") withKeywords: String = "210024",
        @Query("sort_by") sortBy: String = "primary_release_date.desc",
        @Query("vote_count.gte") voteCountGte: Int? = 1
    ): TmdbResponse

    // جديد على منصات البث (new-on-streaming preset: digital release window + monetization)
    @GET("discover/movie")
    suspend fun getNewOnStreamingMovies(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1,
        @Query("region") region: String = "US",
        @Query("watch_region") watchRegion: String = "US",
        @Query("with_watch_monetization_types") monetizationTypes: String = "flatrate|free|ads|rent|buy",
        @Query("with_release_type") releaseType: String? = "4",
        @Query("release_date.gte") releaseDateGte: String? = null,
        @Query("release_date.lte") releaseDateLte: String? = null,
        @Query("sort_by") sortBy: String = "popularity.desc"
    ): TmdbResponse

    // 4. أفلام نتفليكس (watch provider 8)
    @GET("discover/movie")
    suspend fun getNetflixMovies(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1,
        @Query("with_watch_providers") providers: String = "8",
        @Query("watch_region") watchRegion: String = "US",
        @Query("sort_by") sortBy: String = "popularity.desc"
    ): TmdbResponse

    // 5. أفلام أمازون برايم (watch provider 9 or 119)
    @GET("discover/movie")
    suspend fun getAmazonPrimeMovies(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1,
        @Query("with_watch_providers") providers: String = "9|119",
        @Query("watch_region") watchRegion: String = "US",
        @Query("sort_by") sortBy: String = "popularity.desc"
    ): TmdbResponse

    // 6. مسلسلات تعرض اليوم
    @GET("tv/airing_today")
    suspend fun getAiringTodayTv(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1
    ): TmdbResponse

    // 7. مسلسلات جديدة
    @GET("tv/on_the_air")
    suspend fun getNewTvSeries(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1
    ): TmdbResponse

    // 8. مسلسلات شائعة
    @GET("tv/popular")
    suspend fun getPopularTv(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1
    ): TmdbResponse

    // 9. مسلسلات الأعلى تقييماً
    @GET("tv/top_rated")
    suspend fun getTopRatedTv(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1
    ): TmdbResponse

    // مسلسلات جديدة على منصات البث (new-on-streaming preset)
    @GET("discover/tv")
    suspend fun getNewOnStreamingTv(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1,
        @Query("watch_region") watchRegion: String = "US",
        @Query("with_watch_monetization_types") monetizationTypes: String? = "flatrate|free|ads|rent|buy",
        @Query("air_date.gte") airDateGte: String? = null,
        @Query("air_date.lte") airDateLte: String? = null,
        @Query("sort_by") sortBy: String = "popularity.desc"
    ): TmdbResponse

    // تصفية الأفلام (الفئة، السنة، البلد، اللغة، الترتيب)
    @GET("discover/movie")
    suspend fun discoverMovies(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("with_genres") withGenres: String? = null,
        @Query("primary_release_year") primaryReleaseYear: Int? = null,
        @Query("primary_release_date.gte") primaryReleaseDateGte: String? = null,
        @Query("primary_release_date.lte") primaryReleaseDateLte: String? = null,
        @Query("with_origin_country") withOriginCountry: String? = null,
        @Query("with_original_language") withOriginalLanguage: String? = null,
        @Query("with_watch_providers") withWatchProviders: String? = null,
        @Query("watch_region") watchRegion: String? = null,
        @Query("with_watch_monetization_types") withWatchMonetizationTypes: String? = null,
        @Query("with_release_type") withReleaseType: String? = null,
        @Query("with_keywords") withKeywords: String? = null,
        @Query("region") region: String? = null,
        @Query("release_date.gte") releaseDateGte: String? = null,
        @Query("release_date.lte") releaseDateLte: String? = null,
        @Query("vote_count.gte") voteCountGte: Int? = null
    ): TmdbResponse

    // آخر مسلسلات الأنمي (keyword 210024 - anime, sort by first_air_date.desc)
    @GET("discover/tv")
    suspend fun getLatestAnimeTv(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1,
        @Query("with_keywords") withKeywords: String = "210024",
        @Query("sort_by") sortBy: String = "first_air_date.desc",
        @Query("vote_count.gte") voteCountGte: Int? = 1
    ): TmdbResponse

    // تصفية المسلسلات (الفئة، السنة، البلد، اللغة، الشبكة، الترتيب)
    @GET("discover/tv")
    suspend fun discoverTv(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("with_genres") withGenres: String? = null,
        @Query("first_air_date_year") firstAirDateYear: Int? = null,
        @Query("first_air_date.gte") firstAirDateGte: String? = null,
        @Query("first_air_date.lte") firstAirDateLte: String? = null,
        @Query("air_date.gte") airDateGte: String? = null,
        @Query("air_date.lte") airDateLte: String? = null,
        @Query("with_origin_country") withOriginCountry: String? = null,
        @Query("with_original_language") withOriginalLanguage: String? = null,
        @Query("with_networks") withNetworks: String? = null,
        @Query("with_watch_providers") withWatchProviders: String? = null,
        @Query("watch_region") watchRegion: String? = null,
        @Query("with_keywords") withKeywords: String? = null,
        @Query("vote_count.gte") voteCountGte: Int? = null
    ): TmdbResponse

    // الأكثر رواجاً (أفلام)
    @GET("trending/movie/week")
    suspend fun getTrendingMovies(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1
    ): TmdbResponse

    // الأكثر رواجاً (مسلسلات)
    @GET("trending/tv/week")
    suspend fun getTrendingTv(
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1
    ): TmdbResponse

    // البحث المتعدد
    @GET("search/multi")
    suspend fun searchMulti(
        @Query("query") query: String,
        @Query("language") language: String = "ar-SA",
        @Query("page") page: Int = 1
    ): TmdbResponse

    // تفاصيل الفيلم
    @GET("movie/{movie_id}")
    suspend fun getMovieDetails(
        @Path("movie_id") movieId: Int,
        @Query("language") language: String = "ar-SA",
        @Query("append_to_response") appendToResponse: String = "similar"
    ): MovieDetails

    // تفاصيل المسلسل
    @GET("tv/{tv_id}")
    suspend fun getTvDetails(
        @Path("tv_id") tvId: Int,
        @Query("language") language: String = "ar-SA",
        @Query("append_to_response") appendToResponse: String = "similar"
    ): TvDetails

    // حلقات الموسم
    @GET("tv/{tv_id}/season/{season_number}")
    suspend fun getSeasonDetails(
        @Path("tv_id") tvId: Int,
        @Path("season_number") seasonNumber: Int,
        @Query("language") language: String = "ar-SA"
    ): TvSeasonDetails

    @GET("movie/{movie_id}/external_ids")
    suspend fun getMovieExternalIds(
        @Path("movie_id") movieId: Int
    ): ExternalIdsResponse

    @GET("tv/{tv_id}/external_ids")
    suspend fun getTvExternalIds(
        @Path("tv_id") tvId: Int
    ): ExternalIdsResponse
}
