package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CategoryFilterOptions
import com.example.data.model.CategoryFilters
import com.example.data.model.MediaTypeFilter
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaDark
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.FocusBorderGlow
import com.example.ui.theme.TextGray
import com.example.ui.theme.TextWhite
import kotlinx.coroutines.delay

private enum class ActiveFilterDialog {
    MEDIA_TYPE,
    GENRE,
    YEAR,
    COUNTRY,
    LANGUAGE,
    NETWORK,
    SORT
}

private data class FilterOptionItem(
    val id: String,
    val label: String
)

@Composable
fun CategoryFilterBar(
    filters: CategoryFilters,
    isTv: Boolean,
    onFiltersChanged: (CategoryFilters) -> Unit,
    modifier: Modifier = Modifier,
    firstFilterFocusRequester: FocusRequester = remember { FocusRequester() },
    downFocusRequester: FocusRequester? = null
) {
    var openDialog by remember { mutableStateOf<ActiveFilterDialog?>(null) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(CinemaDark)
                .border(1.dp, CinemaSurfaceVariant, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .testTag("category_filter_bar")
        ) {
            LazyRow(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item(key = "label") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = null,
                            tint = CinemaGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "تصفية:",
                            color = TextGray,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                item(key = "media_type") {
                    val mediaTypeIcon = when (filters.mediaType) {
                        MediaTypeFilter.MOVIES, MediaTypeFilter.ANIME_MOVIES -> Icons.Default.Movie
                        MediaTypeFilter.TV_SHOWS, MediaTypeFilter.ANIME_TV -> Icons.Default.Tv
                        null -> Icons.Default.VideoLibrary
                    }
                    FilterSelectorChip(
                        icon = mediaTypeIcon,
                        title = "الأقسام",
                        selectedLabel = filters.mediaType?.label,
                        onClick = { openDialog = ActiveFilterDialog.MEDIA_TYPE },
                        testTag = "filter_media_type_button",
                        modifier = Modifier
                            .focusRequester(firstFilterFocusRequester)
                            .focusProperties {
                                if (downFocusRequester != null) down = downFocusRequester
                            }
                    )
                }

                item(key = "genre") {
                    FilterSelectorChip(
                        icon = Icons.Default.Category,
                        title = "الفئات",
                        selectedLabel = filters.genre?.label,
                        onClick = { openDialog = ActiveFilterDialog.GENRE },
                        testTag = "filter_genre_button",
                        modifier = Modifier.focusProperties {
                            if (downFocusRequester != null) down = downFocusRequester
                        }
                    )
                }

                item(key = "year") {
                    FilterSelectorChip(
                        icon = Icons.Default.CalendarMonth,
                        title = "السنة",
                        selectedLabel = filters.year?.label,
                        onClick = { openDialog = ActiveFilterDialog.YEAR },
                        testTag = "filter_year_button",
                        modifier = Modifier.focusProperties {
                            if (downFocusRequester != null) down = downFocusRequester
                        }
                    )
                }

                item(key = "country") {
                    FilterSelectorChip(
                        icon = Icons.Default.Public,
                        title = "البلاد",
                        selectedLabel = filters.country?.label,
                        onClick = { openDialog = ActiveFilterDialog.COUNTRY },
                        testTag = "filter_country_button",
                        modifier = Modifier.focusProperties {
                            if (downFocusRequester != null) down = downFocusRequester
                        }
                    )
                }

                item(key = "language") {
                    FilterSelectorChip(
                        icon = Icons.Default.Translate,
                        title = "اللغة",
                        selectedLabel = filters.language?.label,
                        onClick = { openDialog = ActiveFilterDialog.LANGUAGE },
                        testTag = "filter_language_button",
                        modifier = Modifier.focusProperties {
                            if (downFocusRequester != null) down = downFocusRequester
                        }
                    )
                }

                item(key = "network") {
                    FilterSelectorChip(
                        icon = Icons.Default.LiveTv,
                        title = "الشبكات",
                        selectedLabel = filters.network?.label,
                        onClick = { openDialog = ActiveFilterDialog.NETWORK },
                        testTag = "filter_network_button",
                        modifier = Modifier.focusProperties {
                            if (downFocusRequester != null) down = downFocusRequester
                        }
                    )
                }

                item(key = "sort") {
                    FilterSelectorChip(
                        icon = Icons.AutoMirrored.Filled.Sort,
                        title = "الترتيب",
                        selectedLabel = filters.sort?.labelFor(isTv),
                        onClick = { openDialog = ActiveFilterDialog.SORT },
                        testTag = "filter_sort_button",
                        modifier = Modifier.focusProperties {
                            if (downFocusRequester != null) down = downFocusRequester
                        }
                    )
                }

                if (filters.hasAnyFilter) {
                    item(key = "clear") {
                        ClearFiltersChip(
                            onClick = { onFiltersChanged(CategoryFilters()) },
                            modifier = Modifier.focusProperties {
                                if (downFocusRequester != null) down = downFocusRequester
                            }
                        )
                    }
                }
            }
        }
    }

    when (openDialog) {
        ActiveFilterDialog.MEDIA_TYPE -> {
            val options = remember {
                CategoryFilterOptions.mediaTypes.map { FilterOptionItem(it.id, it.label) }
            }
            FilterPickerDialog(
                title = "الأقسام",
                icon = Icons.Default.VideoLibrary,
                options = options,
                selectedId = filters.mediaType?.id,
                onSelect = { selectedId ->
                    val mediaType = CategoryFilterOptions.mediaTypes.firstOrNull { it.id == selectedId }
                    val isMovieType = mediaType == MediaTypeFilter.MOVIES || mediaType == MediaTypeFilter.ANIME_MOVIES
                    val keptNetwork = if (isMovieType &&
                        filters.network?.watchProviderId.isNullOrBlank()
                    ) {
                        null
                    } else {
                        filters.network
                    }
                    onFiltersChanged(filters.copy(mediaType = mediaType, network = keptNetwork))
                    openDialog = null
                },
                onDismiss = { openDialog = null },
                dialogTestTag = "media_type_filter_dialog"
            )
        }

        ActiveFilterDialog.GENRE -> {
            val options = remember {
                CategoryFilterOptions.genres.map { FilterOptionItem(it.movieGenreId.toString(), it.label) }
            }
            FilterPickerDialog(
                title = "اختر الفئة",
                icon = Icons.Default.Category,
                options = options,
                selectedId = filters.genre?.movieGenreId?.toString(),
                onSelect = { selectedId ->
                    val genre = CategoryFilterOptions.genres.firstOrNull { it.movieGenreId.toString() == selectedId }
                    onFiltersChanged(filters.copy(genre = genre))
                    openDialog = null
                },
                onDismiss = { openDialog = null },
                dialogTestTag = "genre_filter_dialog"
            )
        }

        ActiveFilterDialog.YEAR -> {
            val options = remember {
                CategoryFilterOptions.years.map { FilterOptionItem(it.id, it.label) }
            }
            FilterPickerDialog(
                title = "اختر السنة",
                icon = Icons.Default.CalendarMonth,
                options = options,
                selectedId = filters.year?.id,
                onSelect = { selectedId ->
                    val year = CategoryFilterOptions.years.firstOrNull { it.id == selectedId }
                    onFiltersChanged(filters.copy(year = year))
                    openDialog = null
                },
                onDismiss = { openDialog = null },
                dialogTestTag = "year_filter_dialog"
            )
        }

        ActiveFilterDialog.COUNTRY -> {
            val options = remember {
                CategoryFilterOptions.countries.map { FilterOptionItem(it.code, it.label) }
            }
            FilterPickerDialog(
                title = "اختر البلد",
                icon = Icons.Default.Public,
                options = options,
                selectedId = filters.country?.code,
                onSelect = { selectedId ->
                    val country = CategoryFilterOptions.countries.firstOrNull { it.code == selectedId }
                    onFiltersChanged(filters.copy(country = country))
                    openDialog = null
                },
                onDismiss = { openDialog = null },
                dialogTestTag = "country_filter_dialog"
            )
        }

        ActiveFilterDialog.LANGUAGE -> {
            val options = remember {
                CategoryFilterOptions.languages.map { FilterOptionItem(it.code, it.label) }
            }
            FilterPickerDialog(
                title = "اختر اللغة",
                icon = Icons.Default.Translate,
                options = options,
                selectedId = filters.language?.code,
                onSelect = { selectedId ->
                    val language = CategoryFilterOptions.languages.firstOrNull { it.code == selectedId }
                    onFiltersChanged(filters.copy(language = language))
                    openDialog = null
                },
                onDismiss = { openDialog = null },
                dialogTestTag = "language_filter_dialog"
            )
        }

        ActiveFilterDialog.NETWORK -> {
            val networkList = remember(isTv) { CategoryFilterOptions.networksFor(isTv) }
            val options = remember(networkList) {
                networkList.map { FilterOptionItem(it.id, it.label) }
            }
            FilterPickerDialog(
                title = "اختر الشبكة",
                icon = Icons.Default.LiveTv,
                options = options,
                selectedId = filters.network?.id,
                onSelect = { selectedId ->
                    val network = networkList.firstOrNull { it.id == selectedId }
                    onFiltersChanged(filters.copy(network = network))
                    openDialog = null
                },
                onDismiss = { openDialog = null },
                dialogTestTag = "network_filter_dialog"
            )
        }

        ActiveFilterDialog.SORT -> {
            val options = remember(isTv) {
                CategoryFilterOptions.sortOptions.map { FilterOptionItem(it.id.name, it.labelFor(isTv)) }
            }
            FilterPickerDialog(
                title = "الترتيب على حسب",
                icon = Icons.AutoMirrored.Filled.Sort,
                options = options,
                selectedId = filters.sort?.id?.name,
                onSelect = { selectedId ->
                    val sort = CategoryFilterOptions.sortOptions.firstOrNull { it.id.name == selectedId }
                    onFiltersChanged(filters.copy(sort = sort))
                    openDialog = null
                },
                onDismiss = { openDialog = null },
                dialogTestTag = "sort_filter_dialog"
            )
        }

        null -> Unit
    }
}

