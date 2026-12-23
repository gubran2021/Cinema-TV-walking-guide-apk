package com.example.data.model

enum class MediaCategory(val isTv: Boolean, val defaultTitle: String) {
    NOW_PLAYING_MOVIES(isTv = false, defaultTitle = "يعرض حالياً"),
    LATEST_ANIME_MOVIES(isTv = false, defaultTitle = "أفلام أنيمي"),
    POPULAR_MOVIES(isTv = false, defaultTitle = "أفلام شائعة"),
    EXCLUSIVE_MOVIES(isTv = false, defaultTitle = "أفلام حصرية"),
    NEW_ON_STREAMING_MOVIES(isTv = false, defaultTitle = "جديد على منصات البث"),
    NETFLIX_MOVIES(isTv = false, defaultTitle = "أفلام نتفليكس"),
    AMAZON_MOVIES(isTv = false, defaultTitle = "أفلام أمازون"),
    AIRING_TODAY_TV(isTv = true, defaultTitle = "مسلسلات تعرض اليوم"),
    LATEST_ANIME_TV(isTv = true, defaultTitle = "مسلسلات أنيمي"),
    NEW_SERIES_TV(isTv = true, defaultTitle = "مسلسلات جديدة"),
    NEW_ON_STREAMING_TV(isTv = true, defaultTitle = "مسلسلات جديدة على منصات البث"),
    POPULAR_TV(isTv = true, defaultTitle = "مسلسلات شائعة"),
    TOP_RATED_TV(isTv = true, defaultTitle = "مسلسلات الأعلى تقييماً")
}
