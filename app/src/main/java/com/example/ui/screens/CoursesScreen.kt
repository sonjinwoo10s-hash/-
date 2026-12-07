package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.OfflineIslamicData
import com.example.data.model.CourseFilterChip
import com.example.data.model.CourseFilterKeys
import com.example.data.model.CoursesUiState
import com.example.data.model.IslamicCourse
import com.example.ui.theme.DeepGreen
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalIslamicColors
import com.example.ui.theme.SoftGold

@Composable
fun CoursesScreen(
    state: CoursesUiState,
    favoriteCourseIds: Set<String>,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (String) -> Unit,
    onRefreshCourses: () -> Unit,
    onOpenCourse: (IslamicCourse) -> Unit,
    onToggleFavorite: (IslamicCourse) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val islamic = LocalIslamicColors.current

    val normalizedQuery = remember(state.searchQuery) {
        OfflineIslamicData.normalizeArabic(state.searchQuery.trim())
    }

    val filterChips = remember(state.courses, favoriteCourseIds) {
        val countsByCategory = LinkedHashMap<String, Int>()
        var featuredCount = 0
        state.courses.forEach { course ->
            if (course.isFeatured) featuredCount++
            val cat = course.category.trim().ifEmpty { CourseFilterKeys.DEFAULT_CATEGORY }
            countsByCategory[cat] = (countsByCategory[cat] ?: 0) + 1
        }
        val dynamicCategories = countsByCategory.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { (cat, count) ->
                CourseFilterChip(key = cat, label = cat, count = count)
            }

        buildList(dynamicCategories.size + 3) {
            add(
                CourseFilterChip(
                    key = CourseFilterKeys.ALL,
                    label = CourseFilterKeys.ALL,
                    count = state.courses.size
                )
            )
            add(
                CourseFilterChip(
                    key = CourseFilterKeys.FAVORITES,
                    label = CourseFilterKeys.FAVORITES,
                    count = state.courses.count { favoriteCourseIds.contains(it.id) }
                )
            )
            if (featuredCount > 0) {
                add(
                    CourseFilterChip(
                        key = CourseFilterKeys.FEATURED,
                        label = CourseFilterKeys.FEATURED,
                        count = featuredCount
                    )
                )
            }
            addAll(dynamicCategories)
        }
    }

    val filteredCourses = remember(
        state.courses,
        state.selectedFilter,
        favoriteCourseIds,
        normalizedQuery
    ) {
        state.courses.filter { course ->
            val cat = course.category.trim().ifEmpty { CourseFilterKeys.DEFAULT_CATEGORY }
            val matchesFilter = when (state.selectedFilter) {
                CourseFilterKeys.ALL -> true
                CourseFilterKeys.FAVORITES -> favoriteCourseIds.contains(course.id)
                CourseFilterKeys.FEATURED -> course.isFeatured
                else -> cat == state.selectedFilter
            }
            val matchesQuery = normalizedQuery.isEmpty() ||
                OfflineIslamicData.normalizeArabic(course.title).contains(normalizedQuery) ||
                OfflineIslamicData.normalizeArabic(course.instructor).contains(normalizedQuery) ||
                OfflineIslamicData.normalizeArabic(cat).contains(normalizedQuery) ||
                OfflineIslamicData.normalizeArabic(course.season).contains(normalizedQuery) ||
                OfflineIslamicData.normalizeArabic(course.description).contains(normalizedQuery)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("courses_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Emerald & Gold Hero Header
        item(key = "courses_hero_header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.horizontalGradient(listOf(DeepGreen, EmeraldGreen)))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SoftGold.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = "الدورات العلمية والرمضانية",
                                tint = SoftGold,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "الدورات العلمية والرمضانية",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            val savedCount = state.courses.count { favoriteCourseIds.contains(it.id) }
                            Text(
                                text = "${state.courses.size} دورة علمية • $savedCount محفوظة",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFF6DC97)
                            )
                            if (!state.statusMessage.isNullOrBlank()) {
                                Text(
                                    text = state.statusMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, SoftGold.copy(alpha = 0.45f))
                    ) {
                        IconButton(
                            onClick = onRefreshCourses,
                            enabled = !state.isRefreshing,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("courses_refresh_button")
                        ) {
                            if (state.isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = SoftGold
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "تحديث الدورات العلمية",
                                    tint = SoftGold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Search Input
        item(key = "courses_search_bar") {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        text = "ابحث باسم الدورة أو الشيخ أو الموسم...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = islamic.textMuted
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchChange("") },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "مسح البحث",
                                tint = islamic.textMuted
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = islamic.border
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("courses_search_input")
            )
        }

        // 3. Dynamic Category & Favorites Chips
        item(key = "courses_filter_chips") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier.testTag("courses_filter_chips_row")
            ) {
                items(filterChips, key = { it.key }) { chip ->
                    val selected = state.selectedFilter == chip.key
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFilter(chip.key) },
                        label = {
                            Text(
                                text = "${chip.label} (${chip.count})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = islamic.border,
                            selectedBorderColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("courses_chip_${chip.key}")
                    )
                }
            }
        }

        // 4. Loading / Empty / Courses List
        if (state.isLoading) {
            item(key = "courses_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else if (filteredCourses.isEmpty()) {
            item(key = "courses_empty_state") {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, islamic.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = null,
                            tint = islamic.gold,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (state.selectedFilter == CourseFilterKeys.FAVORITES) {
                                "لا توجد دورات محفوظة في المفضلة بعد"
                            } else {
                                "لا توجد دورات مطابقة لبحثك"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (state.selectedFilter == CourseFilterKeys.FAVORITES) {
                                "اضغط «حفظ / مفضلة» على أي دورة للوصول إليها سريعاً من هنا."
                            } else {
                                "جرّب البحث بكلمة أخرى أو اختر «الكل» لعرض جميع الدورات."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = islamic.textMuted,
                            textAlign = TextAlign.Center
                        )
                        if (state.selectedFilter != CourseFilterKeys.ALL || state.searchQuery.isNotBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = {
                                    onSearchChange("")
                                    onSelectFilter(CourseFilterKeys.ALL)
                                }
                            ) {
                                Text("عرض جميع الدورات")
                            }
                        }
                    }
                }
            }
        } else {
            items(filteredCourses, key = { it.id }) { course ->
                val isFavorite = favoriteCourseIds.contains(course.id)
                CourseCard(
                    course = course,
                    isFavorite = isFavorite,
                    onOpen = {
                        val cleanUrl = course.url.trim()
                        if (cleanUrl.startsWith("http://", ignoreCase = true) ||
                            cleanUrl.startsWith("https://", ignoreCase = true)
                        ) {
                            onOpenCourse(course)
                        } else {
                            openCourseExternalBrowser(context, cleanUrl, onShowToast)
                        }
                    },
                    onToggleFavorite = { onToggleFavorite(course) }
                )
            }
        }

        item(key = "courses_bottom_spacer") {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CourseCard(
    course: IslamicCourse,
    isFavorite: Boolean,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val islamic = LocalIslamicColors.current
    val categoryLabel = course.category.trim().ifEmpty { CourseFilterKeys.DEFAULT_CATEGORY }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (course.isFeatured) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(
            width = if (course.isFeatured) 1.6.dp else 1.dp,
            color = if (course.isFeatured) islamic.gold else islamic.border
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("course_card_${course.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Subtle featured top ribbon when isFeatured == true
            if (course.isFeatured) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    islamic.goldSoft,
                                    islamic.gold.copy(alpha = 0.18f)
                                )
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "دورة مميزة",
                            tint = islamic.goldText,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "دورة مميزة • موصى بها",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = islamic.goldText
                        )
                    }
                    if (course.season.isNotBlank()) {
                        Text(
                            text = course.season,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (course.isFeatured) islamic.goldSoft else islamic.emeraldSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = null,
                            tint = if (course.isFeatured) islamic.goldText else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = course.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "المُقدِّم",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = course.instructor,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = islamic.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Category & Season Pills
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = islamic.emeraldSoft,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = categoryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }

                    if (course.season.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = islamic.goldSoft,
                            border = BorderStroke(1.dp, islamic.gold.copy(alpha = 0.55f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = "الموسم",
                                    tint = islamic.goldText,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = course.season,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = islamic.goldText
                                )
                            }
                        }
                    }
                }

                if (course.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = course.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.84f),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Actions: Open Course + Bookmark / Favorite
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onOpen,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1.1f)
                            .heightIn(min = 48.dp)
                            .testTag("course_open_${course.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "فتح الدورة",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = onToggleFavorite,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isFavorite) islamic.gold else islamic.border
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isFavorite) islamic.goldSoft else Color.Transparent,
                            contentColor = if (isFavorite) islamic.goldText else MaterialTheme.colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("course_favorite_${course.id}")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (isFavorite) "إزالة من المفضلة" else "حفظ في المفضلة",
                            tint = if (isFavorite) islamic.goldText else islamic.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isFavorite) "محفوظة ★" else "حفظ / مفضلة",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CourseWebViewScreen(
    course: IslamicCourse,
    isFavorite: Boolean,
    onClose: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val islamic = LocalIslamicColors.current
    var loadProgress by remember(course.url) { mutableIntStateOf(15) }
    var isLoadingPage by remember(course.url) { mutableStateOf(true) }
    var loadError by remember(course.url) { mutableStateOf<String?>(null) }
    var reloadNonce by remember(course.url) { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onClose()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("course_webview_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            // Emerald & Gold Top Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(DeepGreen, EmeraldGreen)))
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("course_webview_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "العودة للدورات",
                            tint = Color.White
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = course.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = course.instructor,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFF6DC97),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("course_webview_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (isFavorite) "إزالة من المفضلة" else "حفظ في المفضلة",
                            tint = SoftGold
                        )
                    }

                    IconButton(
                        onClick = { openCourseExternalBrowser(context, course.url, onShowToast) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("course_webview_external_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInBrowser,
                            contentDescription = "فتح في المتصفح الخارجي",
                            tint = Color.White
                        )
                    }

                    IconButton(
                        onClick = {
                            loadError = null
                            isLoadingPage = true
                            reloadNonce++
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("course_webview_reload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "إعادة التحميل",
                            tint = Color.White
                        )
                    }
                }
            }

            if (isLoadingPage) {
                LinearProgressIndicator(
                    progress = { (loadProgress / 100f).coerceIn(0.08f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = SoftGold,
                    trackColor = islamic.emeraldSoft
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (loadError != null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "تعذر فتح رابط الدورة داخل التطبيق",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = loadError ?: "تأكد من الاتصال بالإنترنت أو افتح الدورة في المتصفح الخارجي.",
                            style = MaterialTheme.typography.bodySmall,
                            color = islamic.textMuted,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    loadError = null
                                    isLoadingPage = true
                                    reloadNonce++
                                }
                            ) {
                                Text("إعادة المحاولة")
                            }
                            Button(
                                onClick = { openCourseExternalBrowser(context, course.url, onShowToast) }
                            ) {
                                Text("فتح في المتصفح الخارجي")
                            }
                        }
                    }
                } else {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                webViewRef = this
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.cacheMode = WebSettings.LOAD_DEFAULT

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        loadProgress = newProgress
                                        if (newProgress >= 95) {
                                            isLoadingPage = false
                                        }
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val uri = request?.url ?: return false
                                        val scheme = uri.scheme?.lowercase().orEmpty()
                                        if (scheme != "http" && scheme != "https") {
                                            openCourseExternalBrowser(ctx, uri.toString(), onShowToast)
                                            return true
                                        }
                                        return false
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        isLoadingPage = false
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        if (request?.isForMainFrame == true) {
                                            isLoadingPage = false
                                            loadError = "تأكد من الاتصال بالإنترنت أو افتح الصفحة مباشرة في المتصفح الخارجي."
                                        }
                                    }
                                }
                                tag = "${course.url}#$reloadNonce"
                                loadUrl(course.url)
                            }
                        },
                        update = { webView ->
                            webViewRef = webView
                            val key = "${course.url}#$reloadNonce"
                            if (webView.tag != key) {
                                webView.tag = key
                                webView.loadUrl(course.url)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

fun openCourseExternalBrowser(
    context: Context,
    rawUrl: String,
    onShowToast: (String) -> Unit
) {
    val cleanUrl = rawUrl.trim()
    if (cleanUrl.isEmpty()) {
        onShowToast("رابط الدورة غير متوفر")
        return
    }
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        onShowToast("تعذّر العثور على متصفح لفتح الرابط")
    }
}
