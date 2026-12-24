package com.example.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.SystemClock
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Plays a Google TV-style focus navigation sound through [SoundPool] on [AudioAttributes.USAGE_MEDIA]
 * so it remains audible even when OS system sound effects are disabled.
 *
 * Prefers the device's own readable system UI focus/tick audio file when accessible, and falls back
 * to a softly synthesized Google TV-style tick cached on disk when SELinux blocks system audio paths.
 */
object NavigationSoundPlayer {
    private const val SAMPLE_RATE = 44100
    private const val DURATION_MS = 24
    private const val MIN_INTERVAL_MS = 65L
    private const val MIN_CLICK_INTERVAL_MS = 180L
    private const val KEY_TO_CLICK_SUPPRESS_MS = 650L
    private const val TICK_VOLUME = 1.0f
    private const val LEGACY_CACHE_FILE_NAME = "nav_tick_v1.wav"
    private const val PREV_CACHE_FILE_NAME = "nav_gtv_tick_v2.wav"
    private const val CACHE_FILE_NAME = "nav_gtv_tick_v3.wav"

    private val SYSTEM_AUDIO_CANDIDATES = listOf(
        "/product/media/audio/ui/Effect_Tick.ogg",
        "/system/media/audio/ui/Effect_Tick.ogg",
        "/system_ext/media/audio/ui/Effect_Tick.ogg",
        "/product/media/audio/ui/Focus.ogg",
        "/system/media/audio/ui/Focus.ogg"
    )

    private var soundPool: SoundPool? = null
    private var tickSoundId: Int = 0
    private var audioManager: AudioManager? = null

    @Volatile
    private var isLoaded: Boolean = false

    @Volatile
    private var lastPlayMs: Long = 0L

    @Volatile
    private var lastClickMs: Long = 0L

    @Volatile
    private var lastKeyClickMs: Long = 0L

    @Volatile
    private var suppressFocusUntilMs: Long = 0L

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
                // Remove old cached synthesized files if present
                listOf(LEGACY_CACHE_FILE_NAME, PREV_CACHE_FILE_NAME).forEach { oldName ->
                    val oldFile = File(appContext.cacheDir, oldName)
                    if (oldFile.exists()) {
                        oldFile.delete()
                    }
                }

                // Prefer real readable Google TV / Android TV system tick audio file
                val systemFile = SYSTEM_AUDIO_CANDIDATES
                    .map { File(it) }
                    .firstOrNull { it.exists() && it.canRead() && it.length() > 100L }

                val audioPath = if (systemFile != null) {
                    systemFile.absolutePath
                } else {
                    val wavFile = File(appContext.cacheDir, CACHE_FILE_NAME)
                    if (!wavFile.exists() || wavFile.length() < 100L) {
                        wavFile.writeBytes(buildGoogleTvTickWavBytes())
                    }
                    wavFile.absolutePath
                }

                tickSoundId = pool.load(audioPath, 1)
            }
        }.start()
    }

    /**
     * Plays the Google TV-style focus navigation sound on USAGE_MEDIA so it always works
     * even if OS sound effects or ringer mode are muted.
     */
    fun playMove(
        fromFocusChange: Boolean = false,
        effectType: Int = AudioManager.FX_FOCUS_NAVIGATION_RIGHT
    ) {
        if (isInVideoPlayer) return
        if (fromFocusChange) {
            if (!hasUserNavigated) return
            if (SystemClock.elapsedRealtime() < suppressFocusUntilMs) return
        } else {
            hasUserNavigated = true
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastPlayMs < MIN_INTERVAL_MS) return

        lastPlayMs = now
        val pool = soundPool
        if (pool != null && isLoaded && tickSoundId != 0) {
            val rate = when (effectType) {
                AudioManager.FX_FOCUS_NAVIGATION_UP -> 1.03f
                AudioManager.FX_FOCUS_NAVIGATION_DOWN -> 0.97f
                else -> 1.0f
            }
            runCatching {
                pool.play(tickSoundId, TICK_VOLUME, TICK_VOLUME, 1, 0, rate)
            }
        } else {
            runCatching {
                audioManager?.playSoundEffect(effectType, TICK_VOLUME)
            }
        }
    }

    /**
     * Plays a single crisp select/confirm click sound when pressing OK/Enter or tapping a poster.
     * Suppresses Compose clickable callbacks triggered on key release right after dispatchKeyEvent
     * so a single OK press never produces two sounds.
     */
    fun playClick(fromUiClick: Boolean = false) {
        if (isInVideoPlayer) return
        hasUserNavigated = true
        val now = SystemClock.elapsedRealtime()
        if (fromUiClick && now - lastKeyClickMs < KEY_TO_CLICK_SUPPRESS_MS) return
        if (now - lastClickMs < MIN_CLICK_INTERVAL_MS) return

        lastClickMs = now
        if (!fromUiClick) {
            lastKeyClickMs = now
        }
        val pool = soundPool
        if (pool != null && isLoaded && tickSoundId != 0) {
            runCatching {
                pool.play(tickSoundId, TICK_VOLUME, TICK_VOLUME, 1, 0, 1.15f)
            }
        } else {
            runCatching {
                audioManager?.playSoundEffect(AudioManager.FX_KEY_CLICK, TICK_VOLUME)
            }
        }
    }

    /**
     * Suppresses focus-change-triggered navigation sounds briefly during programmatic focus
     * transfers (such as opening or closing the side menu) to prevent double playback.
     */
    fun suppressFocusMoveSound(durationMs: Long = 450L) {
        val until = SystemClock.elapsedRealtime() + durationMs
        if (until > suppressFocusUntilMs) {
            suppressFocusUntilMs = until
        }
    }

    fun release() {
        runCatching { soundPool?.release() }
        soundPool = null
        tickSoundId = 0
        isLoaded = false
        hasUserNavigated = false
    }

    /**
     * Soft matte low-mid click modeled after Google TV's subtle focus navigation tick.
     */
    private fun buildGoogleTvTickWavBytes(): ByteArray {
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
        var subPhase = 0.0
        val attackSamples = (SAMPLE_RATE * 0.0015).toInt().coerceAtLeast(1)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val progress = i.toDouble() / numSamples.toDouble()

            // Warm soft pop: drops smoothly from ~680Hz to ~240Hz with subtle body harmonic
            val freq = 680.0 - 440.0 * (progress * progress)
            phase += 2.0 * PI * freq / SAMPLE_RATE.toDouble()
            subPhase += 2.0 * PI * (freq * 0.5) / SAMPLE_RATE.toDouble()

            val attack = if (i < attackSamples) i.toDouble() / attackSamples.toDouble() else 1.0
            val decay = exp(-t * 175.0)
            val tone = 0.72 * sin(phase) + 0.28 * sin(subPhase)
            val sample = (tone * attack * decay * 0.78).coerceIn(-1.0, 1.0)
            buffer.putShort((sample * Short.MAX_VALUE).toInt().toShort())
        }
        return buffer.array()
    }
}
