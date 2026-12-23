package com.example.data.model

import java.util.Calendar

data class GenreFilterOption(
    val movieGenreId: Int,
    val label: String,
    val tvGenreId: Int = movieGenreId,
    val tvFallbackGenres: String? = null
)

data class YearFilterOption(
    val id: String,
    val label: String,
    val exactYear: Int? = null,
    val startDate: String? = null,
    val endDate: String? = null
)

data class CountryFilterOption(
    val code: String,
    val label: String
)

data class LanguageFilterOption(
    val code: String,
    val label: String
)

data class NetworkFilterOption(
    val id: String,
    val label: String,
    val tvNetworkId: String? = null,
    val watchProviderId: String? = null,
    val watchRegion: String = "US",
    val fallbackOriginCountry: String? = null,
    val fallbackLanguage: String? = null
)

enum class SortOptionId {
    LATEST,
    MOST_WATCHED,
    TRENDING,
    MOST_POPULAR,
    TOP_RATED,
    NOW_PLAYING
}

data class SortFilterOption(
    val id: SortOptionId,
    val label: String,
    val tvLabel: String = label
) {
    fun labelFor(isTv: Boolean): String = if (isTv) tvLabel else label
}

enum class MediaTypeFilter(val id: String, val label: String, val isTv: Boolean, val keyword: String? = null) {
    MOVIES("movies", "الأفلام", isTv = false),
    TV_SHOWS("tv", "المسلسلات", isTv = true),
    ANIME_MOVIES("anime_movies", "أفلام أنيمي", isTv = false, keyword = "210024"),
    ANIME_TV("anime_tv", "مسلسلات أنيمي", isTv = true, keyword = "210024")
}

data class CategoryFilters(
    val mediaType: MediaTypeFilter? = null,
    val genre: GenreFilterOption? = null,
    val year: YearFilterOption? = null,
    val country: CountryFilterOption? = null,
    val language: LanguageFilterOption? = null,
    val network: NetworkFilterOption? = null,
    val sort: SortFilterOption? = null
) {
    val hasAnyFilter: Boolean
        get() = mediaType != null || genre != null || year != null || country != null || language != null || network != null || sort != null

    val activeCount: Int
        get() = listOfNotNull(mediaType, genre, year, country, language, network, sort).size

    fun effectiveIsTv(category: MediaCategory): Boolean = when (mediaType) {
        MediaTypeFilter.MOVIES, MediaTypeFilter.ANIME_MOVIES -> false
        MediaTypeFilter.TV_SHOWS, MediaTypeFilter.ANIME_TV -> true
        null -> category.isTv
    }

    fun effectiveKeyword(category: MediaCategory): String? = when {
        mediaType?.keyword != null -> mediaType.keyword
        category == MediaCategory.LATEST_ANIME_MOVIES || category == MediaCategory.LATEST_ANIME_TV -> "210024"
        else -> null
    }

    fun filterKey(category: MediaCategory): String {
        val m = mediaType?.id ?: "all"
        val g = genre?.movieGenreId?.toString() ?: "all"
        val y = year?.id ?: "all"
        val c = country?.code ?: "all"
        val l = language?.code ?: "all"
        val n = network?.id ?: "all"
        val s = sort?.id?.name ?: "default"
        return "${category.name}_m:${m}_g:${g}_y:${y}_c:${c}_l:${l}_n:${n}_s:${s}"
    }
}

object CategoryFilterOptions {

    val mediaTypes: List<MediaTypeFilter> = listOf(
        MediaTypeFilter.MOVIES,
        MediaTypeFilter.TV_SHOWS,
        MediaTypeFilter.ANIME_MOVIES,
        MediaTypeFilter.ANIME_TV
    )

