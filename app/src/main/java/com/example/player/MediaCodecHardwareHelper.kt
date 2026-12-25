package com.example.player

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
    val decoderName: String
)

/**
 * Helper for real Android MediaCodec hardware-accelerated video decoding.
 * Queries android.media.MediaCodecList and builds a hardware-first Media3 MediaCodecSelector.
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
    fun buildSelector(preferSoftware: Boolean): MediaCodecSelector {
        return MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val decoders = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                requiresTunnelingDecoder
            )
            if (preferSoftware) {
                decoders.sortedBy { info ->
                    if (isLikelySoftwareDecoder(info.name) || !info.hardwareAccelerated) 0 else 1
                }
            } else {
                decoders.sortedBy { info ->
                    when {
                        isHardwareDecoder(info) -> 0
                        !isLikelySoftwareDecoder(info.name) -> 1
                        else -> 2
                    }
                }
            }
        }
    }

    /**
     * Queries the device's real MediaCodecList for hardware-accelerated video decoders.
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
                val hwCodec = allCodecs.firstOrNull { info ->
                    if (info.isEncoder) return@firstOrNull false
                    val supportsMime = info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
                    if (!supportsMime) return@firstOrNull false
                    val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        info.isHardwareAccelerated && !info.isSoftwareOnly
                    } else {
                        !isLikelySoftwareDecoder(info.name)
                    }
                    isHw && !isLikelySoftwareDecoder(info.name)
                }
                hwCodec?.let {
                    HardwareCodecCapability(
                        formatLabel = label,
                        mimeType = mime,
                        decoderName = it.name
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
