package com.example.player

import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class VideoQualityOption(
    val title: String,
    val subtitle: String,
    val shortBadge: String,
    val maxResolution: Int?
) {
    AUTO("تلقائي (Auto)", "التكيف الذكي مع سرعة الإنترنت SAAQE", "Auto", null),
    FHD_1080("1080p FHD", "دقة فائقة الوضوح (Full HD)", "1080p", 1080),
    HD_720("720p HD", "دقة عالية قياسية (HD)", "720p", 720),
    SD_480("480p SD", "دقة متوسطة موفرة للباقة", "480p", 480),
    LOW_360("360p", "دقة منخفضة للشبكات الضعيفة", "360p", 360)
}

class SmartAdaptiveAutoQualityEngine(
    private val exoPlayer: ExoPlayer,
    private val trackSelector: DefaultTrackSelector,
    private val onQualityStateChanged: (String) -> Unit = {}
) {
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var monitorJob: Job? = null
    var currentOption: VideoQualityOption = VideoQualityOption.AUTO
        private set
    var currentMode: String = "SAAQE™ Auto HD"
        private set

    fun start() {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            while (isActive) {
                delay(3000L)
                evaluateNetworkAndBuffer()
            }
        }
    }

    fun setQuality(option: VideoQualityOption) {
        currentOption = option
        val builder = trackSelector.buildUponParameters()
        when (option) {
            VideoQualityOption.AUTO -> {
                builder.clearVideoSizeConstraints()
                currentMode = "SAAQE™ Auto HD"
            }
            VideoQualityOption.FHD_1080 -> {
                builder.setMaxVideoSize(1920, 1080)
                currentMode = "1080p ثابت"
            }
            VideoQualityOption.HD_720 -> {
                builder.setMaxVideoSize(1280, 720)
                currentMode = "720p ثابت"
            }
            VideoQualityOption.SD_480 -> {
                builder.setMaxVideoSize(854, 480)
                currentMode = "480p ثابت"
            }
            VideoQualityOption.LOW_360 -> {
                builder.setMaxVideoSize(640, 360)
                currentMode = "360p ثابت"
            }
        }
        trackSelector.parameters = builder.build()
        onQualityStateChanged(currentMode)
    }

    private fun evaluateNetworkAndBuffer() {
        if (currentOption != VideoQualityOption.AUTO) return

        val bufferedDurationMs = exoPlayer.bufferedPosition - exoPlayer.currentPosition
        val isBuffering = exoPlayer.playbackState == ExoPlayer.STATE_BUFFERING

        val parametersBuilder = trackSelector.buildUponParameters()

        when {
            isBuffering || bufferedDurationMs < 2000L -> {
                parametersBuilder.setMaxVideoSize(1280, 720)
                currentMode = "SAAQE™ 720p (تكييف فائق)"
                onQualityStateChanged(currentMode)
            }
            bufferedDurationMs > 8000L -> {
                parametersBuilder.clearVideoSizeConstraints()
                currentMode = "SAAQE™ Auto HD+ (جودة سينمائية)"
                onQualityStateChanged(currentMode)
            }
            else -> {
                parametersBuilder.clearVideoSizeConstraints()
                currentMode = "SAAQE™ Auto HD"
                onQualityStateChanged(currentMode)
            }
        }
        trackSelector.parameters = parametersBuilder.build()
    }

    fun stop() {
        monitorJob?.cancel()
    }
}
