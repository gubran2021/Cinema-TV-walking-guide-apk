package com.example.player

import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SmartAdaptiveAutoQualityEngine(
    private val exoPlayer: ExoPlayer,
    private val trackSelector: DefaultTrackSelector,
    private val onQualityStateChanged: (String) -> Unit = {}
) {
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var monitorJob: Job? = null
    private var currentMode = "SAAQE™ Auto HD"

    fun start() {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            while (isActive) {
                delay(3000L)
                evaluateNetworkAndBuffer()
            }
        }
    }

    private fun evaluateNetworkAndBuffer() {
        val bufferedDurationMs = exoPlayer.bufferedPosition - exoPlayer.currentPosition
        val isBuffering = exoPlayer.playbackState == ExoPlayer.STATE_BUFFERING

        val parametersBuilder = trackSelector.buildUponParameters()

        when {
            isBuffering || bufferedDurationMs < 2000L -> {
                parametersBuilder.setMaxVideoSize(1280, 720)
                currentMode = "SAAQE™ 720p (تكييف فائق للتوقف)"
                onQualityStateChanged(currentMode)
            }
            bufferedDurationMs > 8000L -> {
                parametersBuilder.clearVideoSizeConstraints()
                currentMode = "SAAQE™ Auto HD+ (جودة سينمائية كاملة)"
                onQualityStateChanged(currentMode)
            }
            else -> {
                parametersBuilder.clearVideoSizeConstraints()
                currentMode = "SAAQE™ Auto HD"
                onQualityStateChanged(currentMode)
            }
        }
        trackSelector.setParameters(parametersBuilder)
    }

    fun stop() {
        monitorJob?.cancel()
    }
}
