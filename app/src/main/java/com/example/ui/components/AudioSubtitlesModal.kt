package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaDark
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite
import java.util.Locale

data class EmbeddedAudioTrack(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String?,
    val languageCode: String?,
    val channelCount: Int,
    val sampleRate: Int,
    val bitrateBps: Int,
    val codecs: String?,
    val mimeType: String?,
    val isSelected: Boolean,
    val isSupported: Boolean
) {
    val languageDisplayName: String
        get() = formatTrackLanguageName(languageCode, fallback = "مسار صوتي ${groupIndex + 1}.${trackIndex + 1}")

    val displayTitle: String
        get() {
            val cleanLabel = label?.trim().orEmpty()
            return when {
                cleanLabel.isNotBlank() && !cleanLabel.equals(languageDisplayName, ignoreCase = true) &&
                    !cleanLabel.equals(languageCode, ignoreCase = true) -> "$languageDisplayName — $cleanLabel"
                cleanLabel.isNotBlank() -> cleanLabel
                else -> languageDisplayName
            }
        }

    val isArabicTrack: Boolean
        get() = isArabicTrackMetadata(languageCode, label)

    val isEnglishTrack: Boolean
        get() = isEnglishTrackMetadata(languageCode, label)

    val codecBadge: String
        get() {
            val c = (codecs ?: "").lowercase(Locale.US)
            val m = (mimeType ?: "").lowercase(Locale.US)
            return when {
                c.contains("ec-3") || c.contains("eac3") || m.contains("eac3") -> "E-AC3"
                c.contains("ac-3") || c.contains("ac3") || m.contains("ac3") -> "AC3"
                c.contains("ac-4") || m.contains("ac4") -> "AC4"
                c.contains("opus") || m.contains("opus") -> "OPUS"
                c.contains("flac") || m.contains("flac") -> "FLAC"
                c.contains("mp4a") || c.contains("aac") || m.contains("mp4a") -> "AAC"
                c.contains("dtsc") || c.contains("dtsh") || c.contains("dtse") || m.contains("vnd.dts") -> "DTS"
                c.contains("truehd") || m.contains("true-hd") -> "TrueHD"
                c.contains("mp3") || m.contains("mpeg") -> "MP3"
                c.contains("vorbis") || m.contains("vorbis") -> "VORBIS"
                c.contains("pcm") || m.contains("raw") -> "PCM"
                else -> "AUDIO"
            }
        }

    val channelLabel: String?
        get() = when (channelCount) {
            1 -> "Mono"
            2 -> "Stereo 2.0"
            3 -> "2.1"
            6 -> "5.1"
            8 -> "7.1"
            in 4..16 -> "${channelCount}ch"
            else -> null
        }

    val formattedDetails: String
        get() = buildList {
            channelLabel?.let { add(it) }
            if (bitrateBps > 0) add("${(bitrateBps / 1000).coerceAtLeast(1)} kbps")
            if (sampleRate > 0) {
                val khz = sampleRate / 1000.0
                val khzText = if (khz % 1.0 == 0.0) {
                    "${khz.toInt()} kHz"
                } else {
                    String.format(Locale.US, "%.1f kHz", khz)
                }
                add(khzText)
            }
        }.joinToString("  •  ")
}

