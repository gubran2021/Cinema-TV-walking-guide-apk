package com.example.player

import android.os.SystemClock

/**
 * High-level runtime state of the Smart Adaptive Decoder Engine.
 */
data class DecoderHealthSnapshot(
    val activeDecoderName: String? = null,
    val isHardware: Boolean? = null,
    val isAdaptive: Boolean = false,
    val totalDroppedFrames: Int = 0,
    val windowDroppedFrames: Int = 0,
    val switchCount: Int = 0,
    val recoveryAttempted: Boolean = false,
    val isInTempRecovery: Boolean = false,
    val recoveryCountdownSec: Int = 0,
    val quarantinedCodecs: Set<String> = emptySet(),
    val statusLabelAr: String = "جاهز (تكيّف ذكي)",
    val lastEventReasonAr: String? = null
)

sealed interface DecoderAction {
    data object None : DecoderAction

    data class SwitchToFallbackSw(
        val reasonAr: String,
        val scheduleRecoveryMs: Long?,
        val quarantineCodec: String?
    ) : DecoderAction

    data class RecoverToHwPlus(
        val reasonAr: String
    ) : DecoderAction

    data class EscalateNextServer(
        val reasonAr: String
    ) : DecoderAction
}

/**
 * Smart Adaptive Decoder Engine:
 * - Monitors real ExoPlayer MediaCodec initialization, playback errors, startup stalls,
 *   and sliding-window dropped video frames.
 * - Immediately falls back from HW+ to SW on error, stall, or severe frame drops while
 *   quarantining problematic codecs for the current stream.
 * - Automatically schedules recovery back to HW+ after 5 seconds.
 * - Prevents infinite flip-flop loops: if HW+ fails a second time on the same stream,
 *   it holds steady on SW (or escalates to the next server if SW itself fails).
 */
