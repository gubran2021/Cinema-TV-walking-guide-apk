package com.example.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.SystemClock
import android.view.SoundEffectConstants
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight, zero-latency UI navigation tick sound player for TV D-Pad & focus moves.
 * Generates a soft synthesized 28ms PCM WAV tick in cache so it plays reliably on Android TV
 * boxes, emulators, and phones even when OS navigation sound effects are disabled.
 */
object NavigationSoundPlayer {
    private const val SAMPLE_RATE = 44100
    private const val DURATION_MS = 28
    private const val MIN_INTERVAL_MS = 65L
    private const val TICK_VOLUME = 0.25f
    private const val CACHE_FILE_NAME = "nav_tick_v1.wav"

    private var soundPool: SoundPool? = null
    private var tickSoundId: Int = 0
    private var audioManager: AudioManager? = null

    @Volatile
    private var isLoaded: Boolean = false

    @Volatile
    private var lastPlayMs: Long = 0L

    @Volatile
    private var hasUserNavigated: Boolean = false

    @Volatile
    var isInVideoPlayer: Boolean = false

    fun init(context: Context) {
        hasUserNavigated = false
        if (soundPool != null) return
        val appContext = context.applicationContext
        audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val pool = SoundPool.Builder()
            .setMaxStreams(3)
            .setAudioAttributes(attrs)
            .build()

        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0 && sampleId == tickSoundId) {
                isLoaded = true
            }
        }
        soundPool = pool

        Thread {
            runCatching {
                val wavFile = File(appContext.cacheDir, CACHE_FILE_NAME)
                if (!wavFile.exists() || wavFile.length() < 100L) {
                    wavFile.writeBytes(buildSoftTickWavBytes())
                }
                tickSoundId = pool.load(wavFile.absolutePath, 1)
            }
        }.start()
    }

    /**
     * Plays a crisp, subtle navigation tick when moving focus between items.
     * Safe to call from both MainActivity.dispatchKeyEvent and Compose onFocusChanged;
     * internal debouncing prevents double triggers.
     */
    fun playMove(fromFocusChange: Boolean = false) {
        if (isInVideoPlayer) return
        if (fromFocusChange) {
            if (!hasUserNavigated) return
        } else {
            hasUserNavigated = true
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastPlayMs < MIN_INTERVAL_MS) return

        val am = audioManager
        if (am != null && am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return

        lastPlayMs = now
        val pool = soundPool
        if (pool != null && isLoaded && tickSoundId != 0) {
            pool.play(tickSoundId, TICK_VOLUME, TICK_VOLUME, 1, 0, 1.0f)
        } else {
            runCatching {
                am?.playSoundEffect(SoundEffectConstants.NAVIGATION_RIGHT, TICK_VOLUME)
            }
        }
    }

    fun release() {
        runCatching { soundPool?.release() }
        soundPool = null
        tickSoundId = 0
        isLoaded = false
        hasUserNavigated = false
    }

    private fun buildSoftTickWavBytes(): ByteArray {
        val numSamples = (SAMPLE_RATE * DURATION_MS) / 1000
        val dataSize = numSamples * 2
        val buffer = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)

        // RIFF / WAVE header (PCM 16-bit mono)
        buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
        buffer.putInt(36 + dataSize)
        buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
        buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
        buffer.putInt(16) // PCM chunk size
        buffer.putShort(1) // AudioFormat = PCM
        buffer.putShort(1) // NumChannels = 1
        buffer.putInt(SAMPLE_RATE)
        buffer.putInt(SAMPLE_RATE * 2) // ByteRate
        buffer.putShort(2) // BlockAlign
        buffer.putShort(16) // BitsPerSample
        buffer.put("data".toByteArray(Charsets.US_ASCII))
        buffer.putInt(dataSize)

        var phase = 0.0
        val attackSamples = (SAMPLE_RATE * 0.002).toInt().coerceAtLeast(1)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val progress = i.toDouble() / numSamples.toDouble()
            val freq = 1040.0 - 480.0 * progress
            phase += 2.0 * PI * freq / SAMPLE_RATE.toDouble()

            val attack = if (i < attackSamples) i.toDouble() / attackSamples.toDouble() else 1.0
            val decay = exp(-t * 145.0)
            val tone = sin(phase) + 0.16 * sin(2.0 * phase)
            val sample = (tone * attack * decay * 0.36).coerceIn(-1.0, 1.0)
            buffer.putShort((sample * Short.MAX_VALUE).toInt().toShort())
        }
        return buffer.array()
    }
}
