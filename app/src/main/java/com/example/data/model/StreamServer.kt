package com.example.data.model

data class StreamServer(
    val id: String,
    val name: String,
    val description: String,
    val movieUrlPattern: String,
    val tvUrlPattern: String,
    val animeUrlPattern: String? = null
) {
    fun getStreamUrl(
        tmdbId: Int,
        season: Int = 1,
        episode: Int = 1,
        isTv: Boolean = false,
        isAnime: Boolean = false
    ): String {
        return when {
            isAnime && !animeUrlPattern.isNullOrBlank() -> animeUrlPattern
                .replace("{id}", tmdbId.toString())
                .replace("{s}", season.toString())
                .replace("{e}", episode.toString())
            isTv -> tvUrlPattern
                .replace("{id}", tmdbId.toString())
                .replace("{s}", season.toString())
                .replace("{e}", episode.toString())
            else -> movieUrlPattern
                .replace("{id}", tmdbId.toString())
        }
    }

    companion object {
        private const val CINEZO_PARAMS =
            "autoplay=false&poster=true&chromecast=true&servericon=true&setting=true&pip=true&font=Roboto&fontcolor=6f63ff&fontsize=20&opacity=0.5&primarycolor=e8b86d&secondarycolor=0a0a12&iconcolor=ffffff"

        val ALL_SERVERS = listOf(
            StreamServer(
                id = "vidly",
                name = "Vidly Pro (سيرفر 1)",
                description = "سيرفر احترافي سريع يدعم الأفلام والمسلسلات والأنمي",
                movieUrlPattern = "https://vidly.pro/movie/{id}",
                tvUrlPattern = "https://vidly.pro/tv/{id}/{s}/{e}"
            ),
            StreamServer(
                id = "vidup",
                name = "VidUp Server (سيرفر 2)",
                description = "سيرفر سريع استجابة عالية وبدون تقطيع",
                movieUrlPattern = "https://vidup.to/movie/{id}",
                tvUrlPattern = "https://vidup.to/tv/{id}/{s}/{e}"
            ),
            StreamServer(
                id = "vidfast",
                name = "VidFast Server (سيرفر 3)",
                description = "سيرفر سريع عالي السرعة يدعم الأفلام والمسلسلات",
                movieUrlPattern = "https://player.vidfast.vc/movie/{id}",
                tvUrlPattern = "https://player.vidfast.vc/tv/{id}/{s}/{e}"
            ),
            StreamServer(
                id = "vidy",
                name = "Vidy Server (سيرفر 4)",
                description = "مشغل حديث وخفيف يدعم الأفلام والمسلسلات والأنمي",
                movieUrlPattern = "https://www.vidy.st/movie/{id}",
                tvUrlPattern = "https://www.vidy.st/tv/{id}/{s}/{e}"
            ),
            StreamServer(
                id = "vidlink",
                name = "VidLink Pro (سيرفر 5)",
                description = "السيرفر البديل فائق السرعة - يدعم الترجمة والتشغيل المباشر",
                movieUrlPattern = "https://vidlink.pro/movie/{id}",
                tvUrlPattern = "https://vidlink.pro/tv/{id}/{s}/{e}"
            ),
            StreamServer(
                id = "vidzee",
                name = "VidZee (سيرفر 6)",
                description = "مشغل حديث مخصص للأجهزة والشاشات التلفزيونية الذكية",
                movieUrlPattern = "https://player.vidzee.wtf/embed/movie/{id}",
                tvUrlPattern = "https://player.vidzee.wtf/embed/tv/{id}/{s}/{e}"
            ),
            StreamServer(
                id = "vidrock_net",
                name = "VidRock Net (سيرفر 7)",
                description = "سيرفر موثوق لبث الفيديو سريع التحميل",
                movieUrlPattern = "https://vidrock.net/movie/{id}",
                tvUrlPattern = "https://vidrock.net/tv/{id}/{s}/{e}"
            ),
            StreamServer(
                id = "vidrock_to",
                name = "VidRock To (سيرفر 8)",
                description = "سيرفر بديل سريع الاستجابة وخفيف على الشاشات",
                movieUrlPattern = "https://vidrock.to/movie/{id}",
                tvUrlPattern = "https://vidrock.to/tv/{id}/{s}/{e}"
            ),
            StreamServer(
                id = "xpass",
                name = "XPass Server (سيرفر 9)",
                description = "سيرفر سريع يدعم الأفلام والمسلسلات بجودة عالية",
                movieUrlPattern = "https://play.xpass.top/e/movie/{id}",
                tvUrlPattern = "https://play.xpass.top/e/tv/{id}/{s}/{e}"
            ),
            StreamServer(
                id = "vidqueen",
                name = "VidQueen Server (سيرفر 10)",
                description = "سيرفر مميز وبث مستقر للأجهزة الذكية والشاشات",
                movieUrlPattern = "https://vidqueen.st/embed/movie/{id}",
                tvUrlPattern = "https://vidqueen.st/embed/tv/{id}/{s}/{e}"
            ),
            StreamServer(
                id = "movenerds",
                name = "MoveNerds Server (سيرفر 11)",
                description = "سيرفر بديل متوافق مع كافة المشغلات والشاشات",
                movieUrlPattern = "https://movenerds.space/watch/movie/{id}",
                tvUrlPattern = "https://movenerds.space/watch/tv/{id}/{s}/{e}"
            ),
            StreamServer(
                id = "hexa",
                name = "Hexa Server (سيرفر 12)",
                description = "سيرفر مستقر وسريع التحميل",
                movieUrlPattern = "https://hexa.su/watch/movie/{id}",
                tvUrlPattern = "https://hexa.su/watch/tv/{id}/{s}/{e}"
            ),
            StreamServer(
                id = "cinezo",
                name = "Cinezo Server (سيرفر 13)",
                description = "مشغل حديث يدعم الأفلام والمسلسلات والأنمي بدقة ممتازة",
                movieUrlPattern = "https://player.cinezo.live/embed/movie/{id}?$CINEZO_PARAMS",
                tvUrlPattern = "https://player.cinezo.live/embed/tv/{id}/{s}/{e}?$CINEZO_PARAMS",
                animeUrlPattern = "https://player.cinezo.live/embed/anime/{id}/{e}?$CINEZO_PARAMS"
            ),
            StreamServer(
                id = "vidsrc",
                name = "VidSrc Server (سيرفر 14)",
                description = "سيرفر رئيسي شهير يدعم الأفلام والمسلسلات بثبات عالي",
                movieUrlPattern = "https://vidsrc.tw/embed/movie/{id}",
                tvUrlPattern = "https://vidsrc.tw/embed/tv/{id}/{s}/{e}"
            ),
            StreamServer(
                id = "vidstuck",
                name = "VidStuck Server (سيرفر 15)",
                description = "سيرفر إضافي سريع وخفيف لمشاهدة الأفلام والمسلسلات",
                movieUrlPattern = "https://www.vidstuck.cc/embed/movie/{id}",
                tvUrlPattern = "https://www.vidstuck.cc/embed/tv/{id}/{s}/{e}"
            ),
            StreamServer(
                id = "vidads",
                name = "0VidAds Server (سيرفر 16)",
                description = "سيرفر مخصص مع دعم العلامة التجارية StreameX",
                movieUrlPattern = "https://0vidads.top/embed/movie/{id}/?branding=StreameX&loading=1&back=true",
                tvUrlPattern = "https://0vidads.top/embed/tv/{id}/{s}/{e}/?branding=StreameX&loading=1&back=true"
            )
        )

        val DEFAULT_SERVER = ALL_SERVERS.first()

        fun findById(serverId: String?): StreamServer? {
            if (serverId.isNullOrBlank()) return null
            return ALL_SERVERS.firstOrNull { it.id == serverId }
        }

        fun resolvePreferredServer(favoriteServerId: String?): StreamServer {
            return findById(favoriteServerId) ?: DEFAULT_SERVER
        }

        fun orderedWithFavorite(favoriteServerId: String?): List<StreamServer> {
            val fav = findById(favoriteServerId) ?: return ALL_SERVERS
            return listOf(fav) + ALL_SERVERS.filterNot { it.id == fav.id }
        }
    }
}

data class ExtractedStreamLink(
    val serverId: String = "",
    val serverName: String,
    val embedUrl: String,
    val tmdbId: Int,
    val title: String,
    val isTv: Boolean,
    val season: Int,
    val episode: Int
)
