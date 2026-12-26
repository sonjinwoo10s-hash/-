package com.example.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.alarm.AppPermissionsStatus
import com.example.alarm.PermissionsHelper
import com.example.data.local.OfflineIslamicData
import com.example.data.local.PersistentOfflineStorage
import com.example.ui.components.AboutCopyrightModal
import com.example.ui.components.AppUpdateOverlayHost
import com.example.ui.components.DarbBrandIconEmblem
import com.example.ui.components.DarbCalligraphyTitle
import com.example.ui.components.DarbLaunchSplashState
import com.example.ui.components.DarbWelcomeSplashOverlay
import com.example.ui.components.GlobalLocationModal
import com.example.ui.components.StickyQuranMiniPlayer
import com.example.ui.components.SurahDownloadConfirmDialog
import com.example.ui.screens.AzkarScreen
import com.example.ui.screens.FajrAlarmRingingScreen
import com.example.ui.screens.FajrAlarmSettingsModal
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.IslamicLibraryScreen
import com.example.ui.screens.MuezzinLibraryModal
import com.example.ui.screens.PrayerTrackerScreen
import com.example.ui.screens.QuranScreen
import com.example.ui.screens.ReciterLibraryModal
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepGreen
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalIslamicColors
import com.example.ui.theme.RafiqAlMuslimTheme
import com.example.ui.theme.SoftGold
import com.example.ui.vfx.LocalRoyalVfxState
import com.example.ui.vfx.PrayerAtmosphere
import com.example.ui.vfx.RoyalAtmosphericBackdrop
import com.example.ui.vfx.RoyalCrescentGlow
import com.example.ui.vfx.RoyalGoldenLightRays
import com.example.ui.vfx.RoyalMovingArabesqueOverlay
import com.example.ui.vfx.rememberRoyalVfxRuntimeState
import com.example.ui.vfx.royalGoldSweep
import com.example.ui.viewmodel.RafiqTab
import com.example.ui.viewmodel.RafiqViewModel
import kotlinx.coroutines.delay
import java.util.Calendar

