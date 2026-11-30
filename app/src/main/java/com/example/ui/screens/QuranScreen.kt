package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioPlayerState
import com.example.audio.AyahAudioState
import com.example.data.local.OfflineIslamicData
import com.example.data.local.PersistentOfflineStorage
import com.example.data.model.AyahItem
import com.example.data.model.AyahRepeatMode
import com.example.data.model.MushafPaperTheme
import com.example.data.model.QuranBookmark
import com.example.data.model.QuranViewMode
import com.example.data.model.ReciterOption
import com.example.data.model.SurahSummary
import com.example.data.repository.MushafPageAyah
import com.example.data.repository.TafsirBook
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.DeepGreen
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalIslamicColors
import com.example.ui.theme.SoftGold
import com.example.ui.viewmodel.QuranUiState
import com.example.ui.viewmodel.TafsirUiState
import kotlinx.coroutines.delay

@Composable
fun QuranScreen(
    state: QuranUiState,
    fontSizeSp: Float,
    paperTheme: MushafPaperTheme,
    tajweedColorsEnabled: Boolean,
    bookmark: QuranBookmark?,
    audioState: AudioPlayerState,
    ayahAudioState: AyahAudioState,
    activeSurahNumber: Int?,
    activeAyahNumber: Int?,
    activeMushafPage: Int?,
    activeVerseKey: String?,
    activeWordIndex: Int?,
    tafsirState: TafsirUiState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onOpenSurah: (SurahSummary) -> Unit,
    onOpenMushafLastPage: () -> Unit,
    onOpenMushafPage: (Int) -> Unit,
    onMushafPageChanged: (Int) -> Unit,
    onRetryOfflineMushaf: () -> Unit,
    onToggleMushafNightMode: () -> Unit,
    onToggleTajweedColors: () -> Unit,
    onSaveMushafPageBookmark: (Int, Int, String, Int) -> Unit,
    onPlaySingleAyahOnly: (MushafPageAyah) -> Unit,
    onPlayFromPageAyah: (MushafPageAyah) -> Unit,
    onPlaySurahFromList: (SurahSummary) -> Unit,
    onOpenReciterLibrary: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onRetryReader: () -> Unit,
    onCloseReader: () -> Unit,
    onFontSizeChange: (Float) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSelectViewMode: (QuranViewMode) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSelectPaperTheme: (MushafPaperTheme) -> Unit,
    @Suppress("UNUSED_PARAMETER") onToggleFullScreenReading: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onToggleAllTafsir: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onToggleAyahTafsir: (Int) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSaveBookmark: (Int) -> Unit,
    onToggleAudio: () -> Unit,
    onSelectReciter: (ReciterOption) -> Unit,
    onSeekAudio: (Float) -> Unit,
    onSelectPlaybackSpeed: (Float) -> Unit,
    onToggleWordByWord: (Boolean) -> Unit,
    onSyncLatencyOffsetChange: (Int) -> Unit,
    onTapSeekWordOrAyah: (Int, Int, Int?) -> Boolean,
    onDownloadMp3: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onTogglePlaySingleAyah: (AyahItem) -> Unit,
    onStopSingleAyah: () -> Unit,
    onSelectAyahRepeatMode: (AyahRepeatMode) -> Unit,
    onToggleAyahContinueReading: (Boolean) -> Unit,
    onOpenAyahTafsir: (Int, Int) -> Unit,
    onSelectTafsirBook: (TafsirBook) -> Unit,
    onRetryTafsir: () -> Unit,
    onDownloadTafsirBook: (TafsirBook) -> Unit,
    onShowToast: (String) -> Unit
) {
    if (state.isMushafOpen) {
        WahyMushafReaderScreen(
            state = state,
            fontSizeSp = fontSizeSp,
            paperTheme = paperTheme,
            tajweedColorsEnabled = tajweedColorsEnabled,
            bookmark = bookmark,
            audioState = audioState,
            ayahAudioState = ayahAudioState,
            activeSurahNumber = activeSurahNumber,
            activeAyahNumber = activeAyahNumber,
            activeMushafPage = activeMushafPage,
            activeVerseKey = activeVerseKey,
            activeWordIndex = activeWordIndex,
            tafsirState = tafsirState,
            onCloseMushaf = onCloseReader,
            onRetryOfflineLoad = onRetryOfflineMushaf,
            onPageChanged = onMushafPageChanged,
            onFontSizeChange = onFontSizeChange,
            onToggleNightMode = onToggleMushafNightMode,
            onToggleTajweedColors = onToggleTajweedColors,
            onSavePageBookmark = onSaveMushafPageBookmark,
            onToggleSurahAudio = onToggleAudio,
            onOpenReciterLibrary = onOpenReciterLibrary,
            onSeekAudio = onSeekAudio,
            onSelectPlaybackSpeed = onSelectPlaybackSpeed,
            onToggleWordByWord = onToggleWordByWord,
            onSyncLatencyOffsetChange = onSyncLatencyOffsetChange,
            onTapSeekWordOrAyah = onTapSeekWordOrAyah,
            onDownloadMp3 = onDownloadMp3,
            onPlaySingleAyahOnly = onPlaySingleAyahOnly,
            onPlayFromPageAyah = onPlayFromPageAyah,
            onStopSingleAyah = onStopSingleAyah,
            onSelectAyahRepeatMode = onSelectAyahRepeatMode,
            onToggleAyahContinueReading = onToggleAyahContinueReading,
            onOpenAyahTafsir = onOpenAyahTafsir,
            onSelectTafsirBook = onSelectTafsirBook,
            onRetryTafsir = onRetryTafsir,
            onDownloadTafsirBook = onDownloadTafsirBook,
            onShowToast = onShowToast
        )
    } else {
        SurahListView(
            state = state,
            bookmark = bookmark,
            audioState = audioState,
            onSearchChange = onSearchChange,
            onFilterChange = onFilterChange,
            onOpenSurah = onOpenSurah,
            onOpenMushafLastPage = onOpenMushafLastPage,
            onOpenMushafPage = onOpenMushafPage,
            onPlaySurahFromList = onPlaySurahFromList,
            onSelectReciter = onSelectReciter,
            onOpenReciterLibrary = onOpenReciterLibrary
        )
    }
}

