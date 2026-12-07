package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.OfflineIslamicData
import com.example.data.model.CoursesUiState
import com.example.data.model.HadithBookItem
import com.example.data.model.IslamicCourse
import com.example.data.model.LibraryBook
import com.example.data.model.LibraryBookReadingState
import com.example.data.model.LibraryCategoryChip
import com.example.data.model.LibraryCategoryKeys
import com.example.data.model.LibraryDownloadProgress
import com.example.data.model.LibraryHadith
import com.example.data.model.LibraryTopTab
import com.example.data.model.LibraryUiState
import com.example.data.repository.IslamicLibraryRepository
import com.example.ui.theme.DeepGreen
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalIslamicColors
import com.example.ui.theme.SoftGold
import com.example.ui.viewmodel.HadithUiState

@Composable
fun IslamicLibraryScreen(
    state: LibraryUiState,
    hadithState: HadithUiState,
    darkMode: Boolean,
    favoriteHadithUids: Set<String>,
    hadithFontSizeSp: Float,
    lastHadithResume: Pair<HadithBookItem, Int>?,
    onSelectTopTab: (LibraryTopTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onRefreshCatalog: () -> Unit,
    onReadOnline: (LibraryBook) -> Unit,
    onOpenInNativePreview: (LibraryBook) -> Unit,
    onOpenOffline: (LibraryBook) -> Unit,
    onRequestDownload: (LibraryBook) -> Unit,
    onSaveCachedToOffline: (LibraryBook) -> Unit,
    onDismissDownloadConfirm: () -> Unit,
    onConfirmDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onCancelOnlinePreview: () -> Unit,
    onRequestDelete: (LibraryBook) -> Unit,
    onDismissDeleteConfirm: () -> Unit,
    onConfirmDelete: () -> Unit,
    onCloseReader: () -> Unit,
    onSaveLastPage: (bookId: String, pageIndex: Int, totalPages: Int) -> Unit,
    onToggleBookmark: (bookId: String, pageIndex: Int) -> Unit,
    // Restored Kutub al-Sittah Hadith Encyclopedia callbacks
    onSelectHadithSubTab: (Int) -> Unit,
    onRefreshHadithCatalog: () -> Unit,
    onOpenHadithBook: (HadithBookItem, Boolean) -> Unit,
    onCloseHadithBook: () -> Unit,
    onSelectHadithSection: (String?) -> Unit,
    onSetHadithShowAllMode: (Boolean) -> Unit,
    onSaveHadithScrollIndex: (HadithBookItem, Int) -> Unit,
    onDownloadHadithBook: (HadithBookItem) -> Unit,
    onDeleteHadithBook: (HadithBookItem) -> Unit,
    onHadithSearchChange: (String) -> Unit,
    onHadithFavoritesSearchChange: (String) -> Unit,
    onToggleHadithFontFamily: () -> Unit,
    onToggleHadithExplanation: (String) -> Unit,
    onToggleFavoriteHadith: (LibraryHadith) -> Unit,
    onHadithFontSizeChange: (Float) -> Unit,
    onLoadMoreHadiths: () -> Unit,
    // Islamic & Ramadan Courses ("الدورات العلمية والرمضانية") callbacks
    coursesState: CoursesUiState,
    favoriteCourseIds: Set<String>,
    onCourseSearchChange: (String) -> Unit,
    onSelectCourseFilter: (String) -> Unit,
    onRefreshCourses: () -> Unit,
    onOpenCourse: (IslamicCourse) -> Unit,
    onCloseCourseWebView: () -> Unit,
    onToggleFavoriteCourse: (IslamicCourse) -> Unit,
    onShowToast: (String) -> Unit
) {
    val activeSession = state.readerSession
    val activeWebCourse = coursesState.activeWebCourse
    if (activeSession != null) {
        IslamicLibraryPdfReader(
            session = activeSession,
            darkMode = darkMode,
            readingState = state.readingStates[activeSession.book.id] ?: LibraryBookReadingState(),
            isBookDownloaded = state.downloadedBookIds.contains(activeSession.book.id),
            activeDownload = state.activeDownload,
            onClose = onCloseReader,
            onRequestDownloadOffline = onRequestDownload,
            onSaveCachedToOffline = onSaveCachedToOffline,
            onOpenInNativePreview = onOpenInNativePreview,
            onSwitchToOffline = onOpenOffline,
            onSaveLastPage = onSaveLastPage,
            onToggleBookmark = onToggleBookmark
        )
    } else if (activeWebCourse != null) {
        CourseWebViewScreen(
            course = activeWebCourse,
            isFavorite = favoriteCourseIds.contains(activeWebCourse.id),
            onClose = onCloseCourseWebView,
            onToggleFavorite = { onToggleFavoriteCourse(activeWebCourse) },
            onShowToast = onShowToast
        )
    } else {
        val showTopSwitcher = !(state.selectedTopTab == LibraryTopTab.HADITH_ENCYCLOPEDIA && hadithState.openBook != null)
        Column(modifier = Modifier.fillMaxSize()) {
            if (showTopSwitcher) {
                LibrarySectionTopTabs(
                    selectedTab = state.selectedTopTab,
                    onSelectTab = onSelectTopTab
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (state.selectedTopTab) {
                    LibraryTopTab.PDF_BOOKS -> {
                        IslamicLibraryHome(
                            state = state,
                            onSearchChange = onSearchChange,
                            onSelectCategory = onSelectCategory,
                            onRefreshCatalog = onRefreshCatalog,
                            onReadOnline = onReadOnline,
                            onOpenOffline = onOpenOffline,
                            onRequestDownload = onRequestDownload,
                            onCancelDownload = onCancelDownload,
                            onRequestDelete = onRequestDelete
                        )
                    }
                    LibraryTopTab.HADITH_ENCYCLOPEDIA -> {
                        HadithScreen(
                            state = hadithState,
                            darkMode = darkMode,
                            favoriteUids = favoriteHadithUids,
                            hadithFontSizeSp = hadithFontSizeSp,
                            lastHadithResume = lastHadithResume,
                            onSelectSubTab = onSelectHadithSubTab,
                            onRefreshCatalog = onRefreshHadithCatalog,
                            onOpenBook = onOpenHadithBook,
                            onCloseBook = onCloseHadithBook,
                            onSelectSection = onSelectHadithSection,
                            onSetShowAllHadiths = onSetHadithShowAllMode,
                            onSaveHadithScrollIndex = onSaveHadithScrollIndex,
                            onDownloadBook = onDownloadHadithBook,
                            onDeleteBook = onDeleteHadithBook,
                            onSearchChange = onHadithSearchChange,
                            onFavoritesSearchChange = onHadithFavoritesSearchChange,
                            onToggleFontFamily = onToggleHadithFontFamily,
                            onToggleExplanation = onToggleHadithExplanation,
                            onToggleFavorite = onToggleFavoriteHadith,
                            onFontSizeChange = onHadithFontSizeChange,
                            onLoadMore = onLoadMoreHadiths,
                            onShowToast = onShowToast
                        )
                    }
                    LibraryTopTab.COURSES -> {
                        CoursesScreen(
                            state = coursesState,
                            favoriteCourseIds = favoriteCourseIds,
                            onSearchChange = onCourseSearchChange,
                            onSelectFilter = onSelectCourseFilter,
                            onRefreshCourses = onRefreshCourses,
                            onOpenCourse = onOpenCourse,
                            onToggleFavorite = onToggleFavoriteCourse,
                            onShowToast = onShowToast
                        )
                    }
                }
            }
        }
    }

    // Online preview download progress dialog (for non-Archive.org PDFs cached to context.cacheDir)
    val previewBook = state.onlinePreviewBook
    if (previewBook != null) {
        val prog = state.onlinePreviewProgress
        val pct = ((prog?.progressFraction ?: 0f) * 100).toInt().coerceIn(0, 100)
        val bytesText = if (prog != null && prog.bytesRead > 0L) {
            val readStr = IslamicLibraryRepository.formatFileSize(prog.bytesRead)
            val totalStr = if (prog.totalBytes > 0L) {
                " / ${IslamicLibraryRepository.formatFileSize(prog.totalBytes)}"
            } else ""
            "$readStr$totalStr"
        } else {
            "جاري الاتصال بالخادم..."
        }
        AlertDialog(
            onDismissRequest = onCancelOnlinePreview,
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "جاري تجهيز الكتاب للقراءة...",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = previewBook.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (prog != null && prog.totalBytes > 0L) {
                        LinearProgressIndicator(
                            progress = { prog.progressFraction.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = bytesText,
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalIslamicColors.current.textMuted
                        )
                        if (prog != null && prog.totalBytes > 0L) {
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = onCancelOnlinePreview,
                    modifier = Modifier.testTag("library_cancel_online_preview_button")
                ) {
                    Text("إلغاء", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Download confirmation dialog (works from both Library list & Online Reader!)
    val pendingBook = state.pendingDownloadBook
    if (pendingBook != null) {
        val displaySize = state.pendingDownloadSizeLabel?.takeIf { it.isNotBlank() }
            ?: pendingBook.sizeLabel.ifBlank { "غير محدد" }
        AlertDialog(
            onDismissRequest = onDismissDownloadConfirm,
            icon = {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "تحميل الكتاب للقراءة أوفلاين",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = pendingBook.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "المؤلف: ${pendingBook.author}",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalIslamicColors.current.textMuted
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "حجم الملف: ",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (state.isFetchingHeadSize) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = displaySize,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "سيُحفظ الكتاب داخل مساحة التطبيق الخاصة لتتمكن من قراءته لاحقاً بدون إنترنت.",
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalIslamicColors.current.textMuted
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDownload,
                    modifier = Modifier.testTag("library_confirm_download_button")
                ) {
                    Text("بدء التحميل")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissDownloadConfirm,
                    modifier = Modifier.testTag("library_cancel_download_dialog_button")
                ) {
                    Text("إلغاء")
                }
            }
        )
    }

    // Delete downloaded PDF confirmation dialog
    val deleteBook = state.pendingDeleteBook
    if (deleteBook != null) {
        AlertDialog(
            onDismissRequest = onDismissDeleteConfirm,
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = Color(0xFFDC2626)
                )
            },
            title = {
                Text(
                    text = "حذف النسخة المحمّلة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    text = "هل تريد حذف ملف كتاب «${deleteBook.title}» من جهازك لتوفير المساحة؟ يمكنك إعادة تحميله أو قراءته أونلاين في أي وقت.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("library_confirm_delete_button")
                ) {
                    Text("حذف الملف", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDeleteConfirm) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun LibrarySectionTopTabs(
    selectedTab: LibraryTopTab,
    onSelectTab: (LibraryTopTab) -> Unit
) {
    val islamic = LocalIslamicColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, islamic.border),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("library_top_tabs")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LibraryTopTab.entries.forEach { tab ->
                val isSelected = selectedTab == tab
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectTab(tab) }
                        .testTag("library_top_tab_${tab.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when (tab) {
                                LibraryTopTab.PDF_BOOKS -> Icons.Default.LocalLibrary
                                LibraryTopTab.HADITH_ENCYCLOPEDIA -> Icons.Default.AutoStories
                                LibraryTopTab.COURSES -> Icons.Default.School
                            },
                            contentDescription = null,
                            tint = if (isSelected) SoftGold else islamic.textMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = tab.arabicLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IslamicLibraryHome(
    state: LibraryUiState,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onRefreshCatalog: () -> Unit,
    onReadOnline: (LibraryBook) -> Unit,
    onOpenOffline: (LibraryBook) -> Unit,
    onRequestDownload: (LibraryBook) -> Unit,
    onCancelDownload: () -> Unit,
    onRequestDelete: (LibraryBook) -> Unit
) {
    val islamic = LocalIslamicColors.current

    val normalizedQuery = remember(state.searchQuery) {
        OfflineIslamicData.normalizeArabic(state.searchQuery.trim())
    }

    // Dynamically build filter chips from the loaded books list (zero hardcoded categories)
    val dynamicCategoryChips = remember(state.books, state.downloadedBookIds) {
        val countsByCategory = LinkedHashMap<String, Int>()
        state.books.forEach { book ->
            val cat = book.category.trim().ifEmpty { LibraryCategoryKeys.DEFAULT_CATEGORY }
            countsByCategory[cat] = (countsByCategory[cat] ?: 0) + 1
        }
        val sortedDynamic = countsByCategory.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { (cat, count) ->
                LibraryCategoryChip(key = cat, label = cat, count = count)
            }

        buildList(sortedDynamic.size + 2) {
            add(
                LibraryCategoryChip(
                    key = LibraryCategoryKeys.ALL,
                    label = LibraryCategoryKeys.ALL,
                    count = state.books.size
                )
            )
            add(
                LibraryCategoryChip(
                    key = LibraryCategoryKeys.MY_LIBRARY,
                    label = LibraryCategoryKeys.MY_LIBRARY,
                    count = state.downloadedBookIds.size
                )
            )
            addAll(sortedDynamic)
        }
    }

    val filteredBooks = remember(
        state.books,
        state.selectedCategory,
        state.downloadedBookIds,
        normalizedQuery
    ) {
        state.books.filter { book ->
            val bookCategory = book.category.trim().ifEmpty { LibraryCategoryKeys.DEFAULT_CATEGORY }
            val matchesCategory = when (state.selectedCategory) {
                LibraryCategoryKeys.ALL -> true
                LibraryCategoryKeys.MY_LIBRARY -> state.downloadedBookIds.contains(book.id)
                else -> bookCategory == state.selectedCategory
            }
            val matchesQuery = normalizedQuery.isEmpty() ||
                OfflineIslamicData.normalizeArabic(book.title).contains(normalizedQuery) ||
                OfflineIslamicData.normalizeArabic(book.author).contains(normalizedQuery) ||
                OfflineIslamicData.normalizeArabic(book.description).contains(normalizedQuery) ||
                OfflineIslamicData.normalizeArabic(bookCategory).contains(normalizedQuery)
            matchesCategory && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("islamic_library_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Emerald & Gold Library Hero Header
        item(key = "library_hero_header") {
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
                                imageVector = Icons.Default.LocalLibrary,
                                contentDescription = "المكتبة الدينية",
                                tint = SoftGold,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "الكتب الإسلامية (PDF)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "${state.books.size} كتاباً شرعياً • ${state.downloadedBookIds.size} محمّل أوفلاين",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFF6DC97)
                            )
                            if (!state.catalogStatusMessage.isNullOrBlank()) {
                                Text(
                                    text = state.catalogStatusMessage,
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
                            onClick = onRefreshCatalog,
                            enabled = !state.isRefreshingCatalog,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("library_refresh_catalog_button")
                        ) {
                            if (state.isRefreshingCatalog) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = SoftGold
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "تحديث فهرس المكتبة",
                                    tint = SoftGold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Real-time Arabic Search Bar
        item(key = "library_search_bar") {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        text = "ابحث باسم الكتاب أو المؤلف...",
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
                    .testTag("library_search_input")
            )
        }

        // 3. Dynamic Filterable Category Chips from Loaded Books JSON
        item(key = "library_category_chips") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier.testTag("library_category_chips_row")
            ) {
                items(dynamicCategoryChips, key = { it.key }) { chip ->
                    val selected = state.selectedCategory == chip.key
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(chip.key) },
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
                        modifier = Modifier.testTag("library_chip_${chip.key}")
                    )
                }
            }
        }

        // 4. Loading / Empty / Book Cards
        if (state.isLoading) {
            item(key = "library_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else if (filteredBooks.isEmpty()) {
            item(key = "library_empty_state") {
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
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = islamic.gold,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (state.selectedCategory == LibraryCategoryKeys.MY_LIBRARY) {
                                "لا توجد كتب محمّلة أوفلاين بعد"
                            } else {
                                "لا توجد نتائج مطابقة للبحث"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (state.selectedCategory == LibraryCategoryKeys.MY_LIBRARY) {
                                "اضغط «تحميل أوفلاين» على أي كتاب لحفظه في مكتبتك وقراءته بدون إنترنت."
                            } else {
                                "جرّب البحث بكلمة أخرى أو اختر تصنيف «الكل»."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = islamic.textMuted,
                            textAlign = TextAlign.Center
                        )
                        if (state.selectedCategory != LibraryCategoryKeys.ALL || state.searchQuery.isNotBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = {
                                    onSearchChange("")
                                    onSelectCategory(LibraryCategoryKeys.ALL)
                                }
                            ) {
                                Text("عرض جميع الكتب")
                            }
                        }
                    }
                }
            }
        } else {
            items(filteredBooks, key = { it.id }) { book ->
                val isDownloaded = state.downloadedBookIds.contains(book.id)
                val localBytes = state.downloadedBookSizes[book.id]
                val downloadProgress = state.activeDownload?.takeIf { it.bookId == book.id }
                val readingState = state.readingStates[book.id]

                LibraryBookCard(
                    book = book,
                    isDownloaded = isDownloaded,
                    localFileBytes = localBytes,
                    downloadProgress = downloadProgress,
                    anyDownloadActive = state.activeDownload != null,
                    readingState = readingState,
                    onReadOnline = { onReadOnline(book) },
                    onOpenOffline = { onOpenOffline(book) },
                    onRequestDownload = { onRequestDownload(book) },
                    onCancelDownload = onCancelDownload,
                    onRequestDelete = { onRequestDelete(book) }
                )
            }
        }

        item(key = "library_bottom_spacer") {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun LibraryBookCard(
    book: LibraryBook,
    isDownloaded: Boolean,
    localFileBytes: Long?,
    downloadProgress: LibraryDownloadProgress?,
    anyDownloadActive: Boolean,
    readingState: LibraryBookReadingState?,
    onReadOnline: () -> Unit,
    onOpenOffline: () -> Unit,
    onRequestDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val islamic = LocalIslamicColors.current
    val categoryLabel = book.category.trim().ifEmpty { LibraryCategoryKeys.DEFAULT_CATEGORY }
    val isDownloading = downloadProgress != null
    val resolvedSizeText = remember(localFileBytes, book.sizeLabel) {
        if (localFileBytes != null && localFileBytes > 0L) {
            IslamicLibraryRepository.formatFileSize(localFileBytes)
        } else {
            book.sizeLabel
        }
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(
            width = if (isDownloaded) 1.3.dp else 1.dp,
            color = if (isDownloaded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else islamic.border
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("library_book_card_${book.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (isDownloaded) islamic.emeraldSoft else islamic.goldSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = if (isDownloaded) MaterialTheme.colorScheme.primary else islamic.goldText,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = book.author,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = islamic.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (book.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = book.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Badges Row: Category + Offline Status + Pages/Size
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = islamic.goldSoft,
                    border = BorderStroke(1.dp, islamic.gold.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = categoryLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = islamic.goldText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                if (isDownloaded) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = islamic.emeraldSoft,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.testTag("library_offline_badge_${book.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "محمّل أوفلاين",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "محمّل أوفلاين",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                val metaParts = buildList {
                    if (book.pagesCount > 0) add("${book.pagesCount} ص")
                    if (resolvedSizeText.isNotBlank()) add(resolvedSizeText)
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = islamic.textMuted,
                        maxLines = 1
                    )
                }
            }

            if (readingState != null && (readingState.lastPage > 0 || readingState.bookmarkedPage != null)) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (readingState.lastPage > 0) {
                        val totalLabel = if (readingState.totalPages > 0) "/${readingState.totalPages}" else ""
                        Text(
                            text = "آخر صفحة مقروءة: ${readingState.lastPage + 1}$totalLabel",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (readingState.bookmarkedPage != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Bookmark,
                                contentDescription = null,
                                tint = islamic.goldText,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "علامة: ص ${readingState.bookmarkedPage + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = islamic.goldText
                            )
                        }
                    }
                }
            }

            // Live Download Progress Bar + Cancel Button
            if (isDownloading) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = islamic.emeraldSoft,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val pct = (downloadProgress!!.progressFraction * 100).toInt().coerceIn(0, 100)
                            val readText = IslamicLibraryRepository.formatFileSize(downloadProgress.bytesRead)
                            val totalText = if (downloadProgress.totalBytes > 0L) {
                                " / ${IslamicLibraryRepository.formatFileSize(downloadProgress.totalBytes)}"
                            } else ""
                            Text(
                                text = if (downloadProgress.totalBytes > 0L) {
                                    "جاري التحميل... $pct% ($readText$totalText)"
                                } else {
                                    "جاري التحميل... $readText"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onCancelDownload,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("library_cancel_download_${book.id}")
                            ) {
                                Text(
                                    text = "إلغاء",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFDC2626)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        if (downloadProgress!!.totalBytes > 0L) {
                            LinearProgressIndicator(
                                progress = { downloadProgress.progressFraction.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color.White.copy(alpha = 0.6f)
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color.White.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action Buttons
            if (isDownloaded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onOpenOffline,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("library_open_book_${book.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "فتح الكتاب",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFEE2E2),
                        border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.3f))
                    ) {
                        IconButton(
                            onClick = onRequestDelete,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("library_delete_book_${book.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "حذف الكتاب المحمّل",
                                tint = Color(0xFFDC2626)
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onReadOnline,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("library_read_online_${book.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "قراءة أونلاين",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = onRequestDownload,
                        enabled = !anyDownloadActive,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, islamic.gold.copy(alpha = 0.85f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = islamic.goldSoft,
                            contentColor = islamic.goldText
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("library_download_offline_${book.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "تحميل أوفلاين",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
