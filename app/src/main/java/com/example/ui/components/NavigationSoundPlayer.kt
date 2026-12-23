package com.example.ui.components

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import java.io.File

/**
 * Plays the native Google TV / Android TV system focus navigation sound effects
 * via [AudioManager.playSoundEffect], matching the OS launcher and menus.
 */
object NavigationSoundPlayer {
    private const val MIN_INTERVAL_MS = 65L
    private const val LEGACY_CACHE_FILE_NAME = "nav_tick_v1.wav"

    private var audioManager: AudioManager? = null

    @Volatile
    private var lastPlayMs: Long = 0L

    @Volatile
    private var hasUserNavigated: Boolean = false

    @Volatile
    var isInVideoPlayer: Boolean = false

    fun init(context: Context) {
        hasUserNavigated = false
        val appContext = context.applicationContext
        audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        // Clean up the previously synthesized WAV tick file if it exists
        runCatching {
            val legacyFile = File(appContext.cacheDir, LEGACY_CACHE_FILE_NAME)
            if (legacyFile.exists()) {
                legacyFile.delete()
            }
        }
    }

    /**
     * Plays the native Google TV directional focus sound when moving between items.
     * Safe to call from both MainActivity.dispatchKeyEvent and Compose onFocusChanged;
     * internal debouncing prevents double triggers.
     */
    fun playMove(
        fromFocusChange: Boolean = false,
        effectType: Int = AudioManager.FX_FOCUS_NAVIGATION_RIGHT
    ) {
        if (isInVideoPlayer) return
        if (fromFocusChange) {
            if (!hasUserNavigated) return
        } else {
            hasUserNavigated = true
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastPlayMs < MIN_INTERVAL_MS) return

        val am = audioManager ?: return
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return

        lastPlayMs = now
        runCatching {
            am.playSoundEffect(effectType)
        }
    }

    fun release() {
        hasUserNavigated = false
    }
}