@Composable
private fun SurahListView(
    state: QuranUiState,
    bookmark: QuranBookmark?,
    audioState: AudioPlayerState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onOpenSurah: (SurahSummary) -> Unit,
    onOpenMushafLastPage: () -> Unit,
    onOpenMushafPage: (Int) -> Unit,
    onPlaySurahFromList: (SurahSummary) -> Unit,
    onSelectReciter: (ReciterOption) -> Unit,
    onOpenReciterLibrary: () -> Unit
) {
    val islamic = LocalIslamicColors.current
    var localSearchQuery by remember { mutableStateOf(state.searchQuery) }
    LaunchedEffect(localSearchQuery) {
        delay(300L)
        if (localSearchQuery != state.searchQuery) {
            onSearchChange(localSearchQuery)
        }
    }

    val normalizedQuery = remember(state.searchQuery) {
        OfflineIslamicData.normalizeArabic(state.searchQuery)
    }
    val filteredSurahs = remember(state.surahs, normalizedQuery, state.revelationFilter) {
        state.surahs.filter { surah ->
            val matchRev = state.revelationFilter == "all" || surah.revelationType == state.revelationFilter
            val matchQuery = normalizedQuery.isEmpty() ||
                OfflineIslamicData.normalizeArabic(surah.name).contains(normalizedQuery) ||
                surah.englishName.contains(state.searchQuery, ignoreCase = true) ||
                surah.number.toString() == normalizedQuery
            matchRev && matchQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("quran_list_view")
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Authentic 604-Page Offline Mushaf Quick-Launch Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("open_offline_mushaf_card")
                .clickable(onClick = onOpenMushafLastPage),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(DeepGreen, EmeraldGreen)))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SoftGold.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, SoftGold.copy(alpha = 0.55f)),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = "فتح المصحف الشريف",
                                    tint = Color(0xFFF6DC97),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "المصحف الشريف (٦٠٤ صفحة)",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = AmiriFontFamily),
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            val subText = when {
                                state.isLoadingOfflineMushaf -> state.mushafDownloadProgress ?: "جاري تجهيز المصحف..."
                                state.isMushafCachedOffline -> "يعمل ١٠٠٪ بدون إنترنت • متابعة من صفحة ${toArabicIndicDigits(state.lastSavedMushafPage)}"
                                else -> "مصحف المدينة المنورة • حفظ أوفلاين عند الفتح"
                            }
                            Text(
                                text = subText,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFF6DC97),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (bookmark != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SoftGold,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .testTag("jump_bookmark_mushaf_chip")
                                .clickable { onOpenMushafPage(bookmark.pageNumber) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bookmark,
                                    contentDescription = "العلامة المرجعية",
                                    tint = Color(0xFF1A1405),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "ص ${toArabicIndicDigits(bookmark.pageNumber)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF1A1405)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Featured Popular Reciters Quick-Select Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = islamic.gold,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "قائمة أشهر القراء",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = islamic.goldSoft,
                border = BorderStroke(1.dp, islamic.gold.copy(alpha = 0.55f)),
                modifier = Modifier
                    .testTag("open_all_reciters_button")
                    .clickable(onClick = onOpenReciterLibrary)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "جميع القراء",
                        tint = islamic.goldText,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "جميع القراء",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = islamic.goldText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(OfflineIslamicData.reciters, key = { it.id }) { reciter ->
                val isSelected = audioState.selectedReciter.serverUrl == reciter.serverUrl ||
                    audioState.selectedReciter.id == reciter.id
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else islamic.border
                    ),
                    modifier = Modifier
                        .testTag("quick_reciter_${reciter.id}")
                        .clickable { onSelectReciter(reciter) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color(0xFFF6DC97),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = reciter.arabicName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = localSearchQuery,
            onValueChange = { localSearchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("surah_search_input"),
            placeholder = { Text("ابحث باسم السورة أو رقمها (مثال: الكهف، يس)...") },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = "بحث", tint = islamic.textMuted)
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = islamic.border
            )
        )

        Spacer(modifier = Modifier.height(10.dp))

        val filterOptions = listOf(
            "all" to "جميع السور (${state.surahs.size.takeIf { it > 0 } ?: 114})",
            "Meccan" to "مكية",
            "Medinan" to "مدنية"
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(filterOptions) { (key, label) ->
                FilterChip(
                    selected = state.revelationFilter == key,
                    onClick = { onFilterChange(key) },
                    label = { Text(label, fontWeight = FontWeight.Bold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when {
            state.isLoadingList -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("جاري تحميل فهرس السور...", color = islamic.textMuted)
                    }
                }
            }
            filteredSurahs.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("لا توجد سورة مطابقة لبحثك", color = islamic.textMuted)
                }
            }
            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 18.dp)
                ) {
                    items(filteredSurahs, key = { it.number }) { surah ->
                        val isPlayingThis = audioState.loadedSurahNumber == surah.number && audioState.isPlaying
                        val isBufferingThis = audioState.loadedSurahNumber == surah.number && audioState.isBuffering
                        val audioKey = PersistentOfflineStorage.surahAudioKey(audioState.selectedReciter.id, surah.number)
                        val isDownloadedOffline = state.downloadedSurahAudioKeys.contains(audioKey)
                        SurahListItem(
                            surah = surah,
                            isPlaying = isPlayingThis,
                            isBuffering = isBufferingThis,
                            isDownloadedOffline = isDownloadedOffline,
                            onClick = { onOpenSurah(surah) },
                            onPlayClick = { onPlaySurahFromList(surah) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SurahListItem(
    surah: SurahSummary,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isDownloadedOffline: Boolean = false,
    onClick: () -> Unit,
    onPlayClick: () -> Unit
) {
    val islamic = LocalIslamicColors.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("surah_item_${surah.number}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isPlaying) islamic.emeraldSoft else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(
            1.dp,
            if (isPlaying) MaterialTheme.colorScheme.primary else islamic.border
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(islamic.emeraldSoft)
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = surah.number.toString(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = surah.name,
                        fontFamily = AmiriFontFamily,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val pageLabel = if (surah.startPage > 0) " • ص ${toArabicIndicDigits(surah.startPage)}" else ""
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${if (surah.revelationType == "Meccan") "مكية" else "مدنية"} • ${surah.numberOfAyahs} آية$pageLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = islamic.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isDownloadedOffline) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF16A34A).copy(alpha = 0.14f),
                                modifier = Modifier.testTag("surah_offline_badge_${surah.number}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "تم تحميل السورة أوفلاين",
                                        tint = Color(0xFF16A34A),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "أوفلاين ✓",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF16A34A)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onPlayClick,
                    enabled = !isBuffering,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isPlaying) islamic.gold else islamic.emeraldSoft)
                        .testTag("surah_quick_play_${surah.number}")
                ) {
                    when {
                        isBuffering -> CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        isPlaying -> Icon(
                            imageVector = Icons.Default.Pause,
                            contentDescription = "إيقاف مؤقت",
                            tint = Color(0xFF1A1405),
                            modifier = Modifier.size(20.dp)
                        )
                        else -> Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "استماع للسورة",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "قراءة السورة",
                    tint = islamic.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
