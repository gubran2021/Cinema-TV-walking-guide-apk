package com.example.player

import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecList
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import java.util.Locale

data class HardwareCodecCapability(
    val formatLabel: String,
    val mimeType: String,
    val decoderName: String,
    val maxWidth: Int = 0,
    val maxHeight: Int = 0,
    val maxFps: Int = 0,
    val supportsAdaptivePlayback: Boolean = false,
    val isCodec2: Boolean = false
) {
    val resolutionLabel: String
        get() {
            val res = when {
                maxWidth >= 3800 || maxHeight >= 2100 -> "4K"
                maxWidth >= 2500 || maxHeight >= 1400 -> "2K"
                maxWidth >= 1900 || maxHeight >= 1060 -> "1080p"
                maxWidth >= 1200 || maxHeight >= 700 -> "720p"
                maxWidth > 0 && maxHeight > 0 -> "${maxWidth}×${maxHeight}"
                else -> ""
            }
            return when {
                res.isNotEmpty() && maxFps > 0 -> "$res@${maxFps}fps"
                res.isNotEmpty() -> res
                maxFps > 0 -> "${maxFps}fps"
                else -> ""
            }
        }
}

/**
 * Helper for real Android MediaCodec adaptive hardware-accelerated video decoding.
 * Inspects android.media.MediaCodecList video capabilities (resolution, frame rate,
 * adaptive playback, Codec2), ranks decoders dynamically, and supports runtime
 * exclusion of failing or stuttering decoders.
 */
object MediaCodecHardwareHelper {

    fun isLikelySoftwareDecoder(codecName: String): Boolean {
        val lower = codecName.lowercase(Locale.ROOT)
        return lower.startsWith("c2.android.") ||
            lower.startsWith("omx.google.") ||
            lower.startsWith("sw.") ||
            lower.contains(".sw.") ||
            lower.contains("software") ||
            lower.contains("ffmpeg") ||
            lower.contains("libvpx") ||
            lower.contains("libaom") ||
            lower.contains("dav1d")
    }

    fun isCodec2Decoder(codecName: String): Boolean {
        return codecName.lowercase(Locale.ROOT).startsWith("c2.")
    }

    @OptIn(UnstableApi::class)
    fun isHardwareDecoder(info: MediaCodecInfo): Boolean {
        return info.hardwareAccelerated && !isLikelySoftwareDecoder(info.name)
    }

    @OptIn(UnstableApi::class)
    fun supportsAdaptivePlayback(info: MediaCodecInfo): Boolean {
        return info.adaptive
    }