class SmartAdaptiveDecoderEngine(
    private val recoveryDelayMs: Long = AUTO_RECOVERY_DELAY_MS,
    private val stallTimeoutMs: Long = STARTUP_STALL_TIMEOUT_MS,
    private val severeDropThreshold: Int = SEVERE_DROPPED_FRAMES_THRESHOLD,
    private val dropWindowMs: Long = DROPPED_FRAMES_WINDOW_MS
) {
    private var currentStreamUrl: String? = null
    private var activeDecoderName: String? = null
    private var activeIsHardware: Boolean? = null
    private var activeIsAdaptive: Boolean = false
    private var totalDroppedFrames: Int = 0
    private var windowDroppedFrames: Int = 0
    private var windowStartMs: Long = 0L
    private var playbackReadyTimestampMs: Long = 0L

    private var switchCount: Int = 0
    private var hwFailureCount: Int = 0
    private var isInTempRecovery: Boolean = false
    private var recoveryCountdownSec: Int = 0
    private var lastEventReasonAr: String? = null
    private val quarantinedCodecs = linkedSetOf<String>()

    fun getStallTimeoutMs(): Long = stallTimeoutMs
    fun getRecoveryDelayMs(): Long = recoveryDelayMs
    fun getQuarantinedCodecs(): Set<String> = quarantinedCodecs.toSet()

    fun resetForStream(streamUrl: String?) {
        if (currentStreamUrl == streamUrl && streamUrl != null) return
        currentStreamUrl = streamUrl
        activeDecoderName = null
        activeIsHardware = null
        activeIsAdaptive = false
        totalDroppedFrames = 0
        windowDroppedFrames = 0
        windowStartMs = 0L
        playbackReadyTimestampMs = 0L
        switchCount = 0
        hwFailureCount = 0
        isInTempRecovery = false
        recoveryCountdownSec = 0
        lastEventReasonAr = null
        quarantinedCodecs.clear()
    }

    fun onManualModeChange() {
        isInTempRecovery = false
        recoveryCountdownSec = 0
        windowDroppedFrames = 0
        windowStartMs = 0L
        lastEventReasonAr = "تبديل يدوي بواسطة المستخدم"
    }

    fun onDecoderInitialized(decoderName: String, isHardware: Boolean, isAdaptive: Boolean) {
        activeDecoderName = decoderName
        activeIsHardware = isHardware
        activeIsAdaptive = isAdaptive
        windowDroppedFrames = 0
        windowStartMs = SystemClock.elapsedRealtime()
    }

    fun onPlaybackReady() {
        if (playbackReadyTimestampMs == 0L) {
            playbackReadyTimestampMs = SystemClock.elapsedRealtime()
        }
    }

    fun onRecoveryCountdownTick(remainingSec: Int) {
        recoveryCountdownSec = remainingSec.coerceAtLeast(0)
    }

    /**
     * Records dropped frames without forcing Compose state updates on every frame drop.
     * Returns a [DecoderAction] only when severe sustained frame dropping crosses the smart threshold.
     */
    fun onDroppedFrames(
        droppedFrames: Int,
        currentlyOnHwPlus: Boolean,
        nowElapsedMs: Long = SystemClock.elapsedRealtime()
    ): DecoderAction {
        if (droppedFrames <= 0) return DecoderAction.None
        totalDroppedFrames += droppedFrames

        // Give the decoder a short warm-up grace period after reaching STATE_READY
        if (playbackReadyTimestampMs == 0L || (nowElapsedMs - playbackReadyTimestampMs) < WARMUP_GRACE_MS) {
            return DecoderAction.None
        }

        if (windowStartMs == 0L || (nowElapsedMs - windowStartMs) > dropWindowMs) {
            windowStartMs = nowElapsedMs
            windowDroppedFrames = droppedFrames
        } else {
            windowDroppedFrames += droppedFrames
        }

        if (currentlyOnHwPlus && windowDroppedFrames >= severeDropThreshold && hwFailureCount < MAX_HW_FALLBACKS_PER_STREAM) {
            return triggerHwFallback(
                reasonLabel = "تساقط إطارات مرتفع ($windowDroppedFrames إطار)"
            )
        }
        return DecoderAction.None
    }

    fun onPlaybackError(currentlyOnHwPlus: Boolean, currentlyOnSwFallback: Boolean): DecoderAction {
        return when {
            currentlyOnHwPlus && hwFailureCount < MAX_HW_FALLBACKS_PER_STREAM -> {
                triggerHwFallback(reasonLabel = "خطأ في فك الترميز")
            }
            currentlyOnSwFallback -> {
                lastEventReasonAr = "تعذر التشغيل على وضع SW الاحتياطي"
                isInTempRecovery = false
                recoveryCountdownSec = 0
                DecoderAction.EscalateNextServer(
                    reasonAr = "🔄 Smart Decoder — تعذر التشغيل، جاري التحويل لسيرفر بديل"
                )
            }
            else -> {
                DecoderAction.EscalateNextServer(
                    reasonAr = "🔄 Smart Decoder — انتقال تلقائي للسيرفر التالي"
                )
            }
        }
    }

    fun onStartupStall(currentlyOnHwPlus: Boolean): DecoderAction {
        if (currentlyOnHwPlus && hwFailureCount < MAX_HW_FALLBACKS_PER_STREAM) {
            return triggerHwFallback(reasonLabel = "تأخر بدء البث")
        }
        return DecoderAction.None
    }

    fun onRecoveryTimerComplete(currentlyOnSw: Boolean): DecoderAction {
        if (!isInTempRecovery || !currentlyOnSw) {
            isInTempRecovery = false
            recoveryCountdownSec = 0
            return DecoderAction.None
        }
        isInTempRecovery = false
        recoveryCountdownSec = 0
        switchCount += 1
        windowDroppedFrames = 0
        windowStartMs = 0L
        playbackReadyTimestampMs = 0L
        lastEventReasonAr = "عودة تلقائية ذكية إلى HW+"
        return DecoderAction.RecoverToHwPlus(
            reasonAr = "⚡ Smart Decoder — العودة التلقائية إلى HW+"
        )
    }

    fun snapshot(currentlyOnSw: Boolean): DecoderHealthSnapshot {
        val statusLabel = when {
            isInTempRecovery && currentlyOnSw && recoveryCountdownSec > 0 ->
                "استرداد ذكي — العودة إلى HW+ خلال ${recoveryCountdownSec}ث"
            isInTempRecovery && currentlyOnSw ->
                "استرداد ذكي نشط (SW مؤقت)"
            hwFailureCount >= MAX_HW_FALLBACKS_PER_STREAM && currentlyOnSw ->
                "مثبّت على SW لضمان الاستقرار"
            activeIsHardware == true && activeIsAdaptive ->
                "مثالي • عتاد تكيفي (Adaptive HW)"
            activeIsHardware == true ->
                "مستقر • عتاد قياسي (HW)"
            activeIsHardware == false ->
                "معالجة برمجية (SW)"
            else ->
                "تهيئة المحرك التكيفي..."
        }
        return DecoderHealthSnapshot(
            activeDecoderName = activeDecoderName,
            isHardware = activeIsHardware,
            isAdaptive = activeIsAdaptive,
            totalDroppedFrames = totalDroppedFrames,
            windowDroppedFrames = windowDroppedFrames,
            switchCount = switchCount,
            recoveryAttempted = hwFailureCount > 0,
            isInTempRecovery = isInTempRecovery,
            recoveryCountdownSec = recoveryCountdownSec,
            quarantinedCodecs = quarantinedCodecs.toSet(),
            statusLabelAr = statusLabel,
            lastEventReasonAr = lastEventReasonAr
        )
    }

    private fun triggerHwFallback(reasonLabel: String): DecoderAction.SwitchToFallbackSw {
        hwFailureCount += 1
        switchCount += 1
        val failingCodec = activeDecoderName?.takeIf { activeIsHardware == true }
        val shouldScheduleRecovery = hwFailureCount == 1
        if (failingCodec != null && hwFailureCount >= MAX_HW_FALLBACKS_PER_STREAM) {
            quarantinedCodecs.add(failingCodec)
        }
        windowDroppedFrames = 0
        windowStartMs = 0L
        playbackReadyTimestampMs = 0L
        isInTempRecovery = shouldScheduleRecovery
        recoveryCountdownSec = if (shouldScheduleRecovery) (recoveryDelayMs / 1000L).toInt() else 0
        lastEventReasonAr = reasonLabel

        val banner = if (shouldScheduleRecovery) {
            "⚡ Smart Decoder — $reasonLabel، تحويل تكيفي إلى SW (العودة لـ HW+ بعد ${recoveryDelayMs / 1000L} ثوانٍ)"
        } else {
            "⚡ Smart Decoder — تم التثبيت على SW لضمان سلاسة التشغيل بدون تقطيع"
        }

        return DecoderAction.SwitchToFallbackSw(
            reasonAr = banner,
            scheduleRecoveryMs = if (shouldScheduleRecovery) recoveryDelayMs else null,
            quarantineCodec = failingCodec
        )
    }

    companion object {
        const val AUTO_RECOVERY_DELAY_MS = 5_000L
        const val STARTUP_STALL_TIMEOUT_MS = 8_000L
        const val SEVERE_DROPPED_FRAMES_THRESHOLD = 30
        const val DROPPED_FRAMES_WINDOW_MS = 6_000L
        const val WARMUP_GRACE_MS = 3_000L
        const val MAX_HW_FALLBACKS_PER_STREAM = 2
    }
}
