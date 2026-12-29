package com.example.player

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Captured PCM audio clip converted to 16 kHz mono WAV with its exact video timeline position.
 */
data class CapturedAudioClip(
    val wavBytes: ByteArray,
    val clipStartPosMs: Long,
    val durationMs: Long,
    val rmsEnergy: Double
)

/**
 * Zero-permission, pass-through Media3 AudioProcessor that taps ExoPlayer's decoded movie/TV
 * audio directly into a small rolling 16 kHz mono ring buffer (max 14s ≈ 448 KB) without altering
 * playback audio quality, speed, or pitch.
 *
 * Thread-safe:
 * - Playback position anchor is updated from the main thread via @Volatile fields.
 * - Audio buffers are read on ExoPlayer's audio thread and copied unchanged to outputBuffer.
 */
@OptIn(UnstableApi::class)
class StreamAudioCaptureProcessor(
    private val maxBufferSeconds: Int = 14
) : AudioProcessor {

    private val maxSamples = maxBufferSeconds * TARGET_SAMPLE_RATE
    private val ringBuffer = ShortArray(maxSamples)
    private val lock = Any()

    private var writeIndex = 0
    private var filledSamples = 0
    private var lastWritePosMs = 0L

    private var inputFormat: AudioFormat = AudioFormat.NOT_SET
    private var reusableBuffer: ByteBuffer = AudioProcessor.EMPTY_BUFFER
    private var outputBuffer: ByteBuffer = AudioProcessor.EMPTY_BUFFER
    private var inputEnded = false
    private var resampleCarry = 0.0

    @Volatile
    var captureEnabled: Boolean = false

    @Volatile
    private var anchorPosMs = 0L

    @Volatile
    private var anchorElapsedMs = 0L

    @Volatile
    private var anchorIsPlaying = false

    fun updatePlaybackAnchor(positionMs: Long, isPlaying: Boolean) {
        anchorPosMs = positionMs.coerceAtLeast(0L)
        anchorElapsedMs = SystemClock.elapsedRealtime()
        anchorIsPlaying = isPlaying
    }

    fun clear() {
        synchronized(lock) {
            writeIndex = 0
            filledSamples = 0
            lastWritePosMs = anchorPosMs
            resampleCarry = 0.0
        }
    }

    private fun estimateCurrentPosMs(): Long {
        val base = anchorPosMs
        if (!anchorIsPlaying) return base
        val elapsedDelta = (SystemClock.elapsedRealtime() - anchorElapsedMs).coerceIn(0L, 2_000L)
        return (base + elapsedDelta).coerceAtLeast(0L)
    }

    /**
     * Snapshots the most recent [maxDurationSec] seconds of captured audio as a 16 kHz mono WAV.
     * Returns null if fewer than [minDurationMs] of audio has been captured since the last seek.
     */
    fun snapshotClip(
        maxDurationSec: Int = 12,
        minDurationMs: Long = 4_000L
    ): CapturedAudioClip? {
        val samples: ShortArray
        val endPosMs: Long
        synchronized(lock) {
            val wanted = (maxDurationSec * TARGET_SAMPLE_RATE).coerceAtMost(maxSamples)
            val count = filledSamples.coerceAtMost(wanted)
            val minSamples = ((minDurationMs * TARGET_SAMPLE_RATE) / 1000L).toInt()
            if (count < minSamples) return null

            samples = ShortArray(count)
            val startIdx = (writeIndex - count + maxSamples) % maxSamples
            for (i in 0 until count) {
                samples[i] = ringBuffer[(startIdx + i) % maxSamples]
            }
            endPosMs = lastWritePosMs
        }

        val durationMs = (samples.size * 1000L) / TARGET_SAMPLE_RATE
        // AudioTrack writes slightly ahead of speaker output (~150ms); align clip start to actual spoken time.
        val clipStartPosMs = (endPosMs - durationMs - 150L).coerceAtLeast(0L)
        val wavBytes = encodePcm16MonoWav(samples, TARGET_SAMPLE_RATE)
        val rms = computeRms(samples)

        return CapturedAudioClip(
            wavBytes = wavBytes,
            clipStartPosMs = clipStartPosMs,
            durationMs = durationMs,
            rmsEnergy = rms
        )
    }

    override fun configure(inputAudioFormat: AudioFormat): AudioFormat {
        val supportedEncoding = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        if (!supportedEncoding || inputAudioFormat.channelCount <= 0 || inputAudioFormat.sampleRate <= 0) {
            inputFormat = AudioFormat.NOT_SET
            return AudioFormat.NOT_SET
        }
        inputFormat = inputAudioFormat
        return inputAudioFormat
    }

    override fun isActive(): Boolean = inputFormat != AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        // Only run locking + resampling when AI audio sync is actively capturing.
        if (captureEnabled) {
            val fmt = inputFormat
            if (fmt != AudioFormat.NOT_SET) {
                tapPcmSamples(inputBuffer, fmt)
            }
        }

        // Exact pass-through copy into a reusable direct buffer (prevents ~50/sec off-heap allocations)
        if (reusableBuffer.capacity() < remaining) {
            reusableBuffer = ByteBuffer.allocateDirect(remaining).order(ByteOrder.nativeOrder())
        } else {
            reusableBuffer.clear()
        }
        reusableBuffer.put(inputBuffer)
        reusableBuffer.flip()
        outputBuffer = reusableBuffer
    }

    private fun tapPcmSamples(buffer: ByteBuffer, fmt: AudioFormat) {
        val startPos = buffer.position()
        val limitPos = buffer.limit()
        val channels = fmt.channelCount
        val srcRate = fmt.sampleRate
        val bytesPerSample = if (fmt.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val frameSize = channels * bytesPerSample
        val frameCount = (limitPos - startPos) / frameSize
        if (frameCount <= 0) return

        val step = srcRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()
        val sampleTimeNow = estimateCurrentPosMs()

        // Prefer front-left & front-right (or center if 5.1) for clean speech energy
        val readOrder = buffer.order()
        val changedOrder = readOrder != ByteOrder.LITTLE_ENDIAN
        if (changedOrder) {
            buffer.order(ByteOrder.LITTLE_ENDIAN)
        }
        try {
            synchronized(lock) {
                var pos = resampleCarry
                while (pos < frameCount) {
                    val frameIdx = pos.toInt()
                    val frameByteOffset = startPos + frameIdx * frameSize
                    var sum = 0f
                    val useChannels = channels.coerceAtMost(6)
                    for (ch in 0 until useChannels) {
                        val sampleOffset = frameByteOffset + ch * bytesPerSample
                        if (sampleOffset + bytesPerSample > limitPos) break
                        val normSample = if (fmt.encoding == C.ENCODING_PCM_FLOAT) {
                            buffer.getFloat(sampleOffset).coerceIn(-1f, 1f)
                        } else {
                            buffer.getShort(sampleOffset) * INV_SHORT_MAX
                        }
                        sum += normSample
                    }
                    val monoFloat = (sum / useChannels.coerceAtLeast(1)).coerceIn(-1f, 1f)
                    val pcm16 = (monoFloat * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                    ringBuffer[writeIndex] = pcm16
                    writeIndex = (writeIndex + 1) % maxSamples
                    if (filledSamples < maxSamples) filledSamples++
                    pos += step
                }
                resampleCarry = (pos - frameCount).coerceAtLeast(0.0)
                lastWritePosMs = sampleTimeNow
            }
        } finally {
            if (changedOrder) {
                buffer.order(readOrder)
            }
            buffer.position(startPos)
        }
    }

    override fun queueEndOfStream() {
        inputEnded = true
    }

    override fun getOutput(): ByteBuffer {
        val out = outputBuffer
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        return out
    }

    override fun isEnded(): Boolean = inputEnded && outputBuffer === AudioProcessor.EMPTY_BUFFER

    override fun flush() {
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        inputEnded = false
        clear()
    }

    override fun reset() {
        flush()
        reusableBuffer = AudioProcessor.EMPTY_BUFFER
        inputFormat = AudioFormat.NOT_SET
    }

    companion object {
        const val TARGET_SAMPLE_RATE = 16_000
        private const val INV_SHORT_MAX = 1f / 32768f

        fun computeRms(samples: ShortArray): Double {
            if (samples.isEmpty()) return 0.0
            var sumSq = 0.0
            for (s in samples) {
                val d = s.toDouble()
                sumSq += d * d
            }
            return sqrt(sumSq / samples.size)
        }

        /**
         * Encodes 16-bit signed little-endian mono PCM samples into a standard 44-byte RIFF WAV byte array.
         */
        fun encodePcm16MonoWav(
            samples: ShortArray,
            sampleRate: Int = TARGET_SAMPLE_RATE
        ): ByteArray {
            val dataSize = samples.size * 2
            val totalChunkSize = 36 + dataSize
            val byteRate = sampleRate * 2
            val baos = ByteArrayOutputStream(44 + dataSize)
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)

            header.put('R'.code.toByte())
            header.put('I'.code.toByte())
            header.put('F'.code.toByte())
            header.put('F'.code.toByte())
            header.putInt(totalChunkSize)
            header.put('W'.code.toByte())
            header.put('A'.code.toByte())
            header.put('V'.code.toByte())
            header.put('E'.code.toByte())
            header.put('f'.code.toByte())
            header.put('m'.code.toByte())
            header.put('t'.code.toByte())
            header.put(' '.code.toByte())
            header.putInt(16) // PCM fmt chunk size
            header.putShort(1) // PCM format tag
            header.putShort(1) // mono channels
            header.putInt(sampleRate)
            header.putInt(byteRate)
            header.putShort(2) // block align
            header.putShort(16) // bits per sample
            header.put('d'.code.toByte())
            header.put('a'.code.toByte())
            header.put('t'.code.toByte())
            header.put('a'.code.toByte())
            header.putInt(dataSize)
            baos.write(header.array())

            val pcmBytes = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            for (s in samples) {
                pcmBytes.putShort(s)
            }
            baos.write(pcmBytes.array())
            return baos.toByteArray()
        }
    }
}
