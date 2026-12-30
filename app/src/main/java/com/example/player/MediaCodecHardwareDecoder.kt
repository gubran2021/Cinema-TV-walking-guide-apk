package com.example.player

import android.content.Context
import android.media.MediaCodecList
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

/**
 * Runtime telemetry snapshot for the active Android MediaCodec Hardware Decoder.
 */
data class MediaCodecDecoderStatus(
    val activeDecoderName: String? = null,
    val isHardware: Boolean? = null,
    val isAdaptive: Boolean = false,
    val initDurationMs: Long = 0L,
    val maxResolutionLabel: String? = null,
    val statusLabelAr: String = "جاهز (MediaCodec Hardware Decoder)"
)

/**
 * Dedicated Android MediaCodec Hardware Decoder manager for Media3 ExoPlayer.
 * - Directly configures Media3 renderers with a hardware-first MediaCodecSelector
 *   backed by android.media.MediaCodecList.
 * - Prefers SoC hardware-accelerated decoders (and adaptive playback support when available).
 * - Relies cleanly on Media3's built-in decoder fallback without bouncing between HW+/SW modes
 *   or showing auto-recovery countdowns.
 */
class MediaCodecHardwareDecoder {
    private var activeDecoderName: String? = null
    private var activeIsHardware: Boolean? = null
    private var activeIsAdaptive: Boolean = false
    private var activeInitDurationMs: Long = 0L
    private var activeMaxResolutionLabel: String? = null

    fun reset() {
        activeDecoderName = null
        activeIsHardware = null
        activeIsAdaptive = false
        activeInitDurationMs = 0L
        activeMaxResolutionLabel = null
    }

    fun onDecoderInitialized(
        decoderName: String,
        isHardware: Boolean,
        isAdaptive: Boolean,
        initDurationMs: Long
    ) {
        activeDecoderName = decoderName
        activeIsHardware = isHardware
        activeIsAdaptive = isAdaptive
        activeInitDurationMs = initDurationMs.coerceAtLeast(0L)
        activeMaxResolutionLabel = queryMaxResolutionForDecoder(decoderName)
    }

    @OptIn(UnstableApi::class)
    fun buildCodecSelector(
        preferSoftware: Boolean,
        preferAdaptiveHardware: Boolean = true
    ): MediaCodecSelector {
        return MediaCodecHardwareHelper.buildSelector(
            preferSoftware = preferSoftware,
            preferAdaptiveHardware = preferAdaptiveHardware
        )
    }

    @OptIn(UnstableApi::class)
    fun createRenderersFactory(
        context: Context,
        extensionMode: Int,
        preferSoftware: Boolean,
        preferAdaptiveHardware: Boolean = true,
        audioProcessor: androidx.media3.common.audio.AudioProcessor? = null
    ): DefaultRenderersFactory {
        val selector = buildCodecSelector(
            preferSoftware = preferSoftware,
            preferAdaptiveHardware = preferAdaptiveHardware
        )
        return object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): androidx.media3.exoplayer.audio.AudioSink? {
                if (audioProcessor == null) {
                    return super.buildAudioSink(context, enableFloatOutput, enableAudioTrackPlaybackParams)
                }
                return androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(audioProcessor))
                    .build()
            }
        }
            .setExtensionRendererMode(extensionMode)
            .setMediaCodecSelector(selector)
            .setEnableDecoderFallback(true)
            .apply {
                if (preferSoftware) {
                    forceDisableMediaCodecAsynchronousQueueing()
                }
            }
    }

    fun snapshot(): MediaCodecDecoderStatus {
        val statusLabel = when {
            activeDecoderName.isNullOrBlank() ->
                "جاري تهيئة MediaCodec Hardware Decoder..."
            activeIsHardware == true && activeIsAdaptive ->
                "نشط • MediaCodec Hardware (Adaptive)"
            activeIsHardware == true ->
                "نشط • MediaCodec Hardware"
            activeIsHardware == false ->
                "نشط • MediaCodec Software"
            else ->
                "جاهز (MediaCodec)"
        }
        return MediaCodecDecoderStatus(
            activeDecoderName = activeDecoderName,
            isHardware = activeIsHardware,
            isAdaptive = activeIsAdaptive,
            initDurationMs = activeInitDurationMs,
            maxResolutionLabel = activeMaxResolutionLabel,
            statusLabelAr = statusLabel
        )
    }

    private fun queryMaxResolutionForDecoder(decoderName: String): String? {
        if (decoderName.isBlank()) return null
        return runCatching {
            val allCodecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            val match = allCodecs.firstOrNull { !it.isEncoder && it.name.equals(decoderName, ignoreCase = true) }
                ?: return@runCatching null
            val firstVideoType = match.supportedTypes.firstOrNull { it.startsWith("video/", ignoreCase = true) }
                ?: return@runCatching null
            val videoCaps = match.getCapabilitiesForType(firstVideoType).videoCapabilities ?: return@runCatching null
            val maxW = videoCaps.supportedWidths.upper
            val maxH = videoCaps.supportedHeights.upper
            if (maxW > 0 && maxH > 0) "${maxW}x${maxH}" else null
        }.getOrNull()
    }
}
