package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.LaunchedEffect
import com.example.data.extractor.StreamExtractor
import com.example.data.model.ExtractedStreamLink
import com.example.data.model.StreamServer
import com.example.ui.components.ServerPickerModal
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaDark
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExtractorScreen(
    onPlayCustomUrl: (url: String, title: String) -> Unit,
    onPlayTmdb: (tmdbId: Int, isTv: Boolean, season: Int, episode: Int, title: String, serverId: String?) -> Unit,
    favoriteServerId: String? = null,
    onSaveFavoriteServer: (StreamServer) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Server Link Extractor State
    var tmdbIdInput by remember { mutableStateOf("1515392") } // Default test movie ID (Bad Day)
    var isTvSelected by remember { mutableStateOf(false) }
    var seasonNum by remember { mutableIntStateOf(1) }
    var episodeNum by remember { mutableIntStateOf(1) }
    var contentTitle by remember { mutableStateOf("فيلم سينمائي") }
    var extractedLinks by remember { mutableStateOf<List<ExtractedStreamLink>>(emptyList()) }
    var showFavoriteServerPicker by remember { mutableStateOf(false) }
    var receiverUrlInput by remember { mutableStateOf("") }
    var sniffingUrl by remember { mutableStateOf<String?>(null) }
    var sniffedDirectLinks by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var sniffStatusByUrl by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val scrollState = rememberScrollState()
    val linksBringIntoViewRequester = remember { BringIntoViewRequester() }
    val preferredServer = remember(favoriteServerId) {
        StreamServer.resolvePreferredServer(favoriteServerId)
    }

    // Generate links (putting saved favorite server first) and optionally scroll directly to results
    fun triggerExtract(scrollToResults: Boolean = false) {
        val id = StreamExtractor.parseValidTmdbId(tmdbIdInput)
        extractedLinks = StreamExtractor.generateAllServerLinks(
            tmdbId = id,
            title = contentTitle,
            isTv = isTvSelected,
            season = seasonNum,
            episode = episodeNum,
            favoriteServerId = favoriteServerId
        )
        if (scrollToResults) {
            coroutineScope.launch {
                runCatching { linksBringIntoViewRequester.bringIntoView() }
            }
        }
    }

    LaunchedEffect(favoriteServerId) {
        triggerExtract(scrollToResults = false)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CinemaBlack)
            .padding(horizontal = 24.dp)
            .verticalScroll(scrollState)
            .testTag("extractor_screen")
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Title Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CinemaGold),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Dns,
                    contentDescription = null,
                    tint = CinemaBlack,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "إعداد السيرفرات وتشغيل الروابط",
                    color = TextWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "استخرج روابط جميع السيرفرات الـ ${StreamServer.ALL_SERVERS.size} أو شغّل أي رابط مباشر في المشغل المدمج",
                    color = TextGray,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // STREAM RECEIVER CARD
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CinemaDark)
                .border(1.dp, CinemaGold.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                .padding(18.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Sensors,
                        contentDescription = null,
                        tint = CinemaGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "مستقبل روابط البث (Stream Receiver)",
                        color = TextWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "ألصق أي رابط بث مباشر (.m3u8 أو .mp4 أو .mpd) أو رابط سيرفر خارجي لتشغيله مباشرة داخل المشغل المدمج:",
                    color = TextGray,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = receiverUrlInput,
                    onValueChange = { receiverUrlInput = it },
                    placeholder = { Text("https://... (.m3u8 / .mp4 / embed)", color = TextGray, fontSize = 12.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CinemaSurface,
                        unfocusedContainerColor = CinemaSurface,
                        focusedBorderColor = CinemaGold,
                        unfocusedBorderColor = CinemaSurfaceVariant,
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (receiverUrlInput.isNotBlank()) {
                                onPlayCustomUrl(receiverUrlInput.trim(), "بث فيديو مخصص")
                            } else {
                                Toast.makeText(context, "الرجاء إدخال أو لصق رابط أولاً", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("extractor_play_custom_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تشغيل في المشغل المدمج", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            receiverUrlInput = "https://vidly.pro/movie/1515392"
                            Toast.makeText(context, "تم إدراج رابط تجريبي", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextWhite)
                    ) {
                        Text("رابط تجريبي", fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // SERVERS EXTRACTOR (مستخرج روابط السيرفرات)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CinemaDark)
                .border(1.dp, CinemaGold.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                .padding(18.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Dns,
                        contentDescription = null,
                        tint = CinemaGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "إعداد السيرفرات وروابط البث (TMDB ID)",
                        color = TextWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "أدخل كود TMDB ID الخاص بالفيلم أو المسلسل لاستخراج روابط السيرفرات الـ ${StreamServer.ALL_SERVERS.size}، أو احفظ سيرفرك المفضل ليظهر أولاً دائماً:",
                    color = TextGray,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Saved Favorite Default Server Box inside Server Extractor
                var isFavPickerFocused by remember { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(CinemaSurface)
                        .border(
                            width = 1.dp,
                            color = CinemaGold.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = CinemaGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (favoriteServerId != null) {
                                "السيرفر المفضل المحفوظ: ${preferredServer.name}"
                            } else {
                                "السيرفر الافتراضي الحالي: ${preferredServer.name}"
                            },
                            color = TextWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "يظهر هذا السيرفر أولاً دائماً في قائمة روابط الأفلام والمسلسلات",
                            color = TextGray,
                            fontSize = 11.sp
                        )
                    }
                    Button(
                        onClick = { showFavoriteServerPicker = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isFavPickerFocused) CinemaRed else CinemaGold,
                            contentColor = if (isFavPickerFocused) Color.White else CinemaBlack
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .onFocusChanged { isFavPickerFocused = it.isFocused }
                            .border(
                                width = if (isFavPickerFocused) 2.dp else 0.dp,
                                color = if (isFavPickerFocused) FocusBorderGlow else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .testTag("btn_choose_favorite_server")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "حفظ سيرفر مفضل",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "حفظ سيرفر مفضل",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Inputs Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // TMDB ID Field
                    OutlinedTextField(
                        value = tmdbIdInput,
                        onValueChange = { tmdbIdInput = it },
                        label = { Text("TMDB ID", color = CinemaGold, fontSize = 11.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = CinemaSurface,
                            unfocusedContainerColor = CinemaSurface,
                            focusedBorderColor = CinemaGold,
                            unfocusedBorderColor = CinemaSurfaceVariant,
                            focusedTextColor = TextWhite,
                            unfocusedTextColor = TextWhite
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    )

                    // Type Toggle (Movie / TV)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(CinemaSurface)
                            .padding(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (!isTvSelected) CinemaRed else Color.Transparent)
                                .clickable { isTvSelected = false }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("فيلم", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isTvSelected) CinemaRed else Color.Transparent)
                                .clickable { isTvSelected = true }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("مسلسل", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // If TV: Season and Episode inputs
                if (isTvSelected) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = seasonNum.toString(),
                            onValueChange = { seasonNum = it.toIntOrNull() ?: 1 },
                            label = { Text("رقم الموسم", color = TextGray, fontSize = 11.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = CinemaSurface,
                                unfocusedContainerColor = CinemaSurface,
                                focusedTextColor = TextWhite
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = episodeNum.toString(),
                            onValueChange = { episodeNum = it.toIntOrNull() ?: 1 },
                            label = { Text("رقم الحلقة", color = TextGray, fontSize = 11.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = CinemaSurface,
                                unfocusedContainerColor = CinemaSurface,
                                focusedTextColor = TextWhite
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Extract Button
                var isExtractFocused by remember { mutableStateOf(false) }
                Button(
                    onClick = { triggerExtract(scrollToResults = true) },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaGold, contentColor = CinemaBlack),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isExtractFocused = it.isFocused }
                        .border(
                            width = if (isExtractFocused) 2.5.dp else 0.dp,
                            color = if (isExtractFocused) FocusBorderGlow else Color.Transparent,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .testTag("btn_extract_links")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("استخراج روابط السيرفرات الـ ${StreamServer.ALL_SERVERS.size} الآن", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }

                // Preset test IDs
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("أمثلة سريعة:", color = TextGray, fontSize = 11.sp)
                    listOf(
                        "1515392 (Bad Day)" to (1515392 to false),
                        "912649 (Venom 3)" to (912649 to false),
                        "94605 (Arcane TV)" to (94605 to true),
                        "1399 (Game of Thrones)" to (1399 to true)
                    ).forEach { (label, data) ->
                        var isPresetFocused by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(CinemaSurface)
                                .border(
                                    width = if (isPresetFocused) 2.dp else 0.dp,
                                    color = if (isPresetFocused) FocusBorderGlow else Color.Transparent,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .onFocusChanged { isPresetFocused = it.isFocused }
                                .clickable {
                                    tmdbIdInput = data.first.toString()
                                    isTvSelected = data.second
                                    contentTitle = label
                                    triggerExtract(scrollToResults = true)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(label.substringBefore(" ("), color = CinemaGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Extracted Links Results (always kept visible once generated)
        if (extractedLinks.isNotEmpty()) {
            Text(
                text = "قائمة الروابط المستخرجة (${extractedLinks.size} سيرفرات):",
                color = CinemaGold,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .bringIntoViewRequester(linksBringIntoViewRequester)
                    .testTag("extracted_links_header")
            )
            Spacer(modifier = Modifier.height(10.dp))

            extractedLinks.forEach { link ->
                val matchingServer = StreamServer.findById(link.serverId)
                val isSavedFavorite = favoriteServerId != null && favoriteServerId == link.serverId
                val sniffedDirect = sniffedDirectLinks[link.embedUrl]
                val sniffStatus = sniffStatusByUrl[link.embedUrl]
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CinemaDark)
                        .border(
                            width = if (isSavedFavorite) 1.5.dp else 1.dp,
                            color = if (isSavedFavorite) CinemaGold else CinemaSurfaceVariant,
                            RoundedCornerShape(10.dp)
                        )
                        .padding(12.dp)
                        .testTag("extractor_link_card_${link.serverId}")
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSavedFavorite) CinemaGold else CinemaRed),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isSavedFavorite) Icons.Default.Star else Icons.Default.Dns,
                                    contentDescription = null,
                                    tint = if (isSavedFavorite) CinemaBlack else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = link.serverName,
                                        color = TextWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    if (isSavedFavorite) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(CinemaGold.copy(alpha = 0.2f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "السيرفر المفضل ★",
                                                color = CinemaGold,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = link.embedUrl,
                                    color = TextWhite.copy(alpha = 0.85f),
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Play in Built-in Player Button
                            var isPlayFocused by remember { mutableStateOf(false) }
                            Button(
                                onClick = {
                                    onPlayTmdb(
                                        link.tmdbId,
                                        link.isTv,
                                        link.season,
                                        link.episode,
                                        link.title,
                                        link.serverId.ifBlank { null }
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .onFocusChanged { isPlayFocused = it.isFocused }
                                    .border(
                                        width = if (isPlayFocused) 2.dp else 0.dp,
                                        color = if (isPlayFocused) FocusBorderGlow else Color.Transparent,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                            ) {
                                Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("تشغيل", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            // Save Favorite Server Button
                            if (matchingServer != null) {
                                var isFavFocused by remember { mutableStateOf(false) }
                                OutlinedButton(
                                    onClick = {
                                        onSaveFavoriteServer(matchingServer)
                                        Toast.makeText(
                                            context,
                                            "تم حفظ ${matchingServer.name} كسيرفر مفضل — سيظهر أولاً دائماً",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    shape = RoundedCornerShape(6.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (isSavedFavorite) CinemaGold else Color.Transparent,
                                        contentColor = if (isSavedFavorite) CinemaBlack else CinemaGold
                                    ),
                                    modifier = Modifier
                                        .onFocusChanged { isFavFocused = it.isFocused }
                                        .border(
                                            width = if (isFavFocused) 2.dp else 1.dp,
                                            color = if (isFavFocused) FocusBorderGlow else CinemaGold.copy(alpha = 0.7f),
                                            shape = RoundedCornerShape(6.dp)
                                        )
                                        .testTag("btn_save_favorite_${matchingServer.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isSavedFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                        contentDescription = "حفظ كمفضل",
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isSavedFavorite) "مفضل ★" else "حفظ كمفضل",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Copy Link Button
                            var isCopyFocused by remember { mutableStateOf(false) }
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Extracted Link", link.embedUrl))
                                    Toast.makeText(context, "تم نسخ رابط ${link.serverName}", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(6.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextWhite),
                                modifier = Modifier
                                    .onFocusChanged { isCopyFocused = it.isFocused }
                                    .border(
                                        width = if (isCopyFocused) 2.dp else 1.dp,
                                        color = if (isCopyFocused) FocusBorderGlow else Color.White.copy(alpha = 0.3f),
                                        shape = RoundedCornerShape(6.dp)
                                    )
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "نسخ رابط ${link.serverName}", modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("نسخ", fontSize = 11.sp)
                            }

                            // Sniff stream button
                            var isSniffFocused by remember { mutableStateOf(false) }
                            OutlinedButton(
                                onClick = {
                                    sniffingUrl = link.embedUrl
                                    coroutineScope.launch {
                                        val sniffed = StreamExtractor.sniffDirectStream(link.embedUrl)
                                        sniffingUrl = null
                                        if (sniffed != null) {
                                            sniffedDirectLinks = sniffedDirectLinks + (link.embedUrl to sniffed)
                                            sniffStatusByUrl = sniffStatusByUrl - link.embedUrl
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Direct Stream Link", sniffed))
                                            Toast.makeText(context, "تم استخراج ونسخ رابط البث المباشر!", Toast.LENGTH_SHORT).show()
                                        } else {
                                            sniffStatusByUrl = sniffStatusByUrl + (link.embedUrl to "لم يُعثر على رابط مباشر — رابط السيرفر متاح أعلاه للنسخ أو التشغيل.")
                                            Toast.makeText(context, "لم يُعثر على رابط مباشر، يمكنك نسخ رابط السيرفر", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(6.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CinemaGold),
                                modifier = Modifier
                                    .onFocusChanged { isSniffFocused = it.isFocused }
                                    .border(
                                        width = if (isSniffFocused) 2.dp else 1.dp,
                                        color = if (isSniffFocused) FocusBorderGlow else CinemaGold.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .testTag("sniff_button_${link.serverId}")
                            ) {
                                if (sniffingUrl == link.embedUrl) {
                                    CircularProgressIndicator(color = CinemaGold, modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Text("فحص", fontSize = 11.sp)
                                }
                            }
                        }

                        if (!sniffedDirect.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CinemaSurface)
                                    .border(1.dp, CinemaGold.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                    .padding(10.dp)
                                    .testTag("direct_link_box_${link.serverId}")
                            ) {
                                Text(
                                    text = "رابط البث المباشر:",
                                    color = CinemaGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = sniffedDirect,
                                    color = TextWhite,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onPlayCustomUrl(sniffedDirect, link.title) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("تشغيل مباشر", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Direct Stream Link", sniffedDirect))
                                            Toast.makeText(context, "تم نسخ الرابط المباشر", Toast.LENGTH_SHORT).show()
                                        },
                                        shape = RoundedCornerShape(6.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CinemaGold)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "نسخ الرابط المباشر", modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("نسخ المباشر", fontSize = 11.sp)
                                    }
                                }
                            }
                        } else if (!sniffStatus.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = sniffStatus,
                                color = TextGray,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        if (showFavoriteServerPicker) {
            ServerPickerModal(
                selectedServer = preferredServer,
                servers = StreamServer.orderedWithFavorite(favoriteServerId),
                favoriteServerId = favoriteServerId,
                title = "اختر واحفظ السيرفر المفضل",
                onSelectServer = { server ->
                    onSaveFavoriteServer(server)
                    Toast.makeText(
                        context,
                        "تم حفظ ${server.name} كسيرفر مفضل — سيظهر أولاً دائماً",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onDismiss = { showFavoriteServerPicker = false }
            )
        }

        Spacer(modifier = Modifier.height(40.dp))
    }
}