    val genres: List<GenreFilterOption> = listOf(
        GenreFilterOption(878, "خيال علمي", tvGenreId = 10765),
        GenreFilterOption(28, "أكشن", tvGenreId = 10759),
        GenreFilterOption(80, "جريمة"),
        GenreFilterOption(9648, "غموض"),
        GenreFilterOption(53, "إثارة", tvFallbackGenres = "9648|80"),
        GenreFilterOption(35, "كوميديا"),
        GenreFilterOption(16, "رسوم متحركة"),
        GenreFilterOption(12, "مغامرة", tvGenreId = 10759),
        GenreFilterOption(14, "فانتازيا", tvGenreId = 10765),
        GenreFilterOption(27, "رعب", tvFallbackGenres = "9648|10765"),
        GenreFilterOption(10751, "عائلي"),
        GenreFilterOption(18, "دراما"),
        GenreFilterOption(10749, "رومانسي", tvFallbackGenres = "18|35"),
        GenreFilterOption(10752, "حرب", tvGenreId = 10768),
        GenreFilterOption(36, "تاريخي", tvFallbackGenres = "10768|18"),
        GenreFilterOption(99, "وثائقي")
    )

    val years: List<YearFilterOption> by lazy {
        val maxYear = maxOf(2026, Calendar.getInstance().get(Calendar.YEAR))
        val exactYears = (maxYear downTo 2010).map { year ->
            YearFilterOption(
                id = year.toString(),
                label = year.toString(),
                exactYear = year
            )
        }
        val decades = listOf(
            YearFilterOption("2000s", "2000 - 2009", startDate = "2000-01-01", endDate = "2009-12-31"),
            YearFilterOption("1990s", "1990 - 1999", startDate = "1990-01-01", endDate = "1999-12-31"),
            YearFilterOption("1980s", "1980 - 1989", startDate = "1980-01-01", endDate = "1989-12-31"),
            YearFilterOption("classic", "قبل 1980", startDate = "1900-01-01", endDate = "1979-12-31")
        )
        exactYears + decades
    }

    val countries: List<CountryFilterOption> = listOf(
        CountryFilterOption("US", "الولايات المتحدة"),
        CountryFilterOption("GB", "المملكة المتحدة"),
        CountryFilterOption("EG", "مصر"),
        CountryFilterOption("SA", "السعودية"),
        CountryFilterOption("AE", "الإمارات"),
        CountryFilterOption("LB", "لبنان"),
        CountryFilterOption("SY", "سوريا"),
        CountryFilterOption("JO", "الأردن"),
        CountryFilterOption("KW", "الكويت"),
        CountryFilterOption("MA", "المغرب"),
        CountryFilterOption("TN", "تونس"),
        CountryFilterOption("DZ", "الجزائر"),
        CountryFilterOption("IQ", "العراق"),
        CountryFilterOption("TR", "تركيا"),
        CountryFilterOption("KR", "كوريا الجنوبية"),
        CountryFilterOption("JP", "اليابان"),
        CountryFilterOption("IN", "الهند"),
        CountryFilterOption("FR", "فرنسا"),
        CountryFilterOption("ES", "إسبانيا"),
        CountryFilterOption("DE", "ألمانيا"),
        CountryFilterOption("IT", "إيطاليا"),
        CountryFilterOption("CA", "كندا"),
        CountryFilterOption("CN", "الصين"),
        CountryFilterOption("AU", "أستراليا"),
        CountryFilterOption("RU", "روسيا"),
        CountryFilterOption("MX", "المكسيك"),
        CountryFilterOption("BR", "البرازيل"),
        CountryFilterOption("SE", "السويد"),
        CountryFilterOption("DK", "الدنمارك"),
        CountryFilterOption("NO", "النرويج"),
        CountryFilterOption("NL", "هولندا"),
        CountryFilterOption("PL", "بولندا")
    )

