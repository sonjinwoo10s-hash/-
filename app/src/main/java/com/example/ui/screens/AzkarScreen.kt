package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PostPrayerMode
import com.example.data.model.TasbihState
import com.example.data.model.ZikrItem
import com.example.data.repository.OfflineAdhkarRepository
import com.example.ui.components.ArabicEmptyStateCard
import com.example.ui.components.ArabicSkeletonList
import com.example.ui.components.performKeyTapHaptic
import com.example.ui.theme.LocalIslamicColors
import com.example.ui.viewmodel.AzkarUiState

@Composable
fun AzkarScreen(
    state: AzkarUiState,
    tasbihState: TasbihState,
    favoriteAzkarIds: Set<String>,
    azkarFontSizeSp: Float,
    onSelectSubTab: (Int) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectPostPrayerMode: (PostPrayerMode?) -> Unit,
    onSearchChange: (String) -> Unit,
    onFavoritesSearchChange: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onDecrementZikr: (String) -> Unit,
    onResetSingleZikr: (String) -> Unit,
    onResetCategory: () -> Unit,
    onResetFavorites: () -> Unit,
    onIncrementTasbih: () -> Unit,
    onSetTasbihPhrase: (String) -> Unit,
    onSetTasbihTarget: (Int) -> Unit,
    onResetTasbihCurrent: () -> Unit,
    onResetTasbihLifetime: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val islamic = LocalIslamicColors.current

    val allItems = remember(state.categories) {
        state.categories.values.flatten()
    }
    val favoriteItems = remember(allItems, favoriteAzkarIds) {
        allItems.filter { it.id in favoriteAzkarIds }
    }

    // Smooth back handling within Hisn Al-Muslim search & sub-tabs
    if (state.subTabIndex == 0 && state.searchQuery.isNotBlank()) {
        BackHandler { onSearchChange("") }
    } else if (state.subTabIndex == 1 && state.favoritesSearchQuery.isNotBlank()) {
        BackHandler { onFavoritesSearchChange("") }
    } else if (state.subTabIndex != 0) {
        BackHandler { onSelectSubTab(0) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("azkar_screen")
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Distinctive Hisn Al-Muslim Emerald & Gold Banner
        HisnAlMuslimHeroBanner(
            totalCount = allItems.size,
            favoritesCount = favoriteItems.size,
            onOpenFavorites = { onSelectSubTab(1) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 3-Segment Sub-Tab Switcher: Hisn Al-Muslim | Favorites | Electronic Tasbih
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, islamic.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                SubTabButton(
                    label = stringResource(R.string.hisn_al_muslim_title),
                    selected = state.subTabIndex == 0,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("subtab_azkar"),
                    onClick = { onSelectSubTab(0) }
                )
                SubTabButton(
                    label = stringResource(R.string.hisn_favorites_tab),
                    badgeCount = favoriteItems.size,
                    selected = state.subTabIndex == 1,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("subtab_favorites"),
                    onClick = { onSelectSubTab(1) }
                )
                SubTabButton(
                    label = stringResource(R.string.hisn_tasbih_tab),
                    selected = state.subTabIndex == 2,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("subtab_tasbih"),
                    onClick = { onSelectSubTab(2) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (state.subTabIndex) {
            0 -> HisnAlMuslimSubView(
                state = state,
                allItems = allItems,
                favoriteAzkarIds = favoriteAzkarIds,
                fontSizeSp = azkarFontSizeSp,
                onSelectCategory = onSelectCategory,
                onSelectPostPrayerMode = onSelectPostPrayerMode,
                onSearchChange = onSearchChange,
                onToggleFavorite = onToggleFavorite,
                onFontSizeChange = onFontSizeChange,
                onDecrementZikr = onDecrementZikr,
                onResetSingleZikr = onResetSingleZikr,
                onResetCategory = onResetCategory,
                onShowToast = onShowToast
            )

            1 -> FavoriteAzkarSubView(
                state = state,
                favoriteItems = favoriteItems,
                fontSizeSp = azkarFontSizeSp,
                onSearchChange = onFavoritesSearchChange,
                onToggleFavorite = onToggleFavorite,
                onFontSizeChange = onFontSizeChange,
                onDecrementZikr = onDecrementZikr,
                onResetSingleZikr = onResetSingleZikr,
                onResetFavorites = onResetFavorites,
                onOpenCategory = { cat ->
                    onSelectCategory(cat)
                },
                onBrowseAll = { onSelectSubTab(0) },
                onShowToast = onShowToast
            )

            else -> ElectronicTasbihSubView(
                tasbihState = tasbihState,
                onIncrement = onIncrementTasbih,
                onSetPhrase = onSetTasbihPhrase,
                onSetTarget = onSetTasbihTarget,
                onResetCurrent = onResetTasbihCurrent,
                onResetLifetime = onResetTasbihLifetime
            )
        }
    }
}

@Composable
private fun SubTabButton(
    label: String,
    selected: Boolean,
    badgeCount: Int = 0,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val islamic = LocalIslamicColors.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "subtab_bg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) Color.White else islamic.textMuted,
        label = "subtab_text"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) Color.White.copy(alpha = 0.22f) else islamic.goldSoft
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (selected) Color.White else islamic.goldText
                    )
                }
            }
        }
    }
}