    @OptIn(UnstableApi::class)
    fun isDecoderError(error: PlaybackException): Boolean {
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            PlaybackException.ERROR_CODE_VIDEO_FRAME_PROCESSOR_INIT_FAILED,
            PlaybackException.ERROR_CODE_VIDEO_FRAME_PROCESSING_FAILED -> true
            else -> false
        }
    }

    /**
     * Builds a Media3 MediaCodecSelector that adaptively ranks hardware decoders
     * (preferring Codec2 + adaptive-playback capable hardware decoders), skips
     * runtime-excluded decoders when alternatives exist, and keeps software fallback
     * available so playback never stalls on unsupported profiles.
     */
    @OptIn(UnstableApi::class)
    fun buildSelector(
        preferSoftware: Boolean,
        excludedDecoders: Set<String> = emptySet(),
        prioritizeAdaptivePlayback: Boolean = true
    ): MediaCodecSelector {
        val normalizedExcluded = excludedDecoders.map { it.lowercase(Locale.ROOT) }.toSet()
        return MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val allDecoders = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                requiresTunnelingDecoder
            )
            // Only filter out excluded decoders if at least one alternative remains.
            val candidates = if (normalizedExcluded.isNotEmpty()) {
                val filtered = allDecoders.filterNot { info ->
                    info.name.lowercase(Locale.ROOT) in normalizedExcluded
                }
                filtered.ifEmpty { allDecoders }
            } else {
                allDecoders
            }

            if (preferSoftware) {
                candidates.sortedBy { info ->
                    when {
                        isLikelySoftwareDecoder(info.name) || !info.hardwareAccelerated -> 0
                        else -> 1
                    }
                }
            } else {
                candidates.sortedBy { info ->
                    val isHw = isHardwareDecoder(info)
                    val isAdaptive = prioritizeAdaptivePlayback && info.adaptive
                    val isC2 = isCodec2Decoder(info.name)
                    val isSw = isLikelySoftwareDecoder(info.name)
                    when {
                        isHw && isAdaptive && isC2 -> 0
                        isHw && isAdaptive -> 1
                        isHw && isC2 -> 2
                        isHw -> 3
                        !isSw -> 4
                        else -> 5
                    }
                }
            }
        }
    }

    /**
     * Queries the device's real MediaCodecList for hardware-accelerated video decoders
     * along with their real max resolution, frame rate, and adaptive playback capability.
     */
    fun queryDeviceHardwareCodecs(): List<HardwareCodecCapability> {
        val targets = listOf(
            "H.264/AVC" to MimeTypes.VIDEO_H264,
            "H.265/HEVC" to MimeTypes.VIDEO_H265,
            "VP9" to MimeTypes.VIDEO_VP9,
            "AV1" to MimeTypes.VIDEO_AV1
        )
        return runCatching {
            val allCodecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            targets.mapNotNull { (label, mime) ->
                val candidates = allCodecs.filter { info ->
                    if (info.isEncoder) return@filter false
                    val supportsMime = info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
                    if (!supportsMime) return@filter false
                    val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        info.isHardwareAccelerated && !info.isSoftwareOnly
                    } else {
                        !isLikelySoftwareDecoder(info.name)
                    }
                    isHw && !isLikelySoftwareDecoder(info.name)
                }

                // Prefer Codec2 + adaptive playback capable hardware decoder when multiple exist
                val best = candidates.minByOrNull { info ->
                    val adaptive = runCatching {
                        info.getCapabilitiesForType(mime)
                            .isFeatureSupported(CodecCapabilities.FEATURE_AdaptivePlayback)
                    }.getOrDefault(false)
                    val isC2 = isCodec2Decoder(info.name)
                    when {
                        adaptive && isC2 -> 0
                        adaptive -> 1
                        isC2 -> 2
                        else -> 3
                    }
                } ?: return@mapNotNull null

                val caps = runCatching { best.getCapabilitiesForType(mime) }.getOrNull()
                val videoCaps = caps?.videoCapabilities
                val maxWidth = runCatching { videoCaps?.supportedWidths?.upper ?: 0 }.getOrDefault(0)
                val maxHeight = runCatching { videoCaps?.supportedHeights?.upper ?: 0 }.getOrDefault(0)
                val maxFps = runCatching {
                    val sampleW = when {
                        maxWidth >= 3840 && maxHeight >= 2160 -> 3840
                        maxWidth >= 1920 && maxHeight >= 1080 -> 1920
                        maxWidth >= 1280 && maxHeight >= 720 -> 1280
                        else -> maxWidth
                    }
                    val sampleH = when (sampleW) {
                        3840 -> 2160
                        1920 -> 1080
                        1280 -> 720
                        else -> maxHeight
                    }
                    if (videoCaps != null && sampleW > 0 && sampleH > 0) {
                        videoCaps.getSupportedFrameRatesFor(sampleW, sampleH).upper.toInt()
                    } else {
                        videoCaps?.supportedFrameRates?.upper?.toInt() ?: 0
                    }
                }.getOrDefault(0)
                val adaptive = runCatching {
                    caps?.isFeatureSupported(CodecCapabilities.FEATURE_AdaptivePlayback) ?: false
                }.getOrDefault(false)

                HardwareCodecCapability(
                    formatLabel = label,
                    mimeType = mime,
                    decoderName = best.name,
                    maxWidth = maxWidth,
                    maxHeight = maxHeight,
                    maxFps = maxFps,
                    supportsAdaptivePlayback = adaptive,
                    isCodec2 = isCodec2Decoder(best.name)
                )
            }
        }.getOrDefault(emptyList())
    }
}
