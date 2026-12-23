package com.example.data.model

enum class MediaCategory(val isTv: Boolean, val defaultTitle: String) {
    NOW_PLAYING_MOVIES(isTv = false, defaultTitle = "يعرض حالياً"),
    POPULAR_MOVIES(isTv = false, defaultTitle = "أفلام شائعة"),
    EXCLUSIVE_MOVIES(isTv = false, defaultTitle = "أفلام حصرية"),
    NETFLIX_MOVIES(isTv = false, defaultTitle = "أفلام نتفليكس"),
    AMAZON_MOVIES(isTv = false, defaultTitle = "أفلام أمازون"),
    AIRING_TODAY_TV(isTv = true, defaultTitle = "مسلسلات تعرض اليوم"),
    NEW_SERIES_TV(isTv = true, defaultTitle = "مسلسلات جديدة"),
    POPULAR_TV(isTv = true, defaultTitle = "مسلسلات شائعة"),
    TOP_RATED_TV(isTv = true, defaultTitle = "مسلسلات الأعلى تقييماً")
}