data class EmbeddedSubtitleTrack(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String?,
    val languageCode: String?,
    val mimeType: String?,
    val isSelected: Boolean,
    val isSupported: Boolean,
    val codecs: String? = null
) {
    val languageDisplayName: String
        get() = formatTrackLanguageName(languageCode, fallback = "ترجمة مدمجة ${groupIndex + 1}.${trackIndex + 1}")

    val displayTitle: String
        get() {
            val cleanLabel = label?.trim().orEmpty()
            return when {
                cleanLabel.isNotBlank() && !cleanLabel.equals(languageDisplayName, ignoreCase = true) &&
                    !cleanLabel.equals(languageCode, ignoreCase = true) -> "$languageDisplayName — $cleanLabel"
                cleanLabel.isNotBlank() -> cleanLabel
                else -> languageDisplayName
            }
        }

    val isArabicTrack: Boolean
        get() = isArabicTrackMetadata(languageCode, label)

    val isEnglishTrack: Boolean
        get() = isEnglishTrackMetadata(languageCode, label)

    val formatBadge: String
        get() {
            val combined = "${codecs.orEmpty()} ${mimeType.orEmpty()}".lowercase(Locale.US)
            return when {
                combined.contains("vtt") -> "VTT"
                combined.contains("subrip") || combined.contains("srt") -> "SRT"
                combined.contains("ssa") || combined.contains("ass") -> "ASS"
                combined.contains("ttml") || combined.contains("stpp") -> "TTML"
                combined.contains("cea-608") || combined.contains("cea608") -> "CC-608"
                combined.contains("cea-708") || combined.contains("cea708") -> "CC-708"
                combined.contains("dvbsubs") || combined.contains("dvb") -> "DVB"
                combined.contains("pgs") -> "PGS"
                combined.contains("vobsub") -> "VOBSUB"
                combined.contains("tx3g") -> "TX3G"
                combined.contains("wvtt") -> "VTT"
                else -> "SUB"
            }
        }
}

internal fun buildEmbeddedAudioTrackId(
    groupIndex: Int,
    trackIndex: Int,
    languageCode: String?,
    label: String?,
    codecs: String?,
    channelCount: Int
): String {
    val normLang = languageCode?.trim()?.lowercase(Locale.US).orEmpty()
    val normLabel = label?.trim()?.lowercase(Locale.US).orEmpty()
    val normCodecs = codecs?.trim()?.lowercase(Locale.US).orEmpty()
    val normCh = if (channelCount > 0) channelCount else 0
    return "aud_${groupIndex}_${trackIndex}_${normLang}_${normLabel}_${normCodecs}_${normCh}"
}

internal fun buildEmbeddedSubtitleTrackId(
    groupIndex: Int,
    trackIndex: Int,
    languageCode: String?,
    label: String?,
    codecs: String?,
    mimeType: String?
): String {
    val normLang = languageCode?.trim()?.lowercase(Locale.US).orEmpty()
    val normLabel = label?.trim()?.lowercase(Locale.US).orEmpty()
    val normFmt = codecs?.trim()?.takeIf { it.isNotBlank() }?.lowercase(Locale.US)
        ?: mimeType?.trim()?.lowercase(Locale.US).orEmpty()
    return "sub_${groupIndex}_${trackIndex}_${normLang}_${normLabel}_${normFmt}"
}

internal fun selectPreferredAutoAudioTrack(tracks: List<EmbeddedAudioTrack>): EmbeddedAudioTrack? {
    val supported = tracks.filter { it.isSupported }
    return supported.firstOrNull { it.isArabicTrack }
        ?: supported.firstOrNull { it.isEnglishTrack }
}

internal fun shouldAutoSwitchAudioTrack(
    currentActive: EmbeddedAudioTrack?,
    preferred: EmbeddedAudioTrack?
): Boolean {
    if (preferred == null) return false
    if (preferred.isSelected) return false
    return when {
        preferred.isArabicTrack -> currentActive?.isArabicTrack != true
        preferred.isEnglishTrack -> currentActive?.isArabicTrack != true && currentActive?.isEnglishTrack != true
        else -> false
    }
}

internal fun buildEmbeddedTracksSignature(
    audioTracks: List<EmbeddedAudioTrack>,
    subtitleTracks: List<EmbeddedSubtitleTrack>
): String {
    val audioPart = audioTracks.joinToString(",") {
        "${it.id}:${if (it.isSelected) 1 else 0}:${if (it.isSupported) 1 else 0}:${it.bitrateBps}"
    }
    val subPart = subtitleTracks.joinToString(",") {
        "${it.id}:${if (it.isSelected) 1 else 0}:${if (it.isSupported) 1 else 0}"
    }
    return "$audioPart|$subPart"
}

