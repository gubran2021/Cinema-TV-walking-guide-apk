package com.example.player

import android.media.MediaCodecInfo as AndroidMediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import java.util.Locale

data class HardwareCodecCapability(
    val formatLabel: String,
    val mimeType: String,
    val decoderName: String,
    val isAdaptive: Boolean = false
)

/**
 * Helper for real Android MediaCodec adaptive hardware-accelerated video decoding.
 * Queries android.media.MediaCodecList for adaptive playback support and builds a
 * smart, adaptive, quarantine-aware Media3 MediaCodecSelector.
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

    @OptIn(UnstableApi::class)
    fun isHardwareDecoder(info: MediaCodecInfo): Boolean {
        return info.hardwareAccelerated && !isLikelySoftwareDecoder(info.name)
    }

    @OptIn(UnstableApi::class)
    fun buildSelector(
        preferSoftware: Boolean,
        quarantinedCodecs: Set<String> = emptySet(),
        preferAdaptiveHardware: Boolean = true
    ): MediaCodecSelector {
        val normalizedQuarantine = quarantinedCodecs.map { it.lowercase(Locale.ROOT) }.toSet()
        return MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val decoders = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                requiresTunnelingDecoder
            )
            if (preferSoftware) {
                decoders.sortedWith(
                    compareBy<MediaCodecInfo> { info ->
                        val isQuarantined = info.name.lowercase(Locale.ROOT) in normalizedQuarantine
                        when {
                            !isQuarantined && (isLikelySoftwareDecoder(info.name) || !info.hardwareAccelerated) -> 0
                            !isQuarantined -> 1
                            isLikelySoftwareDecoder(info.name) || !info.hardwareAccelerated -> 2
                            else -> 3
                        }
                    }
                )
            } else {
                decoders.sortedWith(
                    compareBy<MediaCodecInfo> { info ->
                        val isQuarantined = info.name.lowercase(Locale.ROOT) in normalizedQuarantine
                        if (isQuarantined) {
                            10
                        } else {
                            when {
                                preferAdaptiveHardware && isHardwareDecoder(info) && info.adaptive -> 0
                                isHardwareDecoder(info) -> 1
                                !isLikelySoftwareDecoder(info.name) -> 2
                                else -> 3
                            }
                        }
                    }
                )
            }
        }
    }

    /**
     * Checks whether the given decoder name supports adaptive resolution switching for its mime type.
     */
    fun isDecoderAdaptive(decoderName: String): Boolean {
        if (decoderName.isBlank() || isLikelySoftwareDecoder(decoderName)) return false
        return runCatching {
            val allCodecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            val match = allCodecs.firstOrNull { !it.isEncoder && it.name.equals(decoderName, ignoreCase = true) }
                ?: return@runCatching false
            match.supportedTypes.any { type ->
                runCatching {
                    match.getCapabilitiesForType(type)
                        .isFeatureSupported(AndroidMediaCodecInfo.CodecCapabilities.FEATURE_AdaptivePlayback)
                }.getOrDefault(false)
            }
        }.getOrDefault(false)
    }

    /**
     * Queries the device's real MediaCodecList for hardware-accelerated video decoders,
     * preferring adaptive decoders when multiple implementations exist for the same format.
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
                val matching = allCodecs.filter { info ->
                    if (info.isEncoder) return@filter false
                    val supportsMime = info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
                    if (!supportsMime) return@filter false
                    val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        info.isHardwareAccelerated && !info.isSoftwareOnly
                    } else {
                        !isLikelySoftwareDecoder(info.name)
                    }
                    isHw && !isLikelySoftwareDecoder(info.name)
                }.map { info ->
                    val adaptive = runCatching {
                        info.getCapabilitiesForType(mime)
                            .isFeatureSupported(AndroidMediaCodecInfo.CodecCapabilities.FEATURE_AdaptivePlayback)
                    }.getOrDefault(false)
                    info to adaptive
                }

                val best = matching.sortedByDescending { it.second }.firstOrNull()
                best?.let { (info, adaptive) ->
                    HardwareCodecCapability(
                        formatLabel = label,
                        mimeType = mime,
                        decoderName = info.name,
                        isAdaptive = adaptive
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