@Composable
private fun HisnAlMuslimSubView(
    state: AzkarUiState,
    allItems: List<ZikrItem>,
    favoriteAzkarIds: Set<String>,
    fontSizeSp: Float,
    onSelectCategory: (String) -> Unit,
    onSelectPostPrayerMode: (PostPrayerMode?) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onDecrementZikr: (String) -> Unit,
    onResetSingleZikr: (String) -> Unit,
    onResetCategory: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val islamic = LocalIslamicColors.current
    val context = LocalContext.current
    val view = LocalView.current

    val categories = state.categoryNames.ifEmpty { state.categories.keys.toList() }
    val queryTokens = remember(state.searchQuery) {
        OfflineAdhkarRepository.tokenizeQuery(state.searchQuery)
    }
    val isSearching = queryTokens.isNotEmpty()
    val isPostPrayerCategory = state.selectedCategory == OfflineAdhkarRepository.POST_PRAYER_CATEGORY_NAME

    val displayedItems = remember(
        state.categories,
        state.selectedCategory,
        state.activePostPrayerMode,
        allItems,
        queryTokens
    ) {
        if (queryTokens.isNotEmpty()) {
            allItems
                .filter { OfflineAdhkarRepository.matchesQuery(it, queryTokens) }
                .map { item ->
                    val eff = item.effectiveCountForMode(state.activePostPrayerMode)
                    if (eff == item.requiredCount) item else item.copy(requiredCount = eff)
                }
        } else {
            val rawItems = state.categories[state.selectedCategory].orEmpty()
            if (isPostPrayerCategory) {
                OfflineAdhkarRepository.resolvePostPrayerItems(rawItems, state.activePostPrayerMode)
            } else {
                rawItems
            }
        }
    }

    val completedCount = displayedItems.count { (state.remainingCounts[it.id] ?: it.requiredCount) == 0 }
    val completionFraction = if (displayedItems.isEmpty()) 0f else completedCount.toFloat() / displayedItems.size.toFloat()
    val animatedFraction by animateFloatAsState(targetValue = completionFraction, label = "hisn_progress")

    if (state.isLoading && allItems.isEmpty()) {
        ArabicSkeletonList(itemCount = 4)
        return
    }

    // Instant Diacritic-Insensitive Search Bar across all Hisn Al-Muslim chapters
    HisnSearchBar(
        query = state.searchQuery,
        placeholder = stringResource(R.string.hisn_search_hint),
        testTagName = "hisn_search_input",
        onQueryChange = onSearchChange
    )

    Spacer(modifier = Modifier.height(8.dp))

    // Category Chips (hidden while actively searching so results fill the viewport)
    if (!isSearching) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hisn_category_row")
        ) {
            items(categories, key = { it }) { cat ->
                val rawCatItems = state.categories[cat].orEmpty()
                val count = if (cat == OfflineAdhkarRepository.POST_PRAYER_CATEGORY_NAME) {
                    OfflineAdhkarRepository.resolvePostPrayerItems(rawCatItems, state.activePostPrayerMode).size
                } else {
                    rawCatItems.size
                }
                val selected = cat == state.selectedCategory
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCategory(cat) },
                    leadingIcon = {
                        Icon(
                            imageVector = hisnCategoryIcon(cat),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (count > 0) "$cat ($count)" else cat,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color(0xFFF6DF99)
                    ),
                    modifier = Modifier.testTag("hisn_cat_$cat")
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        // Auto-detected Post-Prayer mode banner with manual toggle (الفجر / المغرب / باقي الصلوات)
        if (isPostPrayerCategory) {
            PostPrayerModeBanner(
                activeMode = state.activePostPrayerMode,
                isAutoMode = state.isPostPrayerModeAuto,
                onSelectMode = onSelectPostPrayerMode
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    // Progress / Search Result Bar + Font Stepper + Reset
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = islamic.emeraldSoft
        ) {
            Text(
                text = if (isSearching) {
                    "نتائج البحث: ${displayedItems.size} ذكراً"
                } else {
                    "$completedCount / ${displayedItems.size} مكتمل"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HisnFontSizeStepper(
                fontSizeSp = fontSizeSp,
                onFontSizeChange = onFontSizeChange
            )
            if (!isSearching) {
                MiniActionPill(
                    icon = Icons.Default.Refresh,
                    label = "تصفير",
                    onClick = onResetCategory
                )
            }
        }
    }

    if (!isSearching && displayedItems.isNotEmpty()) {
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { animatedFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(50)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = islamic.emeraldSoft
        )
    }

    Spacer(modifier = Modifier.height(10.dp))

    if (displayedItems.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ArabicEmptyStateCard(
                title = "لا توجد أذكار مطابقة لبحثك",
                subtitle = "جرّب البحث بكلمة أخرى مثل: الصباح، الاستغفار، السفر، الصلاة، النوم أو الكرب.",
                icon = Icons.Default.SearchOff
            )
            if (isSearching) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onSearchChange("") },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    )
                ) {
                    Text("مسح البحث وعرض جميع الأبواب", fontWeight = FontWeight.Bold)
                }
            }
        }
    } else {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 22.dp),
            modifier = Modifier.testTag("hisn_zikr_list")
        ) {
            items(displayedItems, key = { it.id }) { zikr ->
                val remaining = state.remainingCounts[zikr.id] ?: zikr.requiredCount
                val isFavorite = zikr.id in favoriteAzkarIds
                HisnZikrInteractiveCard(
                    zikr = zikr,
                    remaining = remaining,
                    isFavorite = isFavorite,
                    fontSizeSp = fontSizeSp,
                    showCategoryBadge = isSearching,
                    onTap = {
                        if (remaining > 0) {
                            performKeyTapHaptic(view)
                            onDecrementZikr(zikr.id)
                        }
                    },
                    onToggleFavorite = {
                        performKeyTapHaptic(view)
                        onToggleFavorite(zikr.id)
                    },
                    onResetSingle = {
                        performKeyTapHaptic(view)
                        onResetSingleZikr(zikr.id)
                    },
                    onCopy = {
                        val copyPayload = buildZikrSharePayload(zikr)
                        copyTextToClipboard(context, copyPayload)
                        onShowToast("تم نسخ الذكر")
                    },
                    onShare = {
                        sharePlainText(context, buildZikrSharePayload(zikr))
                    },
                    onCategoryClick = if (isSearching) {
                        { cat ->
                            onSearchChange("")
                            onSelectCategory(cat)
                        }
                    } else null
                )
            }
        }
    }
}

