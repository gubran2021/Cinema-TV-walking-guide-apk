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
    val isAdaptive: Boolean = false,
    val maxResolutionLabel: String? = null
)

/**
 * Helper for real Android MediaCodec hardware-accelerated video decoding.
 * Queries android.media.MediaCodecList for hardware decoders, adaptive playback support,
 * and VideoCapabilities resolution limits, building a clean hardware-first Media3 selector.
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
        preferAdaptiveHardware: Boolean = true
    ): MediaCodecSelector {
        return MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val decoders = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                requiresTunnelingDecoder
            )
            if (preferSoftware) {
                decoders.sortedWith(
                    compareBy<MediaCodecInfo> { info ->
                        when {
                            isLikelySoftwareDecoder(info.name) || !info.hardwareAccelerated -> 0
                            else -> 1
                        }
                    }
                )
            } else {
                decoders.sortedWith(
                    compareBy<MediaCodecInfo> { info ->
                        when {
                            preferAdaptiveHardware && isHardwareDecoder(info) && info.adaptive -> 0
                            isHardwareDecoder(info) -> 1
                            !isLikelySoftwareDecoder(info.name) -> 2
                            else -> 3
                        }
                    }
                )
            }
        }
    }

    private data class CachedDecoderMeta(
        val isAdaptive: Boolean,
        val maxResolutionLabel: String?
    )

    private val decoderMetaCache = java.util.concurrent.ConcurrentHashMap<String, CachedDecoderMeta>()

    @Volatile
    private var cachedRegularCodecs: Array<AndroidMediaCodecInfo>? = null

    private fun getRegularCodecs(): Array<AndroidMediaCodecInfo> {
        cachedRegularCodecs?.let { return it }
        return synchronized(this) {
            cachedRegularCodecs ?: runCatching {
                MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            }.getOrDefault(emptyArray()).also { cachedRegularCodecs = it }
        }
    }

    private fun getCachedDecoderMeta(decoderName: String): CachedDecoderMeta {
        val key = decoderName.lowercase(Locale.ROOT)
        decoderMetaCache[key]?.let { return it }
        val computed = runCatching {
            val match = getRegularCodecs().firstOrNull {
                !it.isEncoder && it.name.equals(decoderName, ignoreCase = true)
            } ?: return@runCatching CachedDecoderMeta(false, null)
            val isAdaptive = match.supportedTypes.any { type ->
                runCatching {
                    match.getCapabilitiesForType(type)
                        .isFeatureSupported(AndroidMediaCodecInfo.CodecCapabilities.FEATURE_AdaptivePlayback)
                }.getOrDefault(false)
            }
            val firstVideoType = match.supportedTypes.firstOrNull { it.startsWith("video/", ignoreCase = true) }
            val maxRes = if (firstVideoType != null) {
                runCatching {
                    val vc = match.getCapabilitiesForType(firstVideoType).videoCapabilities
                    val maxW = vc?.supportedWidths?.upper ?: 0
                    val maxH = vc?.supportedHeights?.upper ?: 0
                    if (maxW > 0 && maxH > 0) "${maxW}x${maxH}" else null
                }.getOrNull()
            } else {
                null
            }
            CachedDecoderMeta(isAdaptive, maxRes)
        }.getOrDefault(CachedDecoderMeta(false, null))
        decoderMetaCache[key] = computed
        return computed
    }

    /**
     * Checks whether the given decoder name supports adaptive resolution switching for its mime type.
     */
    fun isDecoderAdaptive(decoderName: String): Boolean {
        if (decoderName.isBlank() || isLikelySoftwareDecoder(decoderName)) return false
        return getCachedDecoderMeta(decoderName).isAdaptive
    }

    /**
     * Returns the cached maximum supported resolution label (e.g. "3840x2160") for a video decoder.
     */
    fun getDecoderMaxResolution(decoderName: String): String? {
        if (decoderName.isBlank()) return null
        return getCachedDecoderMeta(decoderName).maxResolutionLabel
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
                    val caps = runCatching { info.getCapabilitiesForType(mime) }.getOrNull()
                    val adaptive = runCatching {
                        caps?.isFeatureSupported(AndroidMediaCodecInfo.CodecCapabilities.FEATURE_AdaptivePlayback) == true
                    }.getOrDefault(false)
                    val maxRes = runCatching {
                        val vc = caps?.videoCapabilities
                        val w = vc?.supportedWidths?.upper ?: 0
                        val h = vc?.supportedHeights?.upper ?: 0
                        if (w > 0 && h > 0) "${w}x${h}" else null
                    }.getOrNull()
                    Triple(info, adaptive, maxRes)
                }

                val best = matching.sortedByDescending { it.second }.firstOrNull()
                best?.let { (info, adaptive, maxRes) ->
                    HardwareCodecCapability(
                        formatLabel = label,
                        mimeType = mime,
                        decoderName = info.name,
                        isAdaptive = adaptive,
                        maxResolutionLabel = maxRes
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