internal fun shouldReplaceEmbeddedTrackList(
    extractedCount: Int,
    existingCount: Int,
    isPlayerReady: Boolean
): Boolean {
    if (extractedCount > 0) return true
    if (existingCount == 0) return false
    return isPlayerReady
}

internal fun initialStreamStartDelayMs(
    hasRealRequestHeaders: Boolean,
    isDirectMediaUrl: Boolean,
    isMasterM3u8: Boolean
): Long {
    if (isDirectMediaUrl) return 0L
    if (!isMasterM3u8) return 600L
    if (!hasRealRequestHeaders) return 350L
    return 0L
}

internal fun resolveSubtitleOverlayText(
    subtitlesEnabled: Boolean,
    isExplicitOnlineTrack: Boolean,
    embeddedSubtitlesEnabled: Boolean,
    selectedEmbeddedSubtitleTrackId: String?,
    isLiveAiTrackSelected: Boolean,
    hasEmbeddedSubtitles: Boolean,
    embeddedDisplayText: String?,
    embeddedContainsArabic: Boolean,
    activeOnlineText: String?,
    aiSmartSubtitlesEnabled: Boolean,
    hasNoOnlineCues: Boolean,
    liveAiArabicText: String?,
    activeAudioIsArabic: Boolean = false,
    userManuallyEnabledSubs: Boolean = false
): String? {
    if (!subtitlesEnabled) return null
    if (activeAudioIsArabic && !userManuallyEnabledSubs) return null
    val cleanEmbedded = embeddedDisplayText?.takeIf { it.isNotBlank() }
    val cleanOnline = activeOnlineText?.takeIf { it.isNotBlank() }
    val cleanLiveAi = liveAiArabicText?.takeIf { it.isNotBlank() }
    return when {
        isExplicitOnlineTrack -> cleanOnline
        embeddedSubtitlesEnabled && selectedEmbeddedSubtitleTrackId != null -> cleanEmbedded
        isLiveAiTrackSelected -> cleanLiveAi
        hasEmbeddedSubtitles && cleanEmbedded != null && embeddedContainsArabic -> cleanEmbedded
        cleanOnline != null -> cleanOnline
        aiSmartSubtitlesEnabled && hasNoOnlineCues && cleanLiveAi != null -> cleanLiveAi
        else -> null
    }
}

private val ARABIC_LABEL_TOKEN_REGEX = Regex("(^|[^a-z0-9])(ar|ara|arb)([^a-z0-9]|$)")
private val ENGLISH_LABEL_TOKEN_REGEX = Regex("(^|[^a-z0-9])(en|eng)([^a-z0-9]|$)")

internal fun isArabicTrackMetadata(languageCode: String?, label: String?): Boolean {
    val lang = languageCode?.trim()?.lowercase(Locale.US).orEmpty()
    val lbl = label?.trim()?.lowercase(Locale.US).orEmpty()
    val langMatch = lang == "ar" || lang == "ara" || lang == "arb" ||
        lang == "arz" || lang == "ary" || lang == "apc" ||
        lang.startsWith("ar-") || lang.startsWith("ar_")
    val labelMatch = lbl.contains("arabic") || lbl.contains("العربية") ||
        lbl.contains("العربيه") || lbl.contains("عربي") || lbl.contains("عربى") ||
        ARABIC_LABEL_TOKEN_REGEX.containsMatchIn(lbl)
    return langMatch || labelMatch
}

internal fun isEnglishTrackMetadata(languageCode: String?, label: String?): Boolean {
    val lang = languageCode?.trim()?.lowercase(Locale.US).orEmpty()
    val lbl = label?.trim()?.lowercase(Locale.US).orEmpty()
    val langMatch = lang == "en" || lang == "eng" ||
        lang.startsWith("en-") || lang.startsWith("en_")
    val labelMatch = lbl.contains("english") || lbl.contains("انجليزي") ||
        lbl.contains("إنجليزي") || lbl.contains("انقليزي") ||
        ENGLISH_LABEL_TOKEN_REGEX.containsMatchIn(lbl)
    return langMatch || labelMatch
}