@Composable
private fun FavoriteAzkarSubView(
    state: AzkarUiState,
    favoriteItems: List<ZikrItem>,
    fontSizeSp: Float,
    onSearchChange: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onDecrementZikr: (String) -> Unit,
    onResetSingleZikr: (String) -> Unit,
    onResetFavorites: () -> Unit,
    onOpenCategory: (String) -> Unit,
    onBrowseAll: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val islamic = LocalIslamicColors.current
    val context = LocalContext.current
    val view = LocalView.current

    if (state.isLoading && state.categories.isEmpty()) {
        ArabicSkeletonList(itemCount = 3)
        return
    }

    if (favoriteItems.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ArabicEmptyStateCard(
                title = "لا توجد أذكار في المفضلة بعد",
                subtitle = "اضغط على أيقونة الحفظ في أي ذكر من حصن المسلم لإضافته هنا للوصول السريع اليومي.",
                icon = Icons.Default.BookmarkBorder
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onBrowseAll,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("hisn_favorites_browse_button")
            ) {
                Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("تصفح أذكار حصن المسلم", fontWeight = FontWeight.Bold)
            }
        }
        return
    }

    val queryTokens = remember(state.favoritesSearchQuery) {
        OfflineAdhkarRepository.tokenizeQuery(state.favoritesSearchQuery)
    }
    val filteredFavorites = remember(favoriteItems, queryTokens, state.activePostPrayerMode) {
        val base = if (queryTokens.isEmpty()) favoriteItems
        else favoriteItems.filter { OfflineAdhkarRepository.matchesQuery(it, queryTokens) }
        base.map { item ->
            val eff = item.effectiveCountForMode(state.activePostPrayerMode)
            if (eff == item.requiredCount) item else item.copy(requiredCount = eff)
        }
    }
    val completedCount = filteredFavorites.count { (state.remainingCounts[it.id] ?: it.requiredCount) == 0 }

    HisnSearchBar(
        query = state.favoritesSearchQuery,
        placeholder = stringResource(R.string.hisn_favorites_search_hint),
        testTagName = "hisn_favorites_search_input",
        onQueryChange = onSearchChange
    )

    Spacer(modifier = Modifier.height(8.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = islamic.goldSoft
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Bookmark,
                    contentDescription = null,
                    tint = islamic.goldText,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "$completedCount / ${filteredFavorites.size} مكتمل",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = islamic.goldText
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HisnFontSizeStepper(
                fontSizeSp = fontSizeSp,
                onFontSizeChange = onFontSizeChange
            )
            MiniActionPill(
                icon = Icons.Default.Refresh,
                label = "تصفير",
                onClick = onResetFavorites
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    if (filteredFavorites.isEmpty()) {
        ArabicEmptyStateCard(
            title = "لا توجد نتائج في المفضلة",
            subtitle = "جرّب البحث بكلمة أخرى أو امسح مربع البحث لعرض جميع الأذكار المحفوظة.",
            icon = Icons.Default.SearchOff
        )
    } else {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 22.dp),
            modifier = Modifier.testTag("hisn_favorites_list")
        ) {
            items(filteredFavorites, key = { it.id }) { zikr ->
                val remaining = state.remainingCounts[zikr.id] ?: zikr.requiredCount
                HisnZikrInteractiveCard(
                    zikr = zikr,
                    remaining = remaining,
                    isFavorite = true,
                    fontSizeSp = fontSizeSp,
                    showCategoryBadge = true,
                    onTap = {
                        if (remaining > 0) {
                            performKeyTapHaptic(view)
                            onDecrementZikr(zikr.id)
                        }
                    },
                    onToggleFavorite = {
                        performKeyTapHaptic(view)
                        onToggleFavorite(zikr.id)
                    },
                    onResetSingle = {
                        performKeyTapHaptic(view)
                        onResetSingleZikr(zikr.id)
                    },
                    onCopy = {
                        copyTextToClipboard(context, buildZikrSharePayload(zikr))
                        onShowToast("تم نسخ الذكر")
                    },
                    onShare = {
                        sharePlainText(context, buildZikrSharePayload(zikr))
                    },
                    onCategoryClick = { cat -> onOpenCategory(cat) }
                )
            }
        }
    }
}

private fun buildZikrSharePayload(zikr: ZikrItem): String = buildString {
    if (zikr.title.isNotBlank()) {
        append(zikr.title)
        append("\n")
    }
    append(zikr.text)
    if (zikr.virtue.isNotBlank()) {
        append("\n\n")
        append(zikr.virtue)
    }
    if (zikr.categoryName.isNotBlank()) {
        append("\n(${zikr.categoryName})")
    }
    append("\n— من حصن المسلم في تطبيق درب المسلم")
}
