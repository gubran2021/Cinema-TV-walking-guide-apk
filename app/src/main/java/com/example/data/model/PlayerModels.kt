package com.example.data.model

sealed class StreamResolution {
    abstract val serverId: String
    abstract val serverName: String

    data class DirectStream(
        val streamUrl: String,
        val headers: Map<String, String>,
        override val serverName: String,
        override val serverId: String,
        val referer: String,
        val mimeType: String? = null
    ) : StreamResolution()

    data class WebEmbed(
        val embedUrl: String,
        val referer: String,
        override val serverName: String,
        override val serverId: String
    ) : StreamResolution()
}

data class PlayerEpisodeRef(
    val season: Int,
    val episode: Int,
    val title: String = ""
)

data class PlayerSession(
    val tmdbId: Int = 0,
    val title: String,
    val subtitle: String = "",
    val isTv: Boolean = false,
    val season: Int = 1,
    val episode: Int = 1,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val customUrl: String? = null,
    val servers: List<StreamServer> = emptyList(),
    val activeServerIndex: Int = 0,
    val episodes: List<PlayerEpisodeRef> = emptyList(),
    val currentEpisodeIndex: Int = -1,
    val resumePositionMs: Long = 0L,
    val isResolving: Boolean = true,
    val resolution: StreamResolution? = null,
    val failedDirectUrls: Set<String> = emptySet(),
    val failedDirectServerIds: Set<String> = emptySet()
) {
    val activeServer: StreamServer?
        get() = servers.getOrNull(activeServerIndex)
}