private fun formatTrackLanguageName(languageCode: String?, fallback: String): String {
    val raw = languageCode?.trim()?.lowercase(Locale.US).orEmpty()
    if (raw.isBlank() || raw == "und" || raw == "unknown") return fallback
    val mapped = when (raw.substringBefore('-').substringBefore('_')) {
        "ar", "ara" -> "العربية"
        "en", "eng" -> "English"
        "fr", "fra", "fre" -> "Français"
        "es", "spa" -> "Español"
        "de", "deu", "ger" -> "Deutsch"
        "it", "ita" -> "Italiano"
        "pt", "por" -> "Português"
        "tr", "tur" -> "Türkçe"
        "ru", "rus" -> "Русский"
        "ja", "jpn" -> "日本語"
        "ko", "kor" -> "한국어"
        "zh", "zho", "chi" -> "中文"
        "hi", "hin" -> "हिन्दी"
        "fa", "fas", "per" -> "فارسی"
        "ur", "urd" -> "اردو"
        "nl", "nld", "dut" -> "Nederlands"
        "pl", "pol" -> "Polski"
        "sv", "swe" -> "Svenska"
        "he", "heb" -> "עברית"
        "id", "ind" -> "Bahasa Indonesia"
        else -> null
    }
    if (mapped != null) return mapped
    return runCatching {
        val locale = Locale.forLanguageTag(raw.replace('_', '-'))
        val display = locale.getDisplayLanguage(Locale("ar")).trim()
        if (display.isNotBlank() && !display.equals(raw, ignoreCase = true)) {
            display
        } else {
            raw.uppercase(Locale.US)
        }
    }.getOrDefault(raw.uppercase(Locale.US))
}