@Composable
private fun FilterSelectorChip(
    icon: ImageVector,
    title: String,
    selectedLabel: String?,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val isActive = selectedLabel != null

    val bgColor = when {
        isFocused -> CinemaGold
        isActive -> CinemaGold.copy(alpha = 0.18f)
        else -> CinemaSurface
    }
    val borderColor = when {
        isFocused -> FocusBorderGlow
        isActive -> CinemaGold
        else -> CinemaSurfaceVariant
    }
    val contentColor = when {
        isFocused -> CinemaBlack
        isActive -> CinemaGold
        else -> TextWhite
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(
                width = if (isFocused || isActive) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(10.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (selectedLabel != null) "$title: $selectedLabel" else title,
            color = contentColor,
            fontSize = 13.sp,
            fontWeight = if (isActive || isFocused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun ClearFiltersChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isFocused) CinemaRed else CinemaRed.copy(alpha = 0.2f))
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) FocusBorderGlow else CinemaRed.copy(alpha = 0.7f),
                shape = RoundedCornerShape(10.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("filter_clear_all_button")
    ) {
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "مسح الكل",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun FilterPickerDialog(
    title: String,
    icon: ImageVector,
    options: List<FilterOptionItem>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
    dialogTestTag: String
) {
    val allOptionFocusRequester = remember { FocusRequester() }
    var allReceivedFocus by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withFrameNanos {}
        withFrameNanos {}
        runCatching { allOptionFocusRequester.requestFocus() }
        delay(80)
        if (!allReceivedFocus) {
            runCatching { allOptionFocusRequester.requestFocus() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CinemaDark),
                border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .padding(16.dp)
                    .testTag(dialogTestTag)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    // Dialog Header
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = CinemaGold,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = title,
                            color = TextWhite,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("filter_dialog_close")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "إغلاق",
                                tint = TextGray
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Options Grid including "الكل" as the first tile
                    val allItems = remember(options) {
                        listOf(FilterOptionItem(id = "", label = "الكل")) + options
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 128.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                    ) {
                        items(allItems, key = { it.id.ifEmpty { "all_option" } }) { option ->
                            val isAllOption = option.id.isEmpty()
                            val isSelected = if (isAllOption) {
                                selectedId == null
                            } else {
                                option.id == selectedId
                            }
                            FilterOptionTile(
                                label = option.label,
                                isSelected = isSelected,
                                onClick = { onSelect(option.id.ifEmpty { null }) },
                                testTag = "filter_option_${option.id.ifEmpty { "all" }}",
                                modifier = if (isAllOption) {
                                    Modifier.focusRequester(allOptionFocusRequester)
                                } else {
                                    Modifier
                                },
                                onFocusGained = if (isAllOption) {
                                    { allReceivedFocus = true }
                                } else {
                                    {}
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterOptionTile(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    onFocusGained: () -> Unit = {}
) {
    var isFocused by remember { mutableStateOf(false) }

    val bgColor = when {
        isFocused -> CinemaGold
        isSelected -> CinemaGold.copy(alpha = 0.2f)
        else -> CinemaSurface
    }
    val borderColor = when {
        isFocused -> FocusBorderGlow
        isSelected -> CinemaGold
        else -> CinemaSurfaceVariant
    }
    val textColor = when {
        isFocused -> CinemaBlack
        isSelected -> CinemaGold
        else -> TextWhite
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(
                width = if (isFocused || isSelected) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(10.dp)
            )
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocusGained()
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = label,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