    val languages: List<LanguageFilterOption> = listOf(
        LanguageFilterOption("ar", "العربية"),
        LanguageFilterOption("en", "الإنجليزية"),
        LanguageFilterOption("tr", "التركية"),
        LanguageFilterOption("ko", "الكورية"),
        LanguageFilterOption("ja", "اليابانية"),
        LanguageFilterOption("hi", "الهندية"),
        LanguageFilterOption("es", "الإسبانية"),
        LanguageFilterOption("fr", "الفرنسية"),
        LanguageFilterOption("de", "الألمانية"),
        LanguageFilterOption("it", "الإيطالية"),
        LanguageFilterOption("zh", "الصينية"),
        LanguageFilterOption("ru", "الروسية"),
        LanguageFilterOption("pt", "البرتغالية"),
        LanguageFilterOption("fa", "الفارسية"),
        LanguageFilterOption("sv", "السويدية"),
        LanguageFilterOption("da", "الدنماركية"),
        LanguageFilterOption("no", "النرويجية"),
        LanguageFilterOption("nl", "الهولندية"),
        LanguageFilterOption("pl", "البولندية"),
        LanguageFilterOption("th", "التايلاندية"),
        LanguageFilterOption("id", "الإندونيسية"),
        LanguageFilterOption("el", "اليونانية")
    )

    val networks: List<NetworkFilterOption> = listOf(
        NetworkFilterOption("netflix", "Netflix", tvNetworkId = "213", watchProviderId = "8", watchRegion = "US"),
        NetworkFilterOption("prime", "Prime Video", tvNetworkId = "1024", watchProviderId = "9|119", watchRegion = "US"),
        NetworkFilterOption("apple_tv", "Apple TV+", tvNetworkId = "2552", watchProviderId = "350", watchRegion = "US"),
        NetworkFilterOption("hbo", "HBO", tvNetworkId = "49", watchProviderId = "1899", watchRegion = "US"),
        NetworkFilterOption("max", "Max", tvNetworkId = "3186", watchProviderId = "1899", watchRegion = "US"),
        NetworkFilterOption("disney_plus", "Disney+", tvNetworkId = "2739", watchProviderId = "337", watchRegion = "US"),
        NetworkFilterOption("hulu", "Hulu", tvNetworkId = "453", watchProviderId = "15", watchRegion = "US"),
        NetworkFilterOption("paramount_plus", "Paramount+", tvNetworkId = "4330", watchProviderId = "531", watchRegion = "US"),
        NetworkFilterOption("peacock", "Peacock", tvNetworkId = "3353", watchProviderId = "386|387", watchRegion = "US"),
        NetworkFilterOption("showtime", "Showtime", tvNetworkId = "67", watchProviderId = "37", watchRegion = "US"),
        NetworkFilterOption("starz", "Starz", tvNetworkId = "318", watchProviderId = "43", watchRegion = "US"),
        NetworkFilterOption("amc", "AMC", tvNetworkId = "174", watchProviderId = "526", watchRegion = "US"),
        NetworkFilterOption("fx", "FX", tvNetworkId = "88", watchRegion = "US"),
        NetworkFilterOption("abc", "ABC", tvNetworkId = "2", watchRegion = "US"),
        NetworkFilterOption("nbc", "NBC", tvNetworkId = "6", watchRegion = "US"),
        NetworkFilterOption("cbs", "CBS", tvNetworkId = "16", watchRegion = "US"),
        NetworkFilterOption("fox", "FOX", tvNetworkId = "19", watchRegion = "US"),
        NetworkFilterOption("cw", "The CW", tvNetworkId = "71", watchRegion = "US")
    )

    fun networksFor(isTv: Boolean): List<NetworkFilterOption> =
        if (isTv) networks else networks.filter { !it.watchProviderId.isNullOrBlank() }

    val sortOptions: List<SortFilterOption> = listOf(
        SortFilterOption(SortOptionId.LATEST, "الأحدث"),
        SortFilterOption(SortOptionId.MOST_WATCHED, "الأكثر مشاهدة"),
        SortFilterOption(SortOptionId.TRENDING, "الأكثر رواجاً"),
        SortFilterOption(SortOptionId.MOST_POPULAR, "الأكثر شعبية"),
        SortFilterOption(SortOptionId.TOP_RATED, "الأعلى تقييماً"),
        SortFilterOption(SortOptionId.NOW_PLAYING, "يعرض الآن في السينما", tvLabel = "يعرض الآن")
    )
}