@Composable
fun AudioSubtitlesModal(
    audioTracks: List<EmbeddedAudioTrack>,
    subtitleTracks: List<EmbeddedSubtitleTrack>,
    selectedAudioTrackId: String?,
    selectedSubtitleTrackId: String?,
    embeddedSubtitlesEnabled: Boolean,
    isUsingNativePlayer: Boolean,
    onSelectAudioTrack: (EmbeddedAudioTrack?) -> Unit,
    onSelectSubtitleTrack: (EmbeddedSubtitleTrack?) -> Unit,
    onOpenOnlineSubtitles: () -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Audio, 1 = Subtitles
    val audioTabFocusRequester = remember { FocusRequester() }
    val firstOptionFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { firstOptionFocusRequester.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(16.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = CinemaDark),
            border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CinemaGold.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Audiotrack,
                            contentDescription = null,
                            tint = CinemaGold,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "الصوت والترجمات المدمجة",
                            color = TextWhite,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "المسارات المتوفرة: ${audioTracks.size} صوت  •  ${subtitleTracks.size} ترجمة",
                            color = TextGray,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("audio_subs_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = TextGray
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CinemaSurface)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TabPillButton(
                        title = "الصوت المدمج (${audioTracks.size})",
                        icon = Icons.Default.GraphicEq,
                        selected = activeTab == 0,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(audioTabFocusRequester)
                            .testTag("audio_subs_tab_audio"),
                        onClick = { activeTab = 0 }
                    )
                    TabPillButton(
                        title = "الترجمات المدمجة (${subtitleTracks.size})",
                        icon = Icons.Default.Subtitles,
                        selected = activeTab == 1,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("audio_subs_tab_subs"),
                        onClick = { activeTab = 1 }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (!isUsingNativePlayer) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CinemaSurfaceVariant)
                            .border(1.dp, CinemaGold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "المسارات المدمجة تتوفر تلقائياً عند تشغيل البث عبر المشغل الأصلي. يمكنك أيضاً استخدام الترجمات أونلاين أو AI الذكية في الأسفل.",
                            color = TextGray,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                if (activeTab == 0) {
                    // Audio Tab
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 310.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            TrackOptionCard(
                                title = "اختيار تلقائي (Auto)",
                                subtitle = "اختيار أفضل مسار صوتي مناسب للجهاز تلقائياً",
                                badge = "AUTO",
                                badgeColor = CinemaCyan,
                                isSelected = selectedAudioTrackId == null,
                                isActiveNow = selectedAudioTrackId == null && isUsingNativePlayer,
                                isSupported = true,
                                modifier = Modifier
                                    .focusRequester(firstOptionFocusRequester)
                                    .testTag("audio_track_auto"),
                                onClick = {
                                    onSelectAudioTrack(null)
                                    onDismiss()
                                }
                            )
                        }

                        if (audioTracks.isEmpty()) {
                            item {
                                EmptyTracksNotice(
                                    icon = Icons.Default.Audiotrack,
                                    message = if (isUsingNativePlayer) {
                                        "لم يُكتشف سوى مسار الصوت الافتراضي للبث الحالي."
                                    } else {
                                        "لا توجد مسارات صوتية مدمجة مكتشفة حالياً."
                                    }
                                )
                            }
                        } else {
                            itemsIndexed(audioTracks, key = { _, track -> track.id }) { index, track ->
                                TrackOptionCard(
                                    title = track.displayTitle,
                                    subtitle = track.formattedDetails.ifBlank { "مسار صوتي مدمج" },
                                    badge = track.codecBadge,
                                    badgeColor = CinemaGold,
                                    isSelected = selectedAudioTrackId == track.id,
                                    isActiveNow = track.isSelected,
                                    isSupported = track.isSupported,
                                    modifier = Modifier.testTag("audio_track_$index"),
                                    onClick = {
                                        if (track.isSupported) {
                                            onSelectAudioTrack(track)
                                            onDismiss()
                                        }
                                    }
                                )
                            }
                        }
                    }
                } else {
                    // Subtitles Tab
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 270.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            TrackOptionCard(
                                title = "إيقاف الترجمة المدمجة",
                                subtitle = "عدم عرض أي ترجمة مدمجة داخل ملف الفيديو",
                                badge = "OFF",
                                badgeColor = CinemaRed,
                                icon = Icons.Default.SubtitlesOff,
                                isSelected = !embeddedSubtitlesEnabled || selectedSubtitleTrackId == null,
                                isActiveNow = !embeddedSubtitlesEnabled && isUsingNativePlayer,
                                isSupported = true,
                                modifier = Modifier.testTag("embedded_sub_off"),
                                onClick = {
                                    onSelectSubtitleTrack(null)
                                    onDismiss()
                                }
                            )
                        }

                        if (subtitleTracks.isEmpty()) {
                            item {
                                EmptyTracksNotice(
                                    icon = Icons.Default.Subtitles,
                                    message = if (isUsingNativePlayer) {
                                        "لا توجد ترجمات مدمجة داخل هذا البث. جرّب الترجمة أونلاين أو AI الذكية بالأسفل."
                                    } else {
                                        "لا توجد ترجمات مدمجة مكتشفة حالياً لهذا البث."
                                    }
                                )
                            }
                        } else {
                            itemsIndexed(subtitleTracks, key = { _, track -> track.id }) { index, track ->
                                val isChosen = embeddedSubtitlesEnabled && selectedSubtitleTrackId == track.id
                                TrackOptionCard(
                                    title = track.displayTitle,
                                    subtitle = if (track.languageCode.isNullOrBlank()) {
                                        "ترجمة مدمجة متزامنة مع البث"
                                    } else {
                                        "اللغة: ${track.languageCode.uppercase(Locale.US)}  •  مدمجة"
                                    },
                                    badge = track.formatBadge,
                                    badgeColor = CinemaCyan,
                                    isSelected = isChosen,
                                    isActiveNow = track.isSelected && embeddedSubtitlesEnabled,
                                    isSupported = track.isSupported,
                                    modifier = Modifier.testTag("embedded_sub_$index"),
                                    onClick = {
                                        if (track.isSupported) {
                                            onSelectSubtitleTrack(track)
                                            onDismiss()
                                        }
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Shortcut to existing online/AI SubtitlePickerModal
                    var isOnlineBtnFocused by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isOnlineBtnFocused) CinemaGold else CinemaCyan.copy(alpha = 0.16f)
                            )
                            .border(
                                width = if (isOnlineBtnFocused) 2.dp else 1.dp,
                                color = if (isOnlineBtnFocused) FocusBorderGlow else CinemaCyan.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .onFocusChanged { isOnlineBtnFocused = it.isFocused }
                            .clickable {
                                onDismiss()
                                onOpenOnlineSubtitles()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("btn_open_online_subs"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = if (isOnlineBtnFocused) CinemaBlack else CinemaCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "فتح الترجمة أونلاين / AI ذكية",
                            color = if (isOnlineBtnFocused) CinemaBlack else TextWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabPillButton(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(9.dp))
            .background(
                when {
                    isFocused -> CinemaGold
                    selected -> CinemaGold.copy(alpha = 0.22f)
                    else -> Color.Transparent
                }
            )
            .border(
                width = if (isFocused) 2.dp else if (selected) 1.dp else 0.dp,
                color = when {
                    isFocused -> FocusBorderGlow
                    selected -> CinemaGold.copy(alpha = 0.8f)
                    else -> Color.Transparent
                },
                shape = RoundedCornerShape(9.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = when {
                isFocused -> CinemaBlack
                selected -> CinemaGold
                else -> TextGray
            },
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            color = when {
                isFocused -> CinemaBlack
                selected -> TextWhite
                else -> TextGray
            },
            fontSize = 12.sp,
            fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TrackOptionCard(
    title: String,
    subtitle: String,
    badge: String,
    badgeColor: Color,
    isSelected: Boolean,
    isActiveNow: Boolean,
    isSupported: Boolean,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val alpha = if (isSupported) 1f else 0.5f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    isFocused -> CinemaGold.copy(alpha = 0.22f)
                    isSelected -> CinemaSurfaceVariant
                    else -> CinemaSurface
                }
            )
            .border(
                width = if (isFocused) 2.dp else if (isSelected || isActiveNow) 1.dp else 0.dp,
                color = when {
                    isFocused -> FocusBorderGlow
                    isSelected -> CinemaGold.copy(alpha = 0.85f)
                    isActiveNow -> CinemaCyan.copy(alpha = 0.65f)
                    else -> Color.Transparent
                },
                shape = RoundedCornerShape(12.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(enabled = isSupported, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = badgeColor.copy(alpha = alpha),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(badgeColor.copy(alpha = 0.16f))
                .border(1.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                .padding(horizontal = 7.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = badge,
                color = badgeColor.copy(alpha = alpha),
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextWhite.copy(alpha = alpha),
                fontSize = 13.sp,
                fontWeight = if (isSelected || isActiveNow) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = androidx.compose.ui.text.TextStyle(textDirection = TextDirection.Content)
            )
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isSupported) subtitle else "غير مدعوم على هذا الجهاز",
                    color = if (isSupported) TextGray else CinemaRed.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        if (isActiveNow || isSelected) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isActiveNow) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(CinemaCyan.copy(alpha = 0.18f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "نشط",
                            color = CinemaCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "مُفعّل",
                    tint = if (isSelected) CinemaGold else CinemaCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyTracksNotice(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CinemaSurface)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextGray.copy(alpha = 0.7f),
            modifier = Modifier.size(26.dp)
        )
        Text(
            text = message,
            color = TextGray,
            fontSize = 12.sp,
            lineHeight = 18.sp
        )
    }
}