@Composable
fun RafiqApp(viewModel: RafiqViewModel) {
    val darkMode by viewModel.darkMode.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val globalLocation by viewModel.globalLocation.collectAsStateWithLifecycle()
    val globalLocationModalOpen by viewModel.globalLocationModalOpen.collectAsStateWithLifecycle()
    val showCalculationMethodPickerInModal by viewModel.showCalculationMethodPickerInModal.collectAsStateWithLifecycle()
    val isDetectingLocation by viewModel.isDetectingLocation.collectAsStateWithLifecycle()
    val globalSearchResults by viewModel.globalSearchResults.collectAsStateWithLifecycle()
    val isSearchingLocations by viewModel.isSearchingLocations.collectAsStateWithLifecycle()
    val hijriDayOffset by viewModel.hijriDayOffset.collectAsStateWithLifecycle()
    val prayerLogStats by viewModel.prayerLogStats.collectAsStateWithLifecycle()
    val prayerTrackerOpen by viewModel.prayerTrackerOpen.collectAsStateWithLifecycle()
    val pendingQadaaItems by viewModel.pendingQadaaItems.collectAsStateWithLifecycle()
    val prayerLogRevision by viewModel.prayerLogRevision.collectAsStateWithLifecycle()
    val autoSilentEnabled by viewModel.autoSilentEnabled.collectAsStateWithLifecycle()
    val autoSilentAtIqama by viewModel.autoSilentAtIqama.collectAsStateWithLifecycle()
    val autoSilentDurationMinutes by viewModel.autoSilentDurationMinutes.collectAsStateWithLifecycle()
    val fridayKahfReminderEnabled by viewModel.fridayKahfReminderEnabled.collectAsStateWithLifecycle()
    val prayerState by viewModel.prayerState.collectAsStateWithLifecycle()
    val worshipTasks by viewModel.worshipTasks.collectAsStateWithLifecycle()
    val inspirationIdx by viewModel.inspirationIndex.collectAsStateWithLifecycle()
    val bookmark by viewModel.bookmark.collectAsStateWithLifecycle()
    val quranState by viewModel.quranState.collectAsStateWithLifecycle()
    val quranFontSize by viewModel.quranFontSize.collectAsStateWithLifecycle()
    val mushafPaperTheme by viewModel.mushafPaperTheme.collectAsStateWithLifecycle()
    val tajweedColorsEnabled by viewModel.tajweedColorsEnabled.collectAsStateWithLifecycle()
    val audioState by viewModel.audioState.collectAsStateWithLifecycle()
    val ayahAudioState by viewModel.ayahAudioState.collectAsStateWithLifecycle()
    val activeSurahNumber by viewModel.activeSurahNumber.collectAsStateWithLifecycle()
    val activeAyahNumber by viewModel.activeAyahNumber.collectAsStateWithLifecycle()
    val activeMushafPage by viewModel.activeMushafPage.collectAsStateWithLifecycle()
    val activeVerseKey by viewModel.activeVerseKey.collectAsStateWithLifecycle()
    val activeWordIndex by viewModel.activeWordIndex.collectAsStateWithLifecycle()
    val surahDownloadConfirm by viewModel.surahDownloadConfirm.collectAsStateWithLifecycle()
    val tafsirState by viewModel.tafsirState.collectAsStateWithLifecycle()
    val azkarState by viewModel.azkarState.collectAsStateWithLifecycle()
    val favoriteAzkarIds by viewModel.favoriteAzkarIds.collectAsStateWithLifecycle()
    val favoriteAzkarCategoryKeys by viewModel.favoriteAzkarCategoryKeys.collectAsStateWithLifecycle()
    val azkarFontSize by viewModel.azkarFontSize.collectAsStateWithLifecycle()
    val tasbihState by viewModel.tasbihState.collectAsStateWithLifecycle()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val coursesState by viewModel.coursesState.collectAsStateWithLifecycle()
    val favoriteCourseIds by viewModel.favoriteCourseIds.collectAsStateWithLifecycle()
    val hadithState by viewModel.hadithState.collectAsStateWithLifecycle()
    val favoriteHadithUids by viewModel.favoriteHadithUids.collectAsStateWithLifecycle()
    val hadithFontSize by viewModel.hadithFontSize.collectAsStateWithLifecycle()
    val lastHadithResume by viewModel.lastHadithResume.collectAsStateWithLifecycle()
    val toolsState by viewModel.toolsState.collectAsStateWithLifecycle()
    val allMuezzins by viewModel.allMuezzins.collectAsStateWithLifecycle()
    val activeDefaultMuezzin by viewModel.activeDefaultMuezzin.collectAsStateWithLifecycle()
    val defaultMuezzinId by viewModel.defaultMuezzinId.collectAsStateWithLifecycle()
    val fajrMuezzinId by viewModel.fajrMuezzinId.collectAsStateWithLifecycle()
    val useDedicatedFajrAdhan by viewModel.useDedicatedFajrAdhan.collectAsStateWithLifecycle()
    val perPrayerMuezzinEnabled by viewModel.perPrayerMuezzinEnabled.collectAsStateWithLifecycle()
    val perPrayerMuezzinIds by viewModel.perPrayerMuezzinIds.collectAsStateWithLifecycle()
    val favoriteMuezzinIds by viewModel.favoriteMuezzinIds.collectAsStateWithLifecycle()
    val adhanState by viewModel.adhanState.collectAsStateWithLifecycle()
    val muezzinLibraryOpen by viewModel.muezzinLibraryOpen.collectAsStateWithLifecycle()
    val reciterLibraryOpen by viewModel.reciterLibraryOpen.collectAsStateWithLifecycle()
    val apiReciters by viewModel.apiReciters.collectAsStateWithLifecycle()
    val isRecitersLoading by viewModel.isRecitersLoading.collectAsStateWithLifecycle()
    val recitersError by viewModel.recitersError.collectAsStateWithLifecycle()
    val fajrAlarmSettings by viewModel.fajrAlarmSettings.collectAsStateWithLifecycle()
    val fajrWakeupTime by viewModel.fajrWakeupTime.collectAsStateWithLifecycle()
    val fajrAlarmSettingsOpen by viewModel.fajrAlarmSettingsOpen.collectAsStateWithLifecycle()
    val fajrAlarmRinging by viewModel.fajrAlarmRinging.collectAsStateWithLifecycle()
    val prayerAlertsSettingsOpen by viewModel.prayerAlertsSettingsOpen.collectAsStateWithLifecycle()
    val prayerAlertsSettings by viewModel.prayerAlertsSettings.collectAsStateWithLifecycle()
    val alertSoundsCatalog by viewModel.alertSoundsCatalog.collectAsStateWithLifecycle()
    val isSyncingAlertSounds by viewModel.isSyncingAlertSounds.collectAsStateWithLifecycle()
    val cachedAlertSoundIds by viewModel.cachedAlertSoundIds.collectAsStateWithLifecycle()
    val downloadingAlertSoundIds by viewModel.downloadingAlertSoundIds.collectAsStateWithLifecycle()
    val countdownNotificationEnabled by viewModel.countdownNotificationEnabled.collectAsStateWithLifecycle()
    val adhanSilenceOnVolume by viewModel.adhanSilenceOnVolume.collectAsStateWithLifecycle()
    val adhanSilenceOnFlip by viewModel.adhanSilenceOnFlip.collectAsStateWithLifecycle()
    val isSyncingMuezzinRepo by viewModel.isSyncingMuezzinRepo.collectAsStateWithLifecycle()
    val muezzinRepoStatus by viewModel.muezzinRepoStatus.collectAsStateWithLifecycle()
    val muezzinRepoError by viewModel.muezzinRepoError.collectAsStateWithLifecycle()
    val cachedAdhanIds by viewModel.cachedAdhanIds.collectAsStateWithLifecycle()
    val downloadingMuezzinIds by viewModel.downloadingMuezzinIds.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val aboutCopyrightOpen by viewModel.aboutCopyrightOpen.collectAsStateWithLifecycle()
    val prayerTimeAdjustments by viewModel.prayerTimeAdjustments.collectAsStateWithLifecycle()
    val permissionsStatus by viewModel.permissionsStatus.collectAsStateWithLifecycle()
    val showReliabilityPrompt by viewModel.showReliabilityPrompt.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    // 5-second welcome splash shown strictly once per app launch/session
    var showLaunchSplash by remember {
        mutableStateOf(!DarbLaunchSplashState.hasCompletedThisSession && !fajrAlarmRinging)
    }

    LaunchedEffect(Unit) {
        if (showLaunchSplash) {
            delay(DarbLaunchSplashState.SPLASH_DURATION_MILLIS)
            DarbLaunchSplashState.hasCompletedThisSession = true
            showLaunchSplash = false
        }
    }

    LaunchedEffect(fajrAlarmRinging) {
        if (fajrAlarmRinging && showLaunchSplash) {
            DarbLaunchSplashState.hasCompletedThisSession = true
            showLaunchSplash = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    var fullQuranPlayerOpen by remember { mutableStateOf(false) }
    var salawatScreenOpen by remember { mutableStateOf(false) }
    var khatmaScreenOpen by remember { mutableStateOf(false) }
    var adhanVisualSettingsOpen by remember { mutableStateOf(false) }
    val salawatTrigger by com.example.MainActivity.openSalawatTrigger.collectAsStateWithLifecycle()
    LaunchedEffect(salawatTrigger) {
        if (salawatTrigger) {
            salawatScreenOpen = true
            com.example.MainActivity.consumeSalawatTrigger()
        }
    }

    val isFullScreenQuran = (selectedTab == RafiqTab.QURAN && quranState.isMushafOpen) ||
        (selectedTab == RafiqTab.LIBRARY && (libraryState.readerSession != null || coursesState.activeWebCourse != null))

    // Back press from secondary tabs returns to Home
    if (selectedTab != RafiqTab.HOME &&
        !quranState.isMushafOpen &&
        libraryState.readerSession == null &&
        coursesState.activeWebCourse == null &&
        hadithState.openBook == null &&
        azkarState.openCategoryKey == null &&
        !muezzinLibraryOpen &&
        !reciterLibraryOpen &&
        !fajrAlarmSettingsOpen &&
        !prayerAlertsSettingsOpen &&
        !globalLocationModalOpen &&
        !prayerTrackerOpen &&
        !fajrAlarmRinging &&
        !aboutCopyrightOpen &&
        !fullQuranPlayerOpen &&
        !salawatScreenOpen &&
        !khatmaScreenOpen &&
        !adhanVisualSettingsOpen
    ) {
        BackHandler { viewModel.selectTab(RafiqTab.HOME) }
    }

    val nextPrayerKey = remember(prayerState.prayers) {
        prayerState.prayers.firstOrNull { it.isNext }?.key
    }
    val prayerAtmosphere = remember(nextPrayerKey, prayerState.nextPrayerName) {
        PrayerAtmosphere.resolveFromPrayerTimes(
            nextPrayerKey = nextPrayerKey,
            nextPrayerName = prayerState.nextPrayerName,
            hourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        )
    }
    val vfxState = rememberRoyalVfxRuntimeState(atmosphere = prayerAtmosphere)

    CompositionLocalProvider(LocalRoyalVfxState provides vfxState) {
    RafiqAlMuslimTheme(darkTheme = darkMode) {
        val islamic = LocalIslamicColors.current

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val useNavigationRail = maxWidth >= 680.dp

            RoyalAtmosphericBackdrop(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    if (!isFullScreenQuran) {
                        RafiqTopBar(
                            darkMode = darkMode,
                            onToggleDarkMode = viewModel::toggleDarkMode
                        )
                    }
                },
                bottomBar = {
                    if (!isFullScreenQuran) {
                        val showStickyMiniPlayer = audioState.loadedSurahNumber != null
                        val miniPlayerAudioKey = audioState.loadedSurahNumber?.let {
                            PersistentOfflineStorage.surahAudioKey(audioState.selectedReciter.id, it)
                        }
                        val isMiniPlayerDownloaded = miniPlayerAudioKey != null &&
                            quranState.downloadedSurahAudioKeys.contains(miniPlayerAudioKey)
                        val isMiniPlayerDownloading = miniPlayerAudioKey != null &&
                            quranState.downloadingSurahAudioKeys.contains(miniPlayerAudioKey)
                        val miniPlayerDownloadProgress = miniPlayerAudioKey?.let {
                            quranState.downloadingSurahAudioProgress[it]
                        }
                        if (!useNavigationRail) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.background)
                            ) {
                                if (showStickyMiniPlayer) {
                                    StickyQuranMiniPlayer(
                                        audioState = audioState,
                                        onTogglePlay = viewModel::toggleMiniPlayerPlayPause,
                                        onPreviousSurah = viewModel::playPreviousSurah,
                                        onNextSurah = viewModel::playNextSurah,
                                        onSeek = viewModel::seekAudio,
                                        onSelectPlaybackSpeed = viewModel::setQuranPlaybackSpeed,
                                        onDownloadMp3 = viewModel::downloadCurrentSurahMp3,
                                        onOpenReciterLibrary = viewModel::openReciterLibrary,
                                        onDismiss = viewModel::dismissMiniPlayer,
                                        isCurrentSurahDownloaded = isMiniPlayerDownloaded,
                                        isCurrentSurahDownloading = isMiniPlayerDownloading,
                                        downloadProgress = miniPlayerDownloadProgress,
                                        onExpand = { fullQuranPlayerOpen = true }
                                    )
                                }
                                // Subtle metallic gold hairline separator above nav bar
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    AntiqueGold.copy(alpha = if (islamic.isDark) 0.42f else 0.28f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                    tonalElevation = 4.dp,
                                    modifier = Modifier.testTag("bottom_nav_bar")
                                ) {
                                    RafiqTab.entries.forEach { tab ->
                                        val selected = tab == selectedTab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(tab) },
                                            icon = {
                                                Box(contentAlignment = Alignment.Center) {
                                                    if (selected && vfxState.enableAtmosphere) {
                                                        RoyalCrescentGlow(
                                                            modifier = Modifier.size(34.dp),
                                                            glowColor = if (islamic.isDark) ChampagneGold else AntiqueGold,
                                                            maxAlpha = if (islamic.isDark) 0.30f else 0.18f
                                                        )
                                                    }
                                                    Icon(
                                                        imageVector = tabIcon(tab, selected),
                                                        contentDescription = tab.label
                                                    )
                                                }
                                            },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = if (islamic.isDark) ChampagneGold else MaterialTheme.colorScheme.primary,
                                                selectedTextColor = if (islamic.isDark) ChampagneGold else MaterialTheme.colorScheme.primary,
                                                indicatorColor = if (islamic.isDark) AntiqueGold.copy(alpha = 0.20f) else islamic.emeraldSoft,
                                                unselectedIconColor = islamic.textMuted,
                                                unselectedTextColor = islamic.textMuted
                                            ),
                                            modifier = Modifier.testTag("nav_tab_${tab.route}")
                                        )
                                    }
                                }
                            }
                        } else if (showStickyMiniPlayer) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                StickyQuranMiniPlayer(
                                    audioState = audioState,
                                    onTogglePlay = viewModel::toggleMiniPlayerPlayPause,
                                    onPreviousSurah = viewModel::playPreviousSurah,
                                    onNextSurah = viewModel::playNextSurah,
                                    onSeek = viewModel::seekAudio,
                                    onSelectPlaybackSpeed = viewModel::setQuranPlaybackSpeed,
                                    onDownloadMp3 = viewModel::downloadCurrentSurahMp3,
                                    onOpenReciterLibrary = viewModel::openReciterLibrary,
                                    onDismiss = viewModel::dismissMiniPlayer,
                                    modifier = Modifier.widthIn(max = 620.dp),
                                    isCurrentSurahDownloaded = isMiniPlayerDownloaded,
                                    isCurrentSurahDownloading = isMiniPlayerDownloading,
                                    downloadProgress = miniPlayerDownloadProgress,
                                    onExpand = { fullQuranPlayerOpen = true }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail && !isFullScreenQuran) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            RafiqTab.entries.forEach { tab ->
                                val selected = tab == selectedTab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (selected && vfxState.enableAtmosphere) {
                                                RoyalCrescentGlow(
                                                    modifier = Modifier.size(34.dp),
                                                    glowColor = if (islamic.isDark) ChampagneGold else AntiqueGold,
                                                    maxAlpha = if (islamic.isDark) 0.30f else 0.18f
                                                )
                                            }
                                            Icon(
                                                imageVector = tabIcon(tab, selected),
                                                contentDescription = tab.label
                                            )
                                        }
                                    },
                                    label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = if (islamic.isDark) ChampagneGold else MaterialTheme.colorScheme.primary,
                                        selectedTextColor = if (islamic.isDark) ChampagneGold else MaterialTheme.colorScheme.primary,
                                        indicatorColor = if (islamic.isDark) AntiqueGold.copy(alpha = 0.20f) else islamic.emeraldSoft
                                    )
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .widthIn(max = 640.dp)
                                .fillMaxWidth()
                        ) {
                            val dailyVerse = remember(inspirationIdx) { viewModel.currentDailyVerse() }
                            val dailyHadith = remember(inspirationIdx) { viewModel.currentDailyHadith() }

                            AnimatedContent(
                                targetState = selectedTab,
                                transitionSpec = {
                                    if (!vfxState.enableTransitions) {
                                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                    } else {
                                        val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                        (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                                            slideInHorizontally(
                                                animationSpec = tween(300, easing = FastOutSlowInEasing),
                                                initialOffsetX = { fullWidth -> dir * (fullWidth / 16) }
                                            ) +
                                            scaleIn(
                                                initialScale = 0.982f,
                                                animationSpec = tween(300, easing = FastOutSlowInEasing)
                                            )) togetherWith
                                            (fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                                                slideOutHorizontally(
                                                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                                                    targetOffsetX = { fullWidth -> -dir * (fullWidth / 24) }
                                                ))
                                    }
                                },
                                label = "royal_tab_transition"
                            ) { activeTab ->
                            when (activeTab) {
                                RafiqTab.HOME -> HomeScreen(
                                    globalLocation = globalLocation,
                                    hijriDayOffset = hijriDayOffset,
                                    maghribAdjustmentMinutes = prayerTimeAdjustments.globalMinutes +
                                        (prayerTimeAdjustments.perPrayerMinutes["Maghrib"] ?: 0),
                                    prayerState = prayerState,
                                    pendingQadaaCount = pendingQadaaItems.size,
                                    activeMuezzin = activeDefaultMuezzin,
                                    adhanState = adhanState,
                                    fajrAlarmSettings = fajrAlarmSettings,
                                    fajrWakeupTime = fajrWakeupTime,
                                    worshipTasks = worshipTasks,
                                    bookmark = bookmark,
                                    dailyVerse = dailyVerse,
                                    dailyHadith = dailyHadith,
                                    onOpenGlobalLocation = { viewModel.openGlobalLocationModal(includeMethodOverride = false) },
                                    onOpenPrayerTracker = viewModel::openPrayerTracker,
                                    onRefreshPrayers = viewModel::refreshPrayerTimes,
                                    onPrevPrayerDate = { viewModel.navigatePrayerDateByDays(-1) },
                                    onNextPrayerDate = { viewModel.navigatePrayerDateByDays(1) },
                                    onSelectPrayerDate = viewModel::selectPrayerDate,
                                    onReturnToTodayDate = viewModel::returnToTodayPrayerDate,
                                    onTogglePrayerPerformed = viewModel::togglePrayerPerformed,
                                    onToggleAdhanPreview = viewModel::toggleAdhanPreview,
                                    onOpenMuezzinLibrary = viewModel::openMuezzinLibrary,
                                    onOpenFajrAlarm = viewModel::openFajrAlarmSettings,
                                    onToggleTask = viewModel::toggleWorshipTask,
                                    onContinueReading = viewModel::openBookmarkedSurah,
                                    onRotateInspiration = viewModel::rotateInspiration,
                                    featuredCourse = coursesState.courses.firstOrNull { it.isFeatured },
                                    coursesCount = coursesState.courses.size,
                                    onOpenCourses = viewModel::openCoursesSection,
                                    onShowToast = viewModel::emitToast
                                )

                                RafiqTab.QURAN -> QuranScreen(
                                    state = quranState,
                                    fontSizeSp = quranFontSize,
                                    paperTheme = mushafPaperTheme,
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
                                    onSearchChange = viewModel::updateSurahSearch,
                                    onFilterChange = viewModel::updateRevelationFilter,
                                    onOpenSurah = { viewModel.openSurahReader(it) },
                                    onOpenMushafLastPage = viewModel::openMushafAtLastPage,
                                    onOpenMushafPage = viewModel::openMushafAtPage,
                                    onMushafPageChanged = viewModel::onMushafPageChanged,
                                    onRetryOfflineMushaf = { viewModel.ensureOfflineMushafLoaded(forceRetry = true) },
                                    onToggleMushafNightMode = viewModel::toggleMushafNightMode,
                                    onToggleTajweedColors = viewModel::toggleTajweedColors,
                                    onSaveMushafPageBookmark = viewModel::saveMushafPageBookmark,
                                    onPlaySingleAyahOnly = viewModel::playSinglePageAyahOnly,
                                    onPlayFromPageAyah = viewModel::playContinueFromPageAyah,
                                    onPlaySurahFromList = viewModel::playSurahFromList,
                                    onOpenReciterLibrary = viewModel::openReciterLibrary,
                                    onRetryReader = {
                                        quranState.activeSurah?.let { viewModel.openSurahReader(it) }
                                    },
                                    onCloseReader = viewModel::closeSurahReader,
                                    onFontSizeChange = viewModel::updateQuranFontSize,
                                    onSelectViewMode = viewModel::selectQuranViewMode,
                                    onSelectPaperTheme = viewModel::setMushafPaperTheme,
                                    onToggleFullScreenReading = viewModel::toggleFullScreenReading,
                                    onToggleAllTafsir = viewModel::toggleAllTafsir,
                                    onToggleAyahTafsir = viewModel::toggleSingleAyahTafsir,
                                    onSaveBookmark = viewModel::saveQuranBookmark,
                                    onToggleAudio = viewModel::toggleSurahAudio,
                                    onSelectReciter = viewModel::selectReciter,
                                    onSeekAudio = viewModel::seekAudio,
                                    onSelectPlaybackSpeed = viewModel::setQuranPlaybackSpeed,
                                    onToggleWordByWord = viewModel::setWordByWordHighlightEnabled,
                                    onSyncLatencyOffsetChange = viewModel::setSyncLatencyOffsetMs,
                                    onTapSeekWordOrAyah = viewModel::seekToWordOrAyahWhilePlaying,
                                    onDownloadMp3 = viewModel::downloadCurrentSurahMp3,
                                    onTogglePlaySingleAyah = viewModel::togglePlaySingleAyah,
                                    onStopSingleAyah = viewModel::stopSingleAyahAudio,
                                    onSelectAyahRepeatMode = viewModel::setAyahRepeatMode,
                                    onToggleAyahContinueReading = viewModel::setAyahContinueReading,
                                    onOpenAyahTafsir = { sNum, aNum -> viewModel.loadAyahTafsir(sNum, aNum) },
                                    onSelectTafsirBook = viewModel::selectTafsirBook,
                                    onRetryTafsir = viewModel::retryCurrentAyahTafsir,
                                    onDownloadTafsirBook = viewModel::downloadTafsirBookOffline,
                                    onShowToast = viewModel::emitToast
                                )

                                RafiqTab.AZKAR -> AzkarScreen(
                                    state = azkarState,
                                    tasbihState = tasbihState,
                                    favoriteAzkarIds = favoriteAzkarIds,
                                    favoriteCategoryKeys = favoriteAzkarCategoryKeys,
                                    azkarFontSizeSp = azkarFontSize,
                                    onSelectSubTab = viewModel::selectAzkarSubTab,
                                    onOpenCategory = viewModel::openHisnCategory,
                                    onCloseCategory = viewModel::closeHisnCategory,
                                    onToggleFavoriteCategory = viewModel::toggleFavoriteAzkarCategory,
                                    onSelectPostPrayerMode = viewModel::selectPostPrayerMode,
                                    onSearchChange = viewModel::updateAzkarSearch,
                                    onFavoritesSearchChange = viewModel::updateAzkarFavoritesSearch,
                                    onToggleFavorite = viewModel::toggleFavoriteZikr,
                                    onFontSizeChange = viewModel::updateAzkarFontSize,
                                    onDecrementZikr = viewModel::decrementZikr,
                                    onResetSingleZikr = viewModel::resetSingleZikr,
                                    onResetCategory = viewModel::resetCurrentAzkarCategory,
                                    onResetFavorites = viewModel::resetFavoriteAzkar,
                                    onIncrementTasbih = viewModel::incrementTasbih,
                                    onSetTasbihPhrase = viewModel::setTasbihPhrase,
                                    onSetTasbihTarget = viewModel::setTasbihTarget,
                                    onResetTasbihCurrent = viewModel::resetTasbihCurrent,
                                    onResetTasbihLifetime = viewModel::resetTasbihLifetime,
                                    onShowToast = viewModel::emitToast
                                )

                                RafiqTab.LIBRARY -> IslamicLibraryScreen(
                                    state = libraryState,
                                    hadithState = hadithState,
                                    darkMode = darkMode,
                                    favoriteHadithUids = favoriteHadithUids,
                                    hadithFontSizeSp = hadithFontSize,
                                    lastHadithResume = lastHadithResume,
                                    onSelectTopTab = viewModel::selectLibraryTopTab,
                                    onSearchChange = viewModel::updateLibrarySearch,
                                    onSelectCategory = viewModel::selectLibraryCategory,
                                    onRefreshCatalog = { viewModel.refreshLibraryCatalog(silent = false) },
                                    onReadOnline = viewModel::openLibraryBookOnline,
                                    onOpenInNativePreview = viewModel::openLibraryBookInNativeCachePreview,
                                    onOpenOffline = viewModel::openLibraryBookOffline,
                                    onRequestDownload = viewModel::requestDownloadLibraryBook,
                                    onSaveCachedToOffline = viewModel::saveCachedLibraryBookToOffline,
                                    onDismissDownloadConfirm = viewModel::dismissLibraryDownloadConfirm,
                                    onConfirmDownload = viewModel::confirmDownloadLibraryBook,
                                    onCancelDownload = viewModel::cancelLibraryDownload,
                                    onCancelOnlinePreview = viewModel::cancelLibraryOnlinePreview,
                                    onRequestDelete = viewModel::requestDeleteLibraryBook,
                                    onDismissDeleteConfirm = viewModel::dismissDeleteLibraryBook,
                                    onConfirmDelete = viewModel::confirmDeleteLibraryBook,
                                    onCloseReader = viewModel::closeLibraryBookReader,
                                    onSaveLastPage = viewModel::saveLibraryBookLastPage,
                                    onToggleBookmark = viewModel::toggleLibraryBookBookmark,
                                    onSelectHadithSubTab = viewModel::selectHadithSubTab,
                                    onRefreshHadithCatalog = { viewModel.refreshHadithCatalog(silent = false) },
                                    onOpenHadithBook = viewModel::openHadithBook,
                                    onCloseHadithBook = viewModel::closeHadithBook,
                                    onSelectHadithSection = viewModel::selectHadithSection,
                                    onSetHadithShowAllMode = viewModel::setHadithShowAllMode,
                                    onSaveHadithScrollIndex = viewModel::saveHadithScrollIndex,
                                    onDownloadHadithBook = { viewModel.downloadHadithBookOffline(it) },
                                    onDeleteHadithBook = viewModel::deleteHadithBookOffline,
                                    onHadithSearchChange = viewModel::updateHadithSearch,
                                    onHadithFavoritesSearchChange = viewModel::updateHadithFavoritesSearch,
                                    onToggleHadithFontFamily = viewModel::toggleHadithFontFamily,
                                    onToggleHadithExplanation = viewModel::toggleHadithExplanation,
                                    onToggleFavoriteHadith = viewModel::toggleFavoriteHadith,
                                    onHadithFontSizeChange = viewModel::updateHadithFontSize,
                                    onLoadMoreHadiths = viewModel::loadMoreHadiths,
                                    coursesState = coursesState,
                                    favoriteCourseIds = favoriteCourseIds,
                                    onCourseSearchChange = viewModel::updateCourseSearch,
                                    onSelectCourseFilter = viewModel::selectCourseFilter,
                                    onRefreshCourses = { viewModel.refreshCourses(silent = false) },
                                    onOpenCourse = viewModel::openCourseInAppWebView,
                                    onCloseCourseWebView = viewModel::closeCourseWebView,
                                    onToggleFavoriteCourse = viewModel::toggleFavoriteCourse,
                                    onShowToast = viewModel::emitToast
                                )

                                RafiqTab.TOOLS -> ToolsScreen(
                                    state = toolsState,
                                    globalLocation = globalLocation,
                                    prayerLogStats = prayerLogStats,
                                    hijriDayOffset = hijriDayOffset,
                                    prayerTimeAdjustments = prayerTimeAdjustments,
                                    permissionsStatus = permissionsStatus,
                                    activeMuezzin = activeDefaultMuezzin,
                                    fajrAlarmSettings = fajrAlarmSettings,
                                    fajrWakeupTime = fajrWakeupTime,
                                    darkMode = darkMode,
                                    adhanSilenceOnVolume = adhanSilenceOnVolume,
                                    adhanSilenceOnFlip = adhanSilenceOnFlip,
                                    isCheckingAppUpdate = appUpdateState.isChecking,
                                    onOpenGlobalLocationSettings = { viewModel.openGlobalLocationModal(includeMethodOverride = true) },
                                    onSelectHijriDayOffset = viewModel::setHijriDayOffset,
                                    onSetGlobalPrayerTimeAdjustment = viewModel::setGlobalPrayerTimeAdjustment,
                                    onSetPerPrayerTimeAdjustment = viewModel::setPerPrayerTimeAdjustment,
                                    onResetPrayerTimeAdjustments = viewModel::resetPrayerTimeAdjustments,
                                    onOpenMuezzinLibrary = viewModel::openMuezzinLibrary,
                                    onOpenFajrAlarm = viewModel::openFajrAlarmSettings,
                                    onOpenPrayerAlertsSettings = viewModel::openPrayerAlertsSettings,
                                    onOpenPrayerTracker = viewModel::openPrayerTracker,
                                    coursesCount = coursesState.courses.size,
                                    onOpenCourses = viewModel::openCoursesSection,
                                    onOpenKhatma = { khatmaScreenOpen = true },
                                    onOpenSalawat = { salawatScreenOpen = true },
                                    onOpenAdhanVisualSettings = { adhanVisualSettingsOpen = true },
                                    onExportPrayerBackupJson = viewModel::exportPrayerBackupJson,
                                    onImportPrayerBackupJson = viewModel::importPrayerBackupJson,
                                    onGpsLocation = viewModel::onGpsLocationDetected,
                                    onHeadingChanged = viewModel::updateDeviceHeading,
                                    onToggleCompassSensor = viewModel::setCompassSensorEnabled,
                                    onToggleGuide = viewModel::toggleGuideAccordion,
                                    onToggleDarkMode = viewModel::toggleDarkMode,
                                    onToggleAdhanSilenceOnVolume = viewModel::setAdhanSilenceOnVolume,
                                    onToggleAdhanSilenceOnFlip = viewModel::setAdhanSilenceOnFlip,
                                    onCheckForAppUpdate = { viewModel.checkForAppUpdate(manual = true) },
                                    onOpenAboutCopyright = viewModel::openAboutCopyright,
                                    onResetTracker = viewModel::resetTodayTracker,
                                    onShowToast = viewModel::emitToast
                                )
                            }
                            }
                        }
                    }
                }
            }
            }

            if (muezzinLibraryOpen) {
                MuezzinLibraryModal(
                    allMuezzins = allMuezzins,
                    defaultMuezzinId = defaultMuezzinId,
                    fajrMuezzinId = fajrMuezzinId,
                    useDedicatedFajrAdhan = useDedicatedFajrAdhan,
                    perPrayerMuezzinEnabled = perPrayerMuezzinEnabled,
                    perPrayerMuezzinIds = perPrayerMuezzinIds,
                    favoriteIds = favoriteMuezzinIds,
                    adhanState = adhanState,
                    isSyncingRepo = isSyncingMuezzinRepo,
                    repoStatusMessage = muezzinRepoStatus,
                    repoSyncError = muezzinRepoError,
                    cachedAdhanIds = cachedAdhanIds,
                    downloadingMuezzinIds = downloadingMuezzinIds,
                    onClose = viewModel::closeMuezzinLibrary,
                    onSyncRepo = { viewModel.syncMuezzinRepo(isAutoFirstLaunch = false) },
                    onTogglePreview = viewModel::toggleAdhanPreview,
                    onSwitchFallbackStream = viewModel::switchAdhanFallbackStream,
                    onRetryAdhan = viewModel::retryAdhanPreview,
                    onToggleFavorite = viewModel::toggleFavoriteMuezzin,
                    onSetDefaultMuezzin = viewModel::setDefaultMuezzin,
                    onSetFajrMuezzin = viewModel::setFajrMuezzin,
                    onToggleDedicatedFajr = viewModel::setUseDedicatedFajrAdhan,
                    onTogglePerPrayerMuezzin = viewModel::setPerPrayerMuezzinEnabled,
                    onSetMuezzinForPrayer = viewModel::setMuezzinForPrayer,
                    onAddCustomFromUrl = viewModel::addCustomMuezzinFromUrl,
                    onAddCustomFromFile = viewModel::addCustomMuezzinFromFile,
                    onOverrideAudioWithUrl = viewModel::overrideMuezzinAudioWithUrl,
                    onOverrideAudioWithFile = viewModel::overrideMuezzinAudioWithFile,
                    onResetAudioToDefault = viewModel::resetMuezzinAudioToDefault,
                    onDeleteCustomMuezzin = viewModel::deleteCustomMuezzin
                )
            }

            if (reciterLibraryOpen) {
                ReciterLibraryModal(
                    featuredReciters = OfflineIslamicData.reciters,
                    apiReciters = apiReciters,
                    selectedReciter = audioState.selectedReciter,
                    isLoading = isRecitersLoading,
                    errorMessage = recitersError,
                    onClose = viewModel::closeReciterLibrary,
                    onRetryFetch = { viewModel.loadApiReciters(forceRefresh = true) },
                    onSelectReciter = viewModel::selectReciter
                )
            }

            if (fajrAlarmSettingsOpen) {
                FajrAlarmSettingsModal(
                    settings = fajrAlarmSettings,
                    wakeupTime = fajrWakeupTime,
                    onClose = viewModel::closeFajrAlarmSettings,
                    onUpdateSettings = viewModel::updateFajrAlarmSettings,
                    onTestAlarmNow = { viewModel.triggerFajrAlarmNow(isTest = true) },
                    onShowToast = viewModel::emitToast
                )
            }

            if (prayerAlertsSettingsOpen) {
                com.example.ui.screens.PrayerAlertsSettingsModal(
                    settings = prayerAlertsSettings,
                    alertSoundsCatalog = alertSoundsCatalog,
                    isSyncingSounds = isSyncingAlertSounds,
                    cachedAlertIds = cachedAlertSoundIds,
                    downloadingAlertIds = downloadingAlertSoundIds,
                    adhanState = adhanState,
                    autoSilentEnabled = autoSilentEnabled,
                    autoSilentAtIqama = autoSilentAtIqama,
                    autoSilentDurationMinutes = autoSilentDurationMinutes,
                    countdownNotificationEnabled = countdownNotificationEnabled,
                    fridayKahfReminderEnabled = fridayKahfReminderEnabled,
                    onClose = viewModel::closePrayerAlertsSettings,
                    onTogglePreAdhan = viewModel::setPreAdhanEnabled,
                    onSelectPreAdhanMinutes = viewModel::setPreAdhanMinutes,
                    onSelectPreAdhanSound = viewModel::selectPreAdhanSound,
                    onToggleIqama = viewModel::setIqamaEnabled,
                    onChangeIqamaMinutes = viewModel::setIqamaMinutesForPrayer,
                    onResetIqamaDefaults = viewModel::resetIqamaMinutesToDefaults,
                    onSelectIqamaSound = viewModel::selectIqamaSound,
                    onSyncSounds = { viewModel.syncAlertSoundsCatalog(manual = true) },
                    onDownloadSoundOffline = { sound -> viewModel.downloadAlertSoundOffline(sound, silent = false) },
                    onTogglePreviewSound = viewModel::toggleAlertSoundPreview,
                    onToggleAutoSilent = viewModel::setAutoSilentEnabled,
                    onToggleAutoSilentAtIqama = viewModel::setAutoSilentAtIqama,
                    onSelectAutoSilentDuration = viewModel::setAutoSilentDurationMinutes,
                    onToggleCountdownNotification = viewModel::setCountdownNotificationEnabled,
                    onToggleFridayKahfReminder = viewModel::setFridayKahfReminderEnabled,
                    onShowToast = viewModel::emitToast
                )
            }

            if (globalLocationModalOpen) {
                GlobalLocationModal(
                    currentLocation = globalLocation,
                    isDetectingLocation = isDetectingLocation,
                    searchResults = globalSearchResults,
                    isSearching = isSearchingLocations,
                    showCalculationMethodSection = showCalculationMethodPickerInModal,
                    onGpsDetected = viewModel::onGlobalGpsDetected,
                    onSearchQueryChanged = viewModel::searchGlobalLocations,
                    onSelectSearchResult = viewModel::selectGlobalSearchResult,
                    onSelectCalculationMethod = viewModel::setManualCalculationMethod,
                    onShowToast = viewModel::emitToast,
                    onDismiss = viewModel::closeGlobalLocationModal
                )
            }

            if (prayerTrackerOpen) {
                PrayerTrackerScreen(
                    stats = prayerLogStats,
                    pendingQadaaItems = pendingQadaaItems,
                    logRevision = prayerLogRevision,
                    lockedTodayPrayerKeys = prayerState.lockedTodayPrayerKeys,
                    onTogglePrayerForDate = viewModel::togglePrayerPerformedForDate,
                    onMarkQadaaDone = viewModel::markQadaaDone,
                    onToggleSunnahHabit = viewModel::toggleSunnahHabitForDate,
                    onClose = viewModel::closePrayerTracker
                )
            }

            if (aboutCopyrightOpen) {
                AboutCopyrightModal(
                    onClose = viewModel::closeAboutCopyright,
                    onShowToast = viewModel::emitToast
                )
            }

            surahDownloadConfirm?.let { confirmState ->
                SurahDownloadConfirmDialog(
                    state = confirmState,
                    onConfirm = viewModel::confirmSurahDownload,
                    onDismiss = viewModel::dismissSurahDownloadConfirm
                )
            }

            // TOPMOST Z-LAYER: Full-Screen Inescapable Smart Fajr Alarm Ringing Overlay
            if (fajrAlarmRinging) {
                FajrAlarmRingingScreen(
                    settings = fajrAlarmSettings,
                    onChallengeSolved = viewModel::dismissFajrAlarmAfterChallenge
                )
            }

            // In-App Direct Auto-Update Dialogs (deferred until 5-second welcome splash finishes)
            if (!showLaunchSplash) {
                AppUpdateOverlayHost(
                    state = appUpdateState,
                    onStartDownload = viewModel::startAppUpdateDownload,
                    onRetryCheck = { viewModel.checkForAppUpdate(manual = true) },
                    onCancelDownload = viewModel::cancelAppUpdateDownload,
                    onDismiss = viewModel::dismissAppUpdateDialog,
                    onInstallReadyApk = viewModel::installDownloadedApk,
                    onPermissionRequired = viewModel::markInstallPermissionRequired,
                    onShowToast = viewModel::emitToast
                )
            }

            // One-time startup Adhan Reliability Prompt if Battery Optimization or Exact Alarms need granting
            if (!showLaunchSplash && showReliabilityPrompt && !permissionsStatus.adhanReliabilityReady && !fajrAlarmRinging) {
                AdhanReliabilityStartupDialog(
                    status = permissionsStatus,
                    onDisableBatteryOptimization = {
                        PermissionsHelper.openIgnoreBatteryOptimizationSettings(context)
                    },
                    onGrantExactAlarms = {
                        PermissionsHelper.openExactAlarmSettings(context)
                    },
                    onDismiss = viewModel::dismissReliabilityPrompt
                )
            }

            // Quranify-style Full-Screen Quran Player Sheet
            val fullPlayerAudioKey = audioState.loadedSurahNumber?.let {
                PersistentOfflineStorage.surahAudioKey(audioState.selectedReciter.id, it)
            }
            com.example.ui.components.QuranFullPlayerSheet(
                visible = fullQuranPlayerOpen,
                audioState = audioState,
                onDismiss = { fullQuranPlayerOpen = false },
                onTogglePlay = viewModel::toggleMiniPlayerPlayPause,
                onPreviousSurah = viewModel::playPreviousSurah,
                onNextSurah = viewModel::playNextSurah,
                onSeekByMs = { delta -> com.example.service.QuranMediaEngine.surahPlayer.seekByMs(delta) },
                onSeekFraction = viewModel::seekAudio,
                onSelectPlaybackSpeed = viewModel::setQuranPlaybackSpeed,
                onCycleRepeatMode = { com.example.service.QuranMediaEngine.surahPlayer.cycleRepeatMode() },
                onSetSleepTimerMinutes = { mins -> com.example.service.QuranMediaEngine.surahPlayer.setSleepTimerMinutes(mins) },
                onDownloadMp3 = viewModel::downloadCurrentSurahMp3,
                onOpenReciterLibrary = {
                    fullQuranPlayerOpen = false
                    viewModel.openReciterLibrary()
                },
                isCurrentSurahDownloaded = fullPlayerAudioKey != null && quranState.downloadedSurahAudioKeys.contains(fullPlayerAudioKey),
                isCurrentSurahDownloading = fullPlayerAudioKey != null && quranState.downloadingSurahAudioKeys.contains(fullPlayerAudioKey),
                downloadProgress = fullPlayerAudioKey?.let { quranState.downloadingSurahAudioProgress[it] }
            )

            // Smart Salawat Reminders Screen
            if (salawatScreenOpen) {
                com.example.ui.screens.SalawatScreen(
                    onClose = { salawatScreenOpen = false },
                    onShowToast = viewModel::emitToast
                )
            }

            // Complete Quran Khatma Planner Screen
            if (khatmaScreenOpen) {
                com.example.ui.screens.KhatmaScreen(
                    onClose = { khatmaScreenOpen = false },
                    onOpenMushafPage = { page ->
                        khatmaScreenOpen = false
                        viewModel.selectTab(RafiqTab.QURAN)
                        viewModel.openMushafAtPage(page)
                    },
                    onShowToast = viewModel::emitToast
                )
            }

            // Adhan Popup & Video Background Settings Modal
            if (adhanVisualSettingsOpen) {
                com.example.ui.screens.AdhanVisualSettingsModal(
                    activeMuezzinName = activeDefaultMuezzin.name,
                    onClose = { adhanVisualSettingsOpen = false },
                    onSaved = { viewModel.emitToast("تم حفظ إعدادات شاشة الأذان ✓") }
                )
            }

            // Global Snackbar overlay placed above full-screen modals so feedback is always visible
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )

            // 5-Second Full-Screen Welcome Splash Overlay (shown strictly once per app launch)
            DarbWelcomeSplashOverlay(
                visible = showLaunchSplash,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
    }
}

