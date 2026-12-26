package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.alarm.SalawatAlarmScheduler
import com.example.data.local.SalawatStore
import com.example.data.model.SalawatSettings
import com.example.data.model.VerifiedSalawatLibrary
import com.example.ui.components.RoyalBadgePill
import com.example.ui.components.RoyalGoldFrameCard
import com.example.ui.components.RoyalHeroBanner
import com.example.ui.components.RoyalSectionHeader
import com.example.ui.components.performKeyTapHaptic
import com.example.ui.components.royalGoldBrush
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.LocalIslamicColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalDarkGreen
import com.example.ui.vfx.RoyalCelebrationBurst
import com.example.ui.vfx.royal3dPressTilt
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SalawatScreen(
    onClose: () -> Unit,
    onShowToast: (String) -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val view = LocalView.current
    val islamic = LocalIslamicColors.current
    var settings by remember { mutableStateOf(SalawatStore.load(context)) }
    var history by remember { mutableStateOf(SalawatStore.loadHistory(context)) }
    var tasbeehBurstKey by remember { mutableIntStateOf(0) }
    val tasbeehInteraction = remember { MutableInteractionSource() }
    val activePhrase = remember(settings.selectedPhraseId) {
        VerifiedSalawatLibrary.byId(settings.selectedPhraseId)
    }

    fun updateSettings(block: (SalawatSettings) -> SalawatSettings) {
        val next = block(settings)
        settings = next
        SalawatStore.save(context, next)
        if (next.enabled) {
            SalawatAlarmScheduler.scheduleNext(context)
        } else {
            SalawatAlarmScheduler.cancel(context)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("salawat_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(ObsidianBlack, RoyalDarkGreen)))
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("close_salawat_screen")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = ChampagneGold)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "الصلاة على النبي ﷺ",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "تذكير ذكي موفّر للبطارية وعداد مبارك",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                        }
                    }
                    RoyalBadgePill(
                        text = "اليوم ${settings.todaySentCount}/${settings.maxPerDay}",
                        containerColor = AntiqueGold.copy(alpha = 0.22f),
                        contentColor = ChampagneGold
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero banner with interactive Salawat counter
                item {
                    RoyalHeroBanner(
                        drawableRes = R.drawable.img_royal_crescent_arch,
                        contentDescription = "الصلاة على النبي صلى الله عليه وسلم",
                        height = 200.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "إِنَّ اللَّهَ وَمَلَائِكَتَهُ يُصَلُّونَ عَلَى النَّبِيِّ",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 20.sp
                                ),
                                color = ChampagneGold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = activePhrase.textArabic,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AmiriFontFamily),
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                maxLines = 3
                            )
                            Box(contentAlignment = Alignment.Center) {
                                RoyalCelebrationBurst(
                                    triggerKey = tasbeehBurstKey,
                                    modifier = Modifier.size(168.dp)
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = AntiqueGold,
                                    shadowElevation = 6.dp,
                                    modifier = Modifier
                                        .testTag("salawat_tasbeeh_button")
                                        .royal3dPressTilt(interactionSource = tasbeehInteraction)
                                        .clickable(
                                            interactionSource = tasbeehInteraction,
                                            indication = androidx.compose.material3.ripple(color = ChampagneGold.copy(alpha = 0.55f))
                                        ) {
                                            performKeyTapHaptic(view)
                                            settings = SalawatStore.incrementUserCounter(context, 1)
                                            tasbeehBurstKey++
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.Favorite, contentDescription = null, tint = ObsidianBlack, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "صلِّ على النبي ﷺ  (${settings.userCounter})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ObsidianBlack
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Counter reset row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "إجمالي التذكيرات المرسلة: ${settings.totalSentCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = islamic.textMuted
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = islamic.goldSoft,
                            modifier = Modifier.clickable {
                                settings = SalawatStore.resetUserCounter(context)
                                onShowToast("تم تصفير عداد الصلاة على النبي ﷺ")
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = islamic.goldText, modifier = Modifier.size(14.dp))
                                Text("تصفير العداد", style = MaterialTheme.typography.labelSmall, color = islamic.goldText, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Reminder Settings Card
                item {
                    RoyalGoldFrameCard(showPatternOverlay = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(islamic.goldSoft, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = islamic.goldText)
                                }
                                Column {
                                    Text(
                                        text = "تفعيل التذكير الذكي التلقائي",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (settings.enabled) "يعمل كل ${settings.intervalMinutes} دقيقة مع إعادة الجدولة بعد إعادة التشغيل" else "متوقف حالياً",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = islamic.textMuted
                                    )
                                }
                            }
                            Switch(
                                checked = settings.enabled,
                                onCheckedChange = { checked ->
                                    updateSettings { it.copy(enabled = checked) }
                                    onShowToast(if (checked) "تم تفعيل تذكير الصلاة على النبي ﷺ" else "تم إيقاف التذكير")
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text("الفاصل الزمني للتذكير:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf(30 to "30 د", 60 to "ساعة", 120 to "ساعتان", 180 to "3 ساعات", 360 to "6 ساعات")) { (mins, label) ->
                                val selected = settings.intervalMinutes == mins
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) AntiqueGold else islamic.cardAlt,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clickable { updateSettings { it.copy(intervalMinutes = mins) } }
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) ObsidianBlack else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "ساعات الهدوء (لا تُرسل فيها إشعارات): من ${settings.quietStartHour}:00 حتى ${settings.quietEndHour}:00",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                (23 to 6) to "ليلاً (11م - 6ص)",
                                (22 to 7) to "(10م - 7ص)",
                                (0 to 0) to "بدون هدوء"
                            ).forEach { (pair, label) ->
                                val selected = settings.quietStartHour == pair.first && settings.quietEndHour == pair.second
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) RoyalDarkGreen else islamic.cardAlt,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { updateSettings { it.copy(quietStartHour = pair.first, quietEndHour = pair.second) } }
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) ChampagneGold else MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text("الحد الأقصى للتذكيرات يومياً: ${settings.maxPerDay}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(6, 12, 18, 24).forEach { cap ->
                                val selected = settings.maxPerDay == cap
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) AntiqueGold else islamic.cardAlt,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { updateSettings { it.copy(maxPerDay = cap) } }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "$cap / يوم",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) ObsidianBlack else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Day-of-week active selector
                item {
                    RoyalGoldFrameCard {
                        Text("أيام التذكير المفعّلة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        val dayPairs = listOf(
                            java.util.Calendar.SUNDAY to "ح",
                            java.util.Calendar.MONDAY to "ن",
                            java.util.Calendar.TUESDAY to "ث",
                            java.util.Calendar.WEDNESDAY to "ر",
                            java.util.Calendar.THURSDAY to "خ",
                            java.util.Calendar.FRIDAY to "ج",
                            java.util.Calendar.SATURDAY to "س"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            dayPairs.forEach { (dow, shortLabel) ->
                                val active = dow in settings.activeDaysOfWeek
                                Surface(
                                    shape = CircleShape,
                                    color = if (active) AntiqueGold else islamic.cardAlt,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable {
                                            val updated = settings.activeDaysOfWeek.toMutableSet()
                                            if (active && updated.size > 1) updated.remove(dow) else updated.add(dow)
                                            updateSettings { it.copy(activeDaysOfWeek = updated) }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = shortLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (active) ObsidianBlack else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "ملاحظة: يعتمد التشغيل بالخلفية وعند قفل الشاشة على قيود البطارية وإذن الإشعارات في نظام أندرويد.",
                            style = MaterialTheme.typography.labelSmall,
                            color = islamic.textMuted
                        )
                    }
                }

                // Audio Library Section ("مكتبة أصوات الصلاة على النبي ﷺ")
                item {
                    SalawatAudioLibrarySection(onShowToast = onShowToast)
                }

                // Phrase Selector
                item {
                    RoyalSectionHeader(
                        title = "صيغ الصلاة على النبي ﷺ الموثّقة",
                        subtitle = "اختر الصيغة المفضّلة للتذكير اليومي"
                    )
                }

                items(VerifiedSalawatLibrary.phrases, key = { it.id }) { phrase ->
                    val selected = settings.selectedPhraseId == phrase.id
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) islamic.emeraldSoft else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(if (selected) 1.6.dp else 1.dp, royalGoldBrush(if (selected) 0.8f else 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { updateSettings { it.copy(selectedPhraseId = phrase.id) } }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(phrase.titleArabic, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (selected) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "محددة", tint = AntiqueGold, modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = phrase.textArabic,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AmiriFontFamily, lineHeight = 28.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "المصدر: ${phrase.sourceArabic}",
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.goldText
                            )
                        }
                    }
                }

                // Reminder History
                if (history.isNotEmpty()) {
                    item {
                        RoyalSectionHeader(
                            title = "سجل التذكيرات الأخيرة",
                            icon = Icons.Default.History
                        )
                    }
                    items(history.take(8)) { entry ->
                        val dateText = SimpleDateFormat("dd MMM • hh:mm a", Locale("ar")).format(Date(entry.timestampMs))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.8.dp, islamic.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.phraseTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    if (entry.sourceLabel.isNotBlank()) {
                                        Text(entry.sourceLabel, style = MaterialTheme.typography.labelSmall, color = islamic.goldText)
                                    }
                                }
                                Text(dateText, style = MaterialTheme.typography.labelSmall, color = islamic.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SalawatAudioLibrarySection(
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val islamic = LocalIslamicColors.current
    var tracks by remember {
        val scanReport = com.example.data.local.SalawatAudioLibrary.scanBundledAndStoredFiles(context)
        mutableStateOf(com.example.data.local.SalawatAudioLibrary.loadTracks(context))
    }
    var playbackMode by remember {
        mutableStateOf(com.example.data.local.SalawatAudioLibrary.getPlaybackMode(context))
    }
    var selectedTrackId by remember {
        mutableStateOf(com.example.data.local.SalawatAudioLibrary.getSelectedTrackId(context))
    }
    var lastReport by remember {
        mutableStateOf(com.example.data.local.SalawatAudioLibrary.loadLastImportReport(context))
    }
    var showReportDialog by remember { mutableStateOf(false) }
    val playingTrackId by com.example.data.local.SalawatAudioLibrary.playingTrackId.collectAsState()

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { com.example.data.local.SalawatAudioLibrary.stopPlayback(context) }
    }

    val audioPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val report = com.example.data.local.SalawatAudioLibrary.importFromUris(context, uris)
            tracks = com.example.data.local.SalawatAudioLibrary.loadTracks(context)
            selectedTrackId = com.example.data.local.SalawatAudioLibrary.getSelectedTrackId(context)
            lastReport = report
            onShowToast("تم استيراد ${report.importedCount} • مكرر ${report.duplicateCount} • غير صالح ${report.invalidCount}")
            showReportDialog = true
        }
    }

    RoyalGoldFrameCard(showPatternOverlay = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "مكتبة أصوات الصلاة على النبي ﷺ",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (tracks.isEmpty()) "لا توجد تسجيلات مرفقة حالياً — يمكنك استيراد تسجيلاتك مباشرة" else "${tracks.size} تسجيل محفوظ (${tracks.count { it.isEnabled }} مفعّل)",
                    style = MaterialTheme.typography.labelSmall,
                    color = islamic.textMuted
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = islamic.goldSoft,
                modifier = Modifier
                    .height(48.dp)
                    .clickable { showReportDialog = true }
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                    Text("تقرير الاستيراد", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = islamic.goldText)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Playback Modes (Fixed / Sequential / Random)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            com.example.data.model.SalawatPlaybackMode.entries.forEach { mode ->
                val selected = playbackMode == mode
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) RoyalDarkGreen else islamic.cardAlt,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable {
                            playbackMode = mode
                            com.example.data.local.SalawatAudioLibrary.setPlaybackMode(context, mode)
                        }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            text = when (mode) {
                                com.example.data.model.SalawatPlaybackMode.FIXED -> "ثابت"
                                com.example.data.model.SalawatPlaybackMode.SEQUENTIAL -> "تتابع"
                                com.example.data.model.SalawatPlaybackMode.RANDOM -> "عشوائي"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) ChampagneGold else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("import_salawat_audio_button"),
                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianBlack),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("استيراد تسجيلات", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            }
            androidx.compose.material3.OutlinedButton(
                onClick = {
                    val report = com.example.data.local.SalawatAudioLibrary.scanBundledAndStoredFiles(context)
                    tracks = com.example.data.local.SalawatAudioLibrary.loadTracks(context)
                    lastReport = report
                    onShowToast("تم فحص الملفات: ${report.discoveredCount} مكتشفة، ${report.importedCount} مستوردة")
                },
                modifier = Modifier.height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("فحص", fontWeight = FontWeight.Bold)
            }
        }

        if (tracks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tracks.forEach { track ->
                    val isPlaying = playingTrackId == track.id
                    val isSelected = selectedTrackId == track.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) islamic.emeraldSoft else islamic.cardAlt,
                        border = BorderStroke(if (isSelected) 1.4.dp else 0.8.dp, royalGoldBrush(if (isSelected) 0.7f else 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedTrackId = track.id
                                com.example.data.local.SalawatAudioLibrary.setSelectedTrackId(context, track.id)
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (isPlaying) {
                                        com.example.data.local.SalawatAudioLibrary.stopPlayback(context)
                                    } else {
                                        com.example.data.local.SalawatAudioLibrary.playTrack(context, track, onShowToast)
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Close else Icons.Default.NotificationsActive,
                                    contentDescription = if (isPlaying) "إيقاف المعاينة" else "معاينة الصوت",
                                    tint = if (isPlaying) AntiqueGold else MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.displayName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(
                                    text = "${track.formattedDuration()} • ${if (track.isEnabled) "مفعّل" else "معطّل"}${if (isSelected) " • محدد" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = islamic.textMuted
                                )
                            }
                            IconButton(
                                onClick = {
                                    tracks = com.example.data.local.SalawatAudioLibrary.toggleFavorite(context, track.id)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = "تفضيل",
                                    tint = if (track.isFavorite) AntiqueGold else islamic.textMuted.copy(alpha = 0.4f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Switch(
                                checked = track.isEnabled,
                                onCheckedChange = {
                                    tracks = com.example.data.local.SalawatAudioLibrary.toggleEnabled(context, track.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showReportDialog) {
        val report = lastReport
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("تقرير استيراد أصوات الصلاة على النبي ﷺ", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (report == null || report.discoveredCount == 0) {
                        Text(
                            text = "لم يُعثر على ملفات صوتية مرفقة في assets/salawat/ أو مجلد التطبيق الداخلي. استخدم زر «استيراد تسجيلات» لإضافة تسجيلاتك الفعلية (MP3, M4A, OGG, WAV, FLAC).",
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        Text("المكتشفة: ${report.discoveredCount} | المستوردة: ${report.importedCount}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text("المكررة (SHA-256): ${report.duplicateCount} | غير صالحة: ${report.invalidCount}", style = MaterialTheme.typography.labelSmall, color = islamic.textMuted)
                        report.entries.take(10).forEach { entry ->
                            Text(
                                text = "• ${entry.fileName}: ${entry.status.arabicLabel}${if (entry.durationMs > 0) " (${entry.durationMs / 1000} ث)" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.textMuted
                            )
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showReportDialog = false }) {
                    Text("إغلاق")
                }
            }
        )
    }
}
