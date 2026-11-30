package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material3.Icon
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
import com.example.data.model.HisnCategory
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
    favoriteCategoryKeys: Set<String>,
    azkarFontSizeSp: Float,
    onSelectSubTab: (Int) -> Unit,
    onOpenCategory: (String) -> Unit,
    onCloseCategory: () -> Unit,
    onToggleFavoriteCategory: (String) -> Unit,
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

    // Dedicated Interactive Dhikr Reader Screen when a category is opened
    val openCategory = state.openCategory
    if (state.subTabIndex == 0 && openCategory != null) {
        HisnDhikrReaderScreen(
            category = openCategory,
            remainingCounts = state.remainingCounts,
            favoriteAzkarIds = favoriteAzkarIds,
            isCategoryBookmarked = openCategory.key in favoriteCategoryKeys,
            fontSizeSp = azkarFontSizeSp,
            activePostPrayerMode = state.activePostPrayerMode,
            isPostPrayerModeAuto = state.isPostPrayerModeAuto,
            onBack = onCloseCategory,
            onToggleCategoryBookmark = { onToggleFavoriteCategory(openCategory.key) },
            onSelectPostPrayerMode = onSelectPostPrayerMode,
            onFontSizeChange = onFontSizeChange,
            onDecrementZikr = onDecrementZikr,
            onResetSingleZikr = onResetSingleZikr,
            onResetCategory = onResetCategory,
            onToggleFavoriteZikr = onToggleFavorite,
            onShowToast = onShowToast
        )
        return
    }

    val allItems = remember(state.hisnCategories) {
        state.hisnCategories.flatMap { it.items }
    }
    val favoriteItems = remember(allItems, favoriteAzkarIds) {
        allItems.filter { it.id in favoriteAzkarIds }
    }
    val favoriteCategories = remember(state.hisnCategories, favoriteCategoryKeys) {
        state.hisnCategories.filter { it.key in favoriteCategoryKeys }
    }
    val totalFavoritesBadge = favoriteItems.size + favoriteCategories.size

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

        HisnAlMuslimHeroBanner(
            categoriesCount = state.hisnCategories.size,
            totalCount = allItems.size,
            favoritesCount = totalFavoritesBadge,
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
                    badgeCount = totalFavoritesBadge,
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
            0 -> CategorizedAdhkarHomeSubView(
                state = state,
                allItems = allItems,
                favoriteAzkarIds = favoriteAzkarIds,
                favoriteCategoryKeys = favoriteCategoryKeys,
                favoritesCount = totalFavoritesBadge,
                fontSizeSp = azkarFontSizeSp,
                onOpenCategory = onOpenCategory,
                onOpenFavorites = { onSelectSubTab(1) },
                onToggleFavoriteCategory = onToggleFavoriteCategory,
                onSearchChange = onSearchChange,
                onToggleFavoriteZikr = onToggleFavorite,
                onDecrementZikr = onDecrementZikr,
                onResetSingleZikr = onResetSingleZikr,
                onShowToast = onShowToast
            )

            1 -> FavoriteAzkarSubView(
                state = state,
                favoriteCategories = favoriteCategories,
                favoriteItems = favoriteItems,
                fontSizeSp = azkarFontSizeSp,
                onSearchChange = onFavoritesSearchChange,
                onToggleFavorite = onToggleFavorite,
                onToggleFavoriteCategory = onToggleFavoriteCategory,
                onFontSizeChange = onFontSizeChange,
                onDecrementZikr = onDecrementZikr,
                onResetSingleZikr = onResetSingleZikr,
                onResetFavorites = onResetFavorites,
                onOpenCategory = onOpenCategory,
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
private fun CategorizedAdhkarHomeSubView(
    state: AzkarUiState,
    allItems: List<ZikrItem>,
    favoriteAzkarIds: Set<String>,
    favoriteCategoryKeys: Set<String>,
    favoritesCount: Int,
    fontSizeSp: Float,
    onOpenCategory: (String) -> Unit,
    onOpenFavorites: () -> Unit,
    onToggleFavoriteCategory: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleFavoriteZikr: (String) -> Unit,
    onDecrementZikr: (String) -> Unit,
    onResetSingleZikr: (String) -> Unit,
    onShowToast: (String) -> Unit
) {
    val islamic = LocalIslamicColors.current
    val context = LocalContext.current
    val view = LocalView.current

    if (state.isLoading && state.hisnCategories.isEmpty()) {
        ArabicSkeletonList(itemCount = 6)
        return
    }

    val queryTokens = remember(state.searchQuery) {
        OfflineAdhkarRepository.tokenizeQuery(state.searchQuery)
    }
    val isSearching = queryTokens.isNotEmpty()

    val matchingCategories = remember(state.hisnCategories, queryTokens) {
        if (queryTokens.isEmpty()) {
            state.hisnCategories
        } else {
            state.hisnCategories.filter { OfflineAdhkarRepository.matchesCategoryOrItems(it, queryTokens) }
        }
    }

    val matchingItems = remember(allItems, queryTokens, state.activePostPrayerMode) {
        if (queryTokens.isEmpty()) {
            emptyList()
        } else {
            allItems
                .filter { OfflineAdhkarRepository.matchesQuery(it, queryTokens) }
                .take(40)
                .map { item ->
                    val eff = item.effectiveCountForMode(state.activePostPrayerMode)
                    if (eff == item.requiredCount) item else item.copy(requiredCount = eff)
                }
        }
    }

    // Real-time Arabic Search Bar (diacritic & alef/taa-marbuta normalized)
    HisnSearchBar(
        query = state.searchQuery,
        placeholder = stringResource(R.string.hisn_search_hint),
        testTagName = "hisn_search_input",
        onQueryChange = onSearchChange
    )

    Spacer(modifier = Modifier.height(8.dp))

    // Horizontal Quick Access Chips Row
    HisnQuickAccessChipsRow(
        favoritesCount = favoritesCount,
        onOpenCategory = onOpenCategory,
        onOpenFavorites = onOpenFavorites
    )

    Spacer(modifier = Modifier.height(10.dp))

    if (isSearching && matchingCategories.isEmpty() && matchingItems.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ArabicEmptyStateCard(
                title = "لا توجد نتائج مطابقة لبحثك",
                subtitle = "جرّب البحث بكلمة أخرى مثل: الصباح، النوم، السفر، الاستغفار، المسجد، المطر أو الكرب.",
                icon = Icons.Default.SearchOff
            )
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
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = Modifier.testTag("hisn_categories_list")
    ) {
        if (!isSearching) {
            item(key = "all_chapters_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "أبواب حصن المسلم",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = islamic.emeraldSoft
                    ) {
                        Text(
                            text = "${state.hisnCategories.size} باباً",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            itemsIndexed(state.hisnCategories, key = { _, cat -> cat.key }) { index, category ->
                val resolvedItems = remember(category, state.activePostPrayerMode) {
                    OfflineAdhkarRepository.resolveCategoryItems(category, state.activePostPrayerMode)
                }
                val completedCount = resolvedItems.count { item ->
                    (state.remainingCounts[item.id] ?: item.requiredCount) == 0
                }
                HisnCategoryRowCard(
                    indexNumber = index + 1,
                    category = category,
                    itemCount = resolvedItems.size,
                    completedCount = completedCount,
                    isBookmarked = category.key in favoriteCategoryKeys,
                    onOpen = { onOpenCategory(category.key) },
                    onToggleBookmark = {
                        performKeyTapHaptic(view)
                        onToggleFavoriteCategory(category.key)
                    }
                )
            }
        } else {
            // Search Results: Matching Categories + Direct Matching Adhkar
            if (matchingCategories.isNotEmpty()) {
                item(key = "search_categories_header") {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = islamic.emeraldSoft
                    ) {
                        Text(
                            text = "الأبواب المطابقة (${matchingCategories.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                itemsIndexed(matchingCategories.take(20), key = { _, cat -> "search_cat_${cat.key}" }) { index, category ->
                    val resolvedItems = remember(category, state.activePostPrayerMode) {
                        OfflineAdhkarRepository.resolveCategoryItems(category, state.activePostPrayerMode)
                    }
                    val completedCount = resolvedItems.count { item ->
                        (state.remainingCounts[item.id] ?: item.requiredCount) == 0
                    }
                    val titleMatched = OfflineAdhkarRepository.matchesCategoryTitle(category, queryTokens)
                    HisnCategoryRowCard(
                        indexNumber = index + 1,
                        category = category,
                        itemCount = resolvedItems.size,
                        completedCount = completedCount,
                        isBookmarked = category.key in favoriteCategoryKeys,
                        matchReasonLabel = if (titleMatched) "مطابق في العنوان" else "مطابق في الذكر",
                        onOpen = { onOpenCategory(category.key) },
                        onToggleBookmark = {
                            performKeyTapHaptic(view)
                            onToggleFavoriteCategory(category.key)
                        }
                    )
                }
            }

            if (matchingItems.isNotEmpty()) {
                item(key = "search_items_header") {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = islamic.goldSoft
                    ) {
                        Text(
                            text = "نصوص الأذكار المطابقة (${matchingItems.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = islamic.goldText,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                items(matchingItems, key = { "search_item_${it.id}" }) { zikr ->
                    val remaining = state.remainingCounts[zikr.id] ?: zikr.requiredCount
                    HisnZikrInteractiveCard(
                        zikr = zikr,
                        remaining = remaining,
                        isFavorite = zikr.id in favoriteAzkarIds,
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
                            onToggleFavoriteZikr(zikr.id)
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
                        onCategoryClick = { catKey ->
                            onSearchChange("")
                            onOpenCategory(catKey)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoriteAzkarSubView(
    state: AzkarUiState,
    favoriteCategories: List<HisnCategory>,
    favoriteItems: List<ZikrItem>,
    fontSizeSp: Float,
    onSearchChange: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleFavoriteCategory: (String) -> Unit,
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

    if (state.isLoading && state.hisnCategories.isEmpty()) {
        ArabicSkeletonList(itemCount = 3)
        return
    }

    if (favoriteItems.isEmpty() && favoriteCategories.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ArabicEmptyStateCard(
                title = "لا توجد أبواب أو أذكار في المفضلة بعد",
                subtitle = "اضغط على أيقونة الحفظ بجانب أي باب أو ذكر في حصن المسلم لإضافته هنا للوصول السريع اليومي.",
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
                Text("تصفح أبواب حصن المسلم", fontWeight = FontWeight.Bold)
            }
        }
        return
    }

    val queryTokens = remember(state.favoritesSearchQuery) {
        OfflineAdhkarRepository.tokenizeQuery(state.favoritesSearchQuery)
    }
    val filteredFavCategories = remember(favoriteCategories, queryTokens) {
        if (queryTokens.isEmpty()) favoriteCategories
        else favoriteCategories.filter { OfflineAdhkarRepository.matchesCategoryOrItems(it, queryTokens) }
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
                    text = if (filteredFavorites.isNotEmpty()) {
                        "$completedCount / ${filteredFavorites.size} ذكر مكتمل"
                    } else {
                        "${filteredFavCategories.size} أبواب محفوظة"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = islamic.goldText
                )
            }
        }

        if (filteredFavorites.isNotEmpty()) {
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
                    label = stringResource(R.string.hisn_reset_counter),
                    onClick = onResetFavorites
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    if (filteredFavCategories.isEmpty() && filteredFavorites.isEmpty()) {
        ArabicEmptyStateCard(
            title = "لا توجد نتائج في المفضلة",
            subtitle = "جرّب البحث بكلمة أخرى أو امسح مربع البحث لعرض جميع الأبواب والأذكار المحفوظة.",
            icon = Icons.Default.SearchOff
        )
    } else {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier.testTag("hisn_favorites_list")
        ) {
            if (filteredFavCategories.isNotEmpty()) {
                item(key = "fav_categories_header") {
                    Text(
                        text = "الأبواب المحفوظة (${filteredFavCategories.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                itemsIndexed(filteredFavCategories, key = { _, cat -> "fav_cat_${cat.key}" }) { index, category ->
                    val resolvedItems = remember(category, state.activePostPrayerMode) {
                        OfflineAdhkarRepository.resolveCategoryItems(category, state.activePostPrayerMode)
                    }
                    val catDone = resolvedItems.count { item ->
                        (state.remainingCounts[item.id] ?: item.requiredCount) == 0
                    }
                    HisnCategoryRowCard(
                        indexNumber = index + 1,
                        category = category,
                        itemCount = resolvedItems.size,
                        completedCount = catDone,
                        isBookmarked = true,
                        onOpen = { onOpenCategory(category.key) },
                        onToggleBookmark = {
                            performKeyTapHaptic(view)
                            onToggleFavoriteCategory(category.key)
                        }
                    )
                }
            }

            if (filteredFavorites.isNotEmpty()) {
                item(key = "fav_items_header") {
                    Text(
                        text = "الأذكار المحفوظة (${filteredFavorites.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = islamic.goldText
                    )
                }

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
                        onCategoryClick = { catKey -> onOpenCategory(catKey) }
                    )
                }
            }
        }
    }
}
