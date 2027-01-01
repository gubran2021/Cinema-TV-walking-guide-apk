package com.example.data.subtitle

import android.content.Context

data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class OnlineSubtitleTrack(
    val id: String,
    val label: String,
    val language: String,
    val url: String,
    val source: String = "OpenSubtitles"
) {
    val isArabic: Boolean
        get() {
            val l = language.lowercase()
            return l == "ar" || l == "ara" || l.startsWith("ar-") || l.startsWith("ar_") ||
                l.contains("arab")
        }
}

data class SubtitleStylePrefs(
    val enabled: Boolean = true,
    val fontSizeSp: Int = DEFAULT_FONT_SIZE_SP,
    val bgOpacity: Float = DEFAULT_BG_OPACITY,
    val textColorHex: Long = COLOR_WHITE,
    val offsetMs: Long = 0L
) {
    companion object {
        const val MIN_FONT_SIZE_SP = 16
        const val MAX_FONT_SIZE_SP = 50
        const val DEFAULT_FONT_SIZE_SP = 38
        const val DEFAULT_BG_OPACITY = 0.65f

        const val COLOR_WHITE = 0xFFFFFFFFL
        const val COLOR_GOLD = 0xFFF5C518L
        const val COLOR_CYAN = 0xFF00D2FFL
    }
}

object SubtitleStyleStorage {
    private const val PREFS_NAME = "cinema_tv_prefs"
    private const val KEY_ENABLED = "subtitle_enabled"
    private const val KEY_FONT_SIZE = "subtitle_font_size_sp"
    private const val KEY_BG_OPACITY = "subtitle_bg_opacity"
    private const val KEY_TEXT_COLOR = "subtitle_text_color_hex"

    fun load(context: Context): SubtitleStylePrefs {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val size = prefs.getInt(KEY_FONT_SIZE, SubtitleStylePrefs.DEFAULT_FONT_SIZE_SP)
            .coerceIn(SubtitleStylePrefs.MIN_FONT_SIZE_SP, SubtitleStylePrefs.MAX_FONT_SIZE_SP)
        val opacity = prefs.getFloat(KEY_BG_OPACITY, SubtitleStylePrefs.DEFAULT_BG_OPACITY)
            .coerceIn(0f, 0.9f)
        val color = prefs.getLong(KEY_TEXT_COLOR, SubtitleStylePrefs.COLOR_WHITE)
        val enabled = prefs.getBoolean(KEY_ENABLED, true)
        return SubtitleStylePrefs(
            enabled = enabled,
            fontSizeSp = size,
            bgOpacity = opacity,
            textColorHex = color,
            offsetMs = 0L
        )
    }

    fun save(context: Context, style: SubtitleStylePrefs) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_ENABLED, style.enabled)
            .putInt(
                KEY_FONT_SIZE,
                style.fontSizeSp.coerceIn(
                    SubtitleStylePrefs.MIN_FONT_SIZE_SP,
                    SubtitleStylePrefs.MAX_FONT_SIZE_SP
                )
            )
            .putFloat(KEY_BG_OPACITY, style.bgOpacity.coerceIn(0f, 0.9f))
            .putLong(KEY_TEXT_COLOR, style.textColorHex)
            .apply()
    }
}