@Composable
private fun AdhanReliabilityStartupDialog(
    status: AppPermissionsStatus,
    onDisableBatteryOptimization: () -> Unit,
    onGrantExactAlarms: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "ضمان رنين الأذان في وقته بالثانية",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "حتى يعمل الأذان بدقة في الليل أو بعد إغلاق التطبيق من التطبيقات الحديثة، يُنصح بتفعيل الإذن التالي:",
                    style = MaterialTheme.typography.bodySmall
                )
                if (!status.batteryOptimizationIgnored) {
                    Button(
                        onClick = onDisableBatteryOptimization,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("startup_dialog_battery_opt_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.BatteryChargingFull,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("إلغاء تحسين البطارية", fontWeight = FontWeight.Bold)
                    }
                }
                if (!status.exactAlarmsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    OutlinedButton(
                        onClick = onGrantExactAlarms,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("startup_dialog_exact_alarm_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Alarm,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تفعيل المنبهات الدقيقة", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("startup_dialog_reliability_later_button")
            ) {
                Text("لاحقاً", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun RafiqTopBar(
    darkMode: Boolean,
    onToggleDarkMode: () -> Unit
) {
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "صباح الخير، بارك الله في يومك"
            hour < 17 -> "طاب يومك بذكر الله وطاعته"
            else -> "مساء الخير، لا تنسَ أذكار المساء"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(
                    listOf(
                        com.example.ui.theme.ObsidianBlack,
                        com.example.ui.theme.RoyalDarkGreen,
                        EmeraldGreen
                    )
                )
            )
            .royalGoldSweep(alpha = 0.08f, durationMillis = 8200)
            .statusBarsPadding()
    ) {
        RoyalMovingArabesqueOverlay(
            modifier = Modifier.matchParentSize(),
            color = ChampagneGold,
            alpha = 0.05f,
            cellSizeDp = 48.dp
        )
        RoyalGoldenLightRays(
            modifier = Modifier.matchParentSize(),
            intensity = 0.55f
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center) {
                    RoyalCrescentGlow(
                        modifier = Modifier.size(58.dp),
                        glowColor = ChampagneGold,
                        maxAlpha = 0.24f
                    )
                    DarbBrandIconEmblem(
                        size = 44.dp,
                        cornerRadius = 13.dp,
                        borderWidth = 1.2.dp
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    DarbCalligraphyTitle(fontSize = 25.sp)
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.84f)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
            ) {
                IconButton(
                    onClick = onToggleDarkMode,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("top_dark_mode_toggle")
                ) {
                    Icon(
                        imageVector = if (darkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = "تبديل الوضع الليلي",
                        tint = if (darkMode) Color(0xFFF4D88B) else Color.White
                    )
                }
            }
        }
    }
}

private fun tabIcon(tab: RafiqTab, selected: Boolean): ImageVector = when (tab) {
    RafiqTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
    RafiqTab.QURAN -> if (selected) Icons.AutoMirrored.Filled.MenuBook else Icons.AutoMirrored.Outlined.MenuBook
    RafiqTab.AZKAR -> if (selected) Icons.Filled.Schedule else Icons.Outlined.Schedule
    RafiqTab.LIBRARY -> if (selected) Icons.Filled.LocalLibrary else Icons.Outlined.LocalLibrary
    RafiqTab.TOOLS -> if (selected) Icons.Filled.Explore else Icons.Outlined.Explore
}
