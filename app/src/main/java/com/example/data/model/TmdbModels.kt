package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class TmdbResponse(
    @Json(name = "page") val page: Int = 1,
    @Json(name = "results") val results: List<TmdbItem> = emptyList(),
    @Json(name = "total_pages") val totalPages: Int = 1,
    @Json(name = "total_results") val totalResults: Int = 0
)

@JsonClass(generateAdapter = true)
data class TmdbItem(
    @Json(name = "id") val id: Int,
    @Json(name = "title") val title: String? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "original_title") val originalTitle: String? = null,
    @Json(name = "original_name") val originalName: String? = null,
    @Json(name = "overview") val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "backdrop_path") val backdropPath: String? = null,
    @Json(name = "release_date") val releaseDate: String? = null,
    @Json(name = "first_air_date") val firstAirDate: String? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    @Json(name = "vote_count") val voteCount: Int? = null,
    @Json(name = "media_type") val mediaType: String? = null,
    @Json(name = "genre_ids") val genreIds: List<Int>? = null
) {
    val displayTitle: String
        get() = title?.takeIf { it.isNotBlank() }
            ?: name?.takeIf { it.isNotBlank() }
            ?: originalTitle?.takeIf { it.isNotBlank() }
            ?: originalName?.takeIf { it.isNotBlank() }
            ?: "بدون عنوان"

    val displayDate: String
        get() = releaseDate?.takeIf { it.isNotBlank() }
            ?: firstAirDate?.takeIf { it.isNotBlank() }
            ?: ""

    val year: String
        get() = displayDate.take(4)

    val posterUrl: String?
        get() = posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }

    val backdropUrl: String?
        get() = backdropPath?.let { "https://image.tmdb.org/t/p/w1280$it" }
            ?: posterUrl

    val isTvShow: Boolean
        get() = mediaType == "tv" || name != null || firstAirDate != null
}

@JsonClass(generateAdapter = true)
data class Genre(
    @Json(name = "id") val id: Int,
    @Json(name = "name") val name: String
)

@JsonClass(generateAdapter = true)
data class GenreListResponse(
    @Json(name = "genres") val genres: List<Genre> = emptyList()
)

data class BrowseGenre(
    val movieGenreId: Int,
    val slug: String,
    val arabicName: String,
    val tvGenreId: Int = movieGenreId,
    val tvFallbackGenres: String? = null
) {
    val movieUrl: String
        get() = "https://www.themoviedb.org/genre/$movieGenreId-$slug/movie"

    val tvUrl: String
        get() = "https://www.themoviedb.org/genre/$movieGenreId-$slug/tv"
}

val CURATED_BROWSE_GENRES: List<BrowseGenre> = listOf(
    BrowseGenre(878, "science-fiction", "خيال علمي", tvGenreId = 10765),
    BrowseGenre(28, "action", "أكشن", tvGenreId = 10759),
    BrowseGenre(80, "crime", "جريمة"),
    BrowseGenre(9648, "mystery", "غموض"),
    BrowseGenre(53, "thriller", "إثارة", tvFallbackGenres = "9648|80"),
    BrowseGenre(35, "comedy", "كوميديا"),
    BrowseGenre(16, "animation", "أنيميشن"),
    BrowseGenre(12, "adventure", "مغامرة", tvGenreId = 10759),
    BrowseGenre(14, "fantasy", "فانتازيا", tvGenreId = 10765),
    BrowseGenre(27, "horror", "رعب", tvFallbackGenres = "9648|10765"),
    BrowseGenre(10751, "family", "عائلي"),
    BrowseGenre(18, "drama", "دراما"),
    BrowseGenre(10752, "war", "حرب", tvGenreId = 10768),
    BrowseGenre(36, "history", "تاريخي", tvFallbackGenres = "10768|18"),
    BrowseGenre(99, "documentary", "وثائقي")
)

@JsonClass(generateAdapter = true)
data class MovieDetails(
    @Json(name = "id") val id: Int,
    @Json(name = "title") val title: String? = null,
    @Json(name = "original_title") val originalTitle: String? = null,
    @Json(name = "overview") val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "backdrop_path") val backdropPath: String? = null,
    @Json(name = "release_date") val releaseDate: String? = null,
    @Json(name = "runtime") val runtime: Int? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    @Json(name = "tagline") val tagline: String? = null,
    @Json(name = "genres") val genres: List<Genre> = emptyList(),
    @Json(name = "similar") val similar: TmdbResponse? = null
) {
    val displayTitle: String
        get() = title ?: originalTitle ?: "بدون عنوان"

    val posterUrl: String?
        get() = posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }

    val backdropUrl: String?
        get() = backdropPath?.let { "https://image.tmdb.org/t/p/w1280$it" } ?: posterUrl

    val durationText: String
        get() = runtime?.let { "$it دقيقة" } ?: ""
}

@JsonClass(generateAdapter = true)
data class TvDetails(
    @Json(name = "id") val id: Int,
    @Json(name = "name") val name: String? = null,
    @Json(name = "original_name") val originalName: String? = null,
    @Json(name = "overview") val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "backdrop_path") val backdropPath: String? = null,
    @Json(name = "first_air_date") val firstAirDate: String? = null,
    @Json(name = "number_of_seasons") val numberOfSeasons: Int = 1,
    @Json(name = "number_of_episodes") val numberOfEpisodes: Int = 1,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    @Json(name = "tagline") val tagline: String? = null,
    @Json(name = "genres") val genres: List<Genre> = emptyList(),
    @Json(name = "seasons") val seasons: List<TvSeasonSummary> = emptyList(),
    @Json(name = "similar") val similar: TmdbResponse? = null
) {
    val displayTitle: String
        get() = name ?: originalName ?: "بدون عنوان"

    val posterUrl: String?
        get() = posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }

    val backdropUrl: String?
        get() = backdropPath?.let { "https://image.tmdb.org/t/p/w1280$it" } ?: posterUrl
}

@JsonClass(generateAdapter = true)
data class TvSeasonSummary(
    @Json(name = "id") val id: Int,
    @Json(name = "season_number") val seasonNumber: Int,
    @Json(name = "name") val name: String? = null,
    @Json(name = "overview") val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "episode_count") val episodeCount: Int = 0,
    @Json(name = "air_date") val airDate: String? = null
)

@JsonClass(generateAdapter = true)
data class TvSeasonDetails(
    @Json(name = "id") val id: Int,
    @Json(name = "season_number") val seasonNumber: Int,
    @Json(name = "name") val name: String? = null,
    @Json(name = "overview") val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "episodes") val episodes: List<TvEpisode> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TvEpisode(
    @Json(name = "id") val id: Int,
    @Json(name = "episode_number") val episodeNumber: Int,
    @Json(name = "season_number") val seasonNumber: Int,
    @Json(name = "name") val name: String? = null,
    @Json(name = "overview") val overview: String? = null,
    @Json(name = "still_path") val stillPath: String? = null,
    @Json(name = "air_date") val airDate: String? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null
) {
    val stillUrl: String?
        get() = stillPath?.let { "https://image.tmdb.org/t/p/w500$it" }
}

@JsonClass(generateAdapter = true)
data class ExternalIdsResponse(
    @Json(name = "id") val id: Int,
    @Json(name = "imdb_id") val imdbId: String? = null
)

