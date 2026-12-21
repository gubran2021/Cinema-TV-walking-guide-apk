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

data class CategoryFilters(
    val genre: GenreFilterOption? = null,
    val year: YearFilterOption? = null,
    val country: CountryFilterOption? = null
) {
    val hasAnyFilter: Boolean
        get() = genre != null || year != null || country != null

    val activeCount: Int
        get() = listOfNotNull(genre, year, country).size

    fun filterKey(category: MediaCategory): String {
        val g = genre?.movieGenreId?.toString() ?: "all"
        val y = year?.id ?: "all"
        val c = country?.code ?: "all"
        return "${category.name}_g:${g}_y:${y}_c:${c}"
    }
}

object CategoryFilterOptions {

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
}
