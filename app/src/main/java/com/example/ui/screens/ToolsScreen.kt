package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.PermissionsOnboardingActivity
import com.example.alarm.AppPermissionsStatus
import com.example.alarm.PermissionsHelper
import com.example.alarm.PrayerLogStats
import com.example.alarm.PrayerScheduleStore
import com.example.alarm.PrayerTimeAdjustments
import com.example.data.local.OfflineIslamicData
import com.example.data.model.CalculatedWakeupTime
import com.example.data.model.FajrAlarmSettings
import com.example.data.model.GuideSection
import com.example.data.model.MuezzinItem
import com.example.data.repository.GlobalLocationConfig
import com.example.sensor.QiblaCompassSensor
import com.example.ui.components.performKeyTapHaptic
import com.example.ui.theme.LocalIslamicColors
import com.example.ui.theme.SoftGold
import com.example.ui.viewmodel.ToolsUiState
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlin.math.roundToInt

@Composable
fun ToolsScreen(
    state: ToolsUiState,
    globalLocation: GlobalLocationConfig,
    prayerLogStats: PrayerLogStats,
    hijriDayOffset: Int,
    prayerTimeAdjustments: PrayerTimeAdjustments,
    permissionsStatus: AppPermissionsStatus,
    activeMuezzin: MuezzinItem,
    fajrAlarmSettings: FajrAlarmSettings,
    fajrWakeupTime: CalculatedWakeupTime,
    darkMode: Boolean,
    adhanSilenceOnVolume: Boolean,
    adhanSilenceOnFlip: Boolean,
    isCheckingAppUpdate: Boolean,
    onOpenMuezzinLibrary: () -> Unit,
    onOpenFajrAlarm: () -> Unit,
    onOpenPrayerAlertsSettings: () -> Unit,
    onOpenPrayerTracker: () -> Unit,
    coursesCount: Int,
    onOpenCourses: () -> Unit,
    onOpenKhatma: () -> Unit = {},
    onOpenSalawat: () -> Unit = {},
    onOpenAdhanVisualSettings: () -> Unit = {},
    onExportPrayerBackupJson: () -> String,
    onImportPrayerBackupJson: (String) -> Unit,
    onOpenGlobalLocationSettings: () -> Unit,
    onSelectHijriDayOffset: (Int) -> Unit,
    onSetGlobalPrayerTimeAdjustment: (Int) -> Unit,
    onSetPerPrayerTimeAdjustment: (String, Int) -> Unit,
    onResetPrayerTimeAdjustments: () -> Unit,
    onGpsLocation: (Location) -> Unit,
    onHeadingChanged: (Float) -> Unit,
    onToggleCompassSensor: (Boolean) -> Unit,
    onToggleGuide: (String) -> Unit,
    onToggleDarkMode: () -> Unit,
    onToggleAdhanSilenceOnVolume: (Boolean) -> Unit,
    onToggleAdhanSilenceOnFlip: (Boolean) -> Unit,
    onCheckForAppUpdate: () -> Unit,
    onOpenAboutCopyright: () -> Unit,
    onResetTracker: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val islamic = LocalIslamicColors.current
    var hijriOffsetMenuExpanded by remember { mutableStateOf(false) }
    var timeAdjustmentsExpanded by remember { mutableStateOf(false) }

    // Zero-permission Android SAF launchers for manual JSON backup export/import
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val jsonPayload = onExportPrayerBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonPayload.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onShowToast("تم تصدير النسخة الاحتياطية بنجاح ✓")
            }.onFailure {
                onShowToast("تعذّر حفظ ملف النسخة الاحتياطية")
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.onSuccess { rawText ->
                if (!rawText.isNullOrBlank()) {
                    onImportPrayerBackupJson(rawText)
                } else {
                    onShowToast("الملف المحدد فارغ")
                }
            }.onFailure {
                onShowToast("تعذّر قراءة ملف النسخة الاحتياطية")
            }
        }
    }

    // Automatic live hardware compass sensor lifecycle (auto-starts on screen open)
    var qiblaSensorState by remember { mutableStateOf(com.example.sensor.QiblaSensorState()) }
    val compassSensor = remember(context) {
        com.example.sensor.QiblaCompassSensor(
            context = context,
            onAzimuthChanged = { azimuth -> onHeadingChanged(azimuth) },
            onStateChanged = { updated -> qiblaSensorState = updated }
        )
    }

    LaunchedEffect(globalLocation.lat, globalLocation.lng) {
        compassSensor.updateLocation(globalLocation.lat, globalLocation.lng)
    }

    DisposableEffect(compassSensor) {
        val started = compassSensor.start()
        if (!started) {
            onToggleCompassSensor(false)
        }
        onDispose { compassSensor.stop() }
    }

    @SuppressLint("MissingPermission")
    fun requestCurrentGps() {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        onShowToast("جاري تحديد موقعك بدقة...")
        client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
            .addOnSuccessListener { location ->
                if (location != null) {
                    onGpsLocation(location)
                } else {
                    client.lastLocation.addOnSuccessListener { last ->
                        if (last != null) {
                            onGpsLocation(last)
                        } else {
                            onShowToast("تعذّر الحصول على الإحداثيات، تأكد من تفعيل خدمة الموقع")
                        }
                    }
                }
            }
            .addOnFailureListener {
                onShowToast("تعذّر الوصول للموقع حالياً")
            }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            requestCurrentGps()
        } else {
            onShowToast("يرجى السماح بصلاحية الموقع لحساب القبلة من موقعك الحالي")
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tools_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 0. Adhan Reliability Banner (shown prominently whenever Battery Optimization or Exact Alarm needs attention)
        if (!permissionsStatus.adhanReliabilityReady) {
            item(key = "adhan_reliability_banner") {
                AdhanReliabilityBannerCard(
                    permissionsStatus = permissionsStatus,
                    onDisableBatteryOptimization = {
                        performKeyTapHaptic(view)
                        PermissionsHelper.openIgnoreBatteryOptimizationSettings(context)
                    },
                    onGrantExactAlarms = {
                        performKeyTapHaptic(view)
                        PermissionsHelper.openExactAlarmSettings(context)
                    }
                )
            }
        }

        // 0A. Smart Fajr Alarm Card
        item(key = "fajr_alarm_entry") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_fajr_alarm_card")
                    .clickable(onClick = onOpenFajrAlarm),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    width = if (fajrAlarmSettings.enabled) 1.5.dp else 1.dp,
                    color = if (fajrAlarmSettings.enabled) MaterialTheme.colorScheme.primary else islamic.gold.copy(alpha = 0.55f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(islamic.goldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Alarm,
                                contentDescription = "منبه صلاة الفجر الذكي",
                                tint = islamic.goldText
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "منبه صلاة الفجر الذكي",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (fajrAlarmSettings.enabled) {
                                    "مفعّل • ${fajrWakeupTime.formatted12Arabic} (${fajrAlarmSettings.resolvedChallenge().arabicTitle})"
                                } else {
                                    "تحديات ذكية للاستيقاظ: QR، رياضيات، ذاكرة، أسئلة"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = islamic.textMuted
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "فتح منبه الفجر الذكي",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 0B. Global Muezzin Library Card
        item(key = "muezzin_library_entry") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_muezzin_library_card")
                    .clickable(onClick = onOpenMuezzinLibrary),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, islamic.gold.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(islamic.emeraldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = "مكتبة المؤذنين العالمية",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "مكتبة المؤذنين العالمية",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "المؤذن الحالي: ${activeMuezzin.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = islamic.textMuted
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "فتح مكتبة المؤذنين",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 0C. Islamic & Ramadan Courses Card
        item(key = "courses_entry") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_courses_card")
                    .clickable(onClick = onOpenCourses),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, islamic.gold.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(islamic.goldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = "الدورات العلمية والرمضانية",
                                tint = islamic.goldText
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "الدورات العلمية والرمضانية",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (coursesCount > 0) {
                                    "تصفح $coursesCount دورة شرعية ورمضانية موثوقة"
                                } else {
                                    "دورات شرعية وبرامج استعداد لرمضان"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = islamic.textMuted
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "فتح الدورات العلمية والرمضانية",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 0D. Smart Khatma Planner Card
        item(key = "khatma_entry") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_khatma_card")
                    .clickable(onClick = onOpenKhatma),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, islamic.gold.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(islamic.emeraldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "ختمتي",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "ختمتي — متابعة ختم القرآن",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "خطط ٧/١٥/٣٠/٤٠/٦٠ يوماً أو مخصصة مرتبطة بمصحف المدينة",
                                style = MaterialTheme.typography.bodySmall,
                                color = islamic.textMuted
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "فتح ختمتي",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 0E. Smart Salawat & Audio Library Card
        item(key = "salawat_entry") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_salawat_card")
                    .clickable(onClick = onOpenSalawat),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, islamic.gold.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(islamic.goldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = "مكتبة أصوات الصلاة على النبي ﷺ",
                                tint = islamic.goldText
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "الصلاة على النبي ﷺ ومكتبة الأصوات",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "استيراد تسجيلاتك، التدوير الذكي، ساعات الهدوء والغفوة",
                                style = MaterialTheme.typography.bodySmall,
                                color = islamic.textMuted
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "فتح مكتبة أصوات الصلاة على النبي ﷺ",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 0F. Adhan Screen & Video Background Settings Card
        item(key = "adhan_visual_entry") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_adhan_visual_card")
                    .clickable(onClick = onOpenAdhanVisualSettings),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, islamic.border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(islamic.emeraldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "شاشة الأذان وخلفيات الفيديو",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "شاشة الأذان وخلفيات الفيديو",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "المعاينة، وضع توفير البطارية، والفيديو الاختياري",
                                style = MaterialTheme.typography.bodySmall,
                                color = islamic.textMuted
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "فتح إعدادات شاشة الأذان",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 0G. Royal Islamic VFX Quality & Atmosphere Settings Card
        item(key = "royal_vfx_settings") {
            val vfxRuntime = com.example.ui.vfx.LocalRoyalVfxState.current
            val vfxSettings = vfxRuntime.settings
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_royal_vfx_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, islamic.goldBorder.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "المؤثرات البصرية والضوئية",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = vfxRuntime.atmosphere.arabicLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.goldText
                            )
                        }
                        com.example.ui.components.RoyalBadgePill(
                            text = vfxSettings.level.arabicLabel,
                            containerColor = islamic.goldSoft,
                            contentColor = islamic.goldText,
                            borderColor = islamic.goldBorder
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.example.ui.vfx.RoyalVfxLevel.entries.forEach { level ->
                            val selected = vfxSettings.level == level
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else islamic.cardAlt,
                                border = BorderStroke(
                                    width = if (selected) 1.2.dp else 0.8.dp,
                                    color = if (selected) com.example.ui.theme.AntiqueGold else islamic.border
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("vfx_level_${level.name.lowercase()}")
                                    .clickable {
                                        performKeyTapHaptic(view)
                                        com.example.ui.vfx.RoyalVfxStore.setLevel(context, level)
                                        onShowToast("تم ضبط المؤثرات البصرية على وضع: ${level.arabicLabel}")
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = level.arabicLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = vfxSettings.level.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = islamic.textMuted
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الأشعة والذرات الضوئية الزخرفية",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "تتوقف تلقائياً عند تصغير التطبيق للحفاظ على البطارية",
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.textMuted
                            )
                        }
                        Switch(
                            checked = vfxSettings.decorativeAnimationsEnabled,
                            onCheckedChange = { enabled ->
                                com.example.ui.vfx.RoyalVfxStore.setDecorativeAnimationsEnabled(context, enabled)
                            },
                            enabled = vfxSettings.level != com.example.ui.vfx.RoyalVfxLevel.OFF,
                            modifier = Modifier.testTag("vfx_decorative_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "إضاءة أجواء مواقيت الصلاة",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "تدرج لطيف للفجر والظهر والعصر والمغرب والعشاء",
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.textMuted
                            )
                        }
                        Switch(
                            checked = vfxSettings.prayerAtmosphereEnabled,
                            onCheckedChange = { enabled ->
                                com.example.ui.vfx.RoyalVfxStore.setPrayerAtmosphereEnabled(context, enabled)
                            },
                            enabled = vfxSettings.level != com.example.ui.vfx.RoyalVfxLevel.OFF,
                            modifier = Modifier.testTag("vfx_atmosphere_switch")
                        )
                    }
                }
            }
        }

        // 1. Qibla Compass Card
        item(key = "qibla_card") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qibla_compass_card"),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, islamic.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeading(title = "اتجاه القبلة")
                        Button(
                            onClick = {
                                val fineGranted = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.ACCESS_FINE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                val coarseGranted = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.ACCESS_COARSE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                if (fineGranted || coarseGranted) {
                                    requestCurrentGps()
                                } else {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = islamic.emeraldSoft,
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("detect_location_button")
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تحديد موقعي", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "الموقع الحالي: ${state.locationLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = islamic.textMuted
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    QiblaCompassDial(
                        qiblaAngleDeg = state.qiblaAngleDeg,
                        headingDeg = state.headingDeg
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    val isAligned = com.example.sensor.QiblaMath.isAlignedToQibla(state.headingDeg, state.qiblaAngleDeg)
                    if (qiblaSensorState.isHardwareAvailable && isAligned) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF14533D),
                            border = BorderStroke(1.dp, com.example.ui.theme.ChampagneGold.copy(alpha = 0.7f)),
                            modifier = Modifier.padding(bottom = 10.dp)
                        ) {
                            Text(
                                text = "✓ أنت متجه نحو القبلة الشريفة الآن",
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = com.example.ui.theme.ChampagneGold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QiblaStatBox(
                            value = "${state.qiblaAngleDeg.roundToInt()}°",
                            label = "زاوية القبلة الحقيقية",
                            modifier = Modifier.weight(1f)
                        )
                        QiblaStatBox(
                            value = "${state.distanceKm} كم",
                            label = "المسافة إلى الكعبة",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Subtle live status bar (automatic, zero manual activation needed)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (qiblaSensorState.isInterferenceDetected || !qiblaSensorState.isHardwareAvailable) {
                            islamic.goldSoft
                        } else {
                            islamic.emeraldSoft
                        },
                        border = BorderStroke(0.8.dp, islamic.goldBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (!qiblaSensorState.isHardwareAvailable) {
                                        "مستشعر البوصلة غير متوفر على هذا الجهاز"
                                    } else {
                                        "بوصلة تلقائية • ${qiblaSensorState.sensorSource.arabicLabel}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (!qiblaSensorState.isHardwareAvailable) {
                                        "زاوية القبلة المحسوبة من موقعك: ${state.qiblaAngleDeg.roundToInt()}° شرق الشمال الحقيقي"
                                    } else {
                                        "${qiblaSensorState.accuracyLabelArabic} • انحراف مغناطيسي ${"%.1f".format(qiblaSensorState.magneticDeclinationDeg)}°"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = islamic.textMuted
                                )
                            }
                            if (qiblaSensorState.isHardwareAvailable) {
                                Text(
                                    text = "${state.headingDeg.roundToInt()}°",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Step-by-Step Guides Heading
        item(key = "guides_header") {
            SectionHeading(title = "أدلة العبادات الميسّرة")
        }

        items(OfflineIslamicData.worshipGuides, key = { it.id }) { guide ->
            GuideAccordionCard(
                guide = guide,
                expanded = state.expandedGuideIds.contains(guide.id),
                onToggle = { onToggleGuide(guide.id) }
            )
        }

        // 3. Settings Card
        item(key = "settings_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, islamic.border)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeading(title = "إعدادات التطبيق")
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "المظهر الداكن (الوضع الليلي)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Switch(
                            checked = darkMode,
                            onCheckedChange = { onToggleDarkMode() },
                            modifier = Modifier.testTag("settings_dark_mode_switch")
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = islamic.border
                    )

                    // Interactive Prayer Log Summary Row -> opens full-screen PrayerTrackerScreen
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                performKeyTapHaptic(view)
                                onOpenPrayerTracker()
                            }
                            .padding(vertical = 2.dp)
                            .testTag("settings_prayer_log_summary_row"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "سجل الصلوات والعبادات",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "أسبوعي ${prayerLogStats.weeklyPercent}% • شهري ${prayerLogStats.monthlyPercent}% • سلسلة ${prayerLogStats.currentStreakDays} أيام",
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = islamic.emeraldSoft,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = if (prayerLogStats.pendingQadaaCount > 0) {
                                    "قضاء ${prayerLogStats.pendingQadaaCount}"
                                } else {
                                    "${prayerLogStats.todayCompleted}/5 اليوم"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = islamic.border
                    )

                    // Discreet Zero-Login Manual Backup Fallback (Android Auto Backup is already active automatically)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_manual_backup_row"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تصدير / استيراد نسخة احتياطية",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "النسخ التلقائي لنظام أندرويد مفعّل بدون حساب",
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    performKeyTapHaptic(view)
                                    exportBackupLauncher.launch("rafiq_al_muslim_backup.json")
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("export_backup_button")
                            ) {
                                Text("تصدير", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    performKeyTapHaptic(view)
                                    importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("import_backup_button")
                            ) {
                                Text("استيراد", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = islamic.border
                    )

                    // Global Location & Calculation Method Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                performKeyTapHaptic(view)
                                onOpenGlobalLocationSettings()
                            }
                            .padding(vertical = 2.dp)
                            .testTag("settings_global_location_row"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الموقع وطريقة الحساب",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${globalLocation.displayLabel} • ${globalLocation.resolvedMethod().shortArabicName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = {
                                performKeyTapHaptic(view)
                                onOpenGlobalLocationSettings()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("settings_global_location_button")
                        ) {
                            Text("تغيير")
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = islamic.border
                    )

                    // Manual Prayer Time Adjustment (±15 min global & per-prayer)
                    val adjSummaryText = when {
                        !prayerTimeAdjustments.hasAnyAdjustment -> "0 د (تلقائي)"
                        prayerTimeAdjustments.globalMinutes != 0 && prayerTimeAdjustments.perPrayerMinutes.isEmpty() -> {
                            val g = prayerTimeAdjustments.globalMinutes
                            if (g > 0) "عام +$g د" else "عام $g د"
                        }
                        else -> "تعديل مخصّص"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                performKeyTapHaptic(view)
                                timeAdjustmentsExpanded = !timeAdjustmentsExpanded
                            }
                            .padding(vertical = 2.dp)
                            .testTag("settings_manual_time_adjustment_row"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تعديل مواقيت الصلاة يدوياً (±)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "تقديم أو تأخير الدقائق (±15 دقيقة) للجميع أو لكل صلاة",
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = {
                                performKeyTapHaptic(view)
                                timeAdjustmentsExpanded = !timeAdjustmentsExpanded
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("settings_manual_time_adjustment_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(adjSummaryText, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    AnimatedVisibility(visible = timeAdjustmentsExpanded) {
                        ManualPrayerTimeAdjustmentPanel(
                            adjustments = prayerTimeAdjustments,
                            onSetGlobal = { delta ->
                                performKeyTapHaptic(view)
                                onSetGlobalPrayerTimeAdjustment(delta)
                            },
                            onSetPerPrayer = { key, delta ->
                                performKeyTapHaptic(view)
                                onSetPerPrayerTimeAdjustment(key, delta)
                            },
                            onResetAll = {
                                performKeyTapHaptic(view)
                                onResetPrayerTimeAdjustments()
                            }
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = islamic.border
                    )

                    // Hijri Date Adjustment Row (-2, -1, 0, +1, +2)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_hijri_offset_row"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تعديل التاريخ الهجري",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "يُطبّق على الرئيسية والودجت والأيام البيض",
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box {
                            val offsetLabel = when {
                                hijriDayOffset > 0 -> "+$hijriDayOffset يوم"
                                hijriDayOffset < 0 -> "$hijriDayOffset يوم"
                                else -> "0 (تلقائي)"
                            }
                            OutlinedButton(
                                onClick = {
                                    performKeyTapHaptic(view)
                                    hijriOffsetMenuExpanded = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("settings_hijri_offset_button")
                            ) {
                                Text(offsetLabel)
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "تعديل التاريخ الهجري",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = hijriOffsetMenuExpanded,
                                onDismissRequest = { hijriOffsetMenuExpanded = false }
                            ) {
                                listOf(-2, -1, 0, 1, 2).forEach { offsetVal ->
                                    val selected = hijriDayOffset == offsetVal
                                    val itemLabel = when {
                                        offsetVal > 0 -> "+$offsetVal يوم"
                                        offsetVal < 0 -> "$offsetVal يوم"
                                        else -> "0 (تلقائي)"
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = itemLabel,
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Normal,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        trailingIcon = if (selected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        } else null,
                                        onClick = {
                                            hijriOffsetMenuExpanded = false
                                            performKeyTapHaptic(view)
                                            onSelectHijriDayOffset(offsetVal)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = islamic.border
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "إيقاف الأذان بأزرار الصوت",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "اضغط زر رفع أو خفض الصوت لكتم الأذان فوراً حتى والشاشة مغلقة",
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = adhanSilenceOnVolume,
                            onCheckedChange = { enabled ->
                                performKeyTapHaptic(view)
                                onToggleAdhanSilenceOnVolume(enabled)
                            },
                            modifier = Modifier.testTag("settings_adhan_silence_volume_switch")
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = islamic.border
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "إيقاف الأذان بقلب الهاتف",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "اقلب الهاتف على وجهه لإيقاف الأذان تلقائياً (يعمل المستشعر أثناء الأذان فقط)",
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = adhanSilenceOnFlip,
                            onCheckedChange = { enabled ->
                                performKeyTapHaptic(view)
                                onToggleAdhanSilenceOnFlip(enabled)
                            },
                            modifier = Modifier.testTag("settings_adhan_silence_flip_switch")
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = islamic.border
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                performKeyTapHaptic(view)
                                onOpenPrayerAlertsSettings()
                            }
                            .padding(vertical = 2.dp)
                            .testTag("open_prayer_alerts_settings_row"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تنبيهات قبل وبعد الأذان",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "تخصيص أصوات وأوقات التنبيه قبل الصلاة والإقامة",
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = {
                                performKeyTapHaptic(view)
                                onOpenPrayerAlertsSettings()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("open_prayer_alerts_settings_button")
                        ) {
                            Text("تخصيص")
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = islamic.border
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_adhan_reliability_section"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "أذونات الأذان وموثوقية الخلفية",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (permissionsStatus.adhanReliabilityReady) {
                                        "استثناء البطارية والمنبه الدقيق مفعّلان — الأذان يعمل في وقته بالثانية ✓"
                                    } else {
                                        "الإشعارات، المنبهات الدقيقة، استثناء البطارية، والموقع"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (permissionsStatus.adhanReliabilityReady) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        islamic.textMuted
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(context, PermissionsOnboardingActivity::class.java).apply {
                                        putExtra(PermissionsOnboardingActivity.EXTRA_FROM_SETTINGS, true)
                                    }
                                    context.startActivity(intent)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("open_permissions_setup_button")
                            ) {
                                Text("إدارة")
                            }
                        }

                        if (!permissionsStatus.adhanReliabilityReady) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!permissionsStatus.batteryOptimizationIgnored) {
                                    Button(
                                        onClick = {
                                            performKeyTapHaptic(view)
                                            PermissionsHelper.openIgnoreBatteryOptimizationSettings(context)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = islamic.goldSoft,
                                            contentColor = islamic.goldText
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("settings_disable_battery_opt_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.BatteryChargingFull,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "استثناء البطارية",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (!permissionsStatus.exactAlarmsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    Button(
                                        onClick = {
                                            performKeyTapHaptic(view)
                                            PermissionsHelper.openExactAlarmSettings(context)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = islamic.emeraldSoft,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("settings_grant_exact_alarm_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Alarm,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "المنبه الدقيق",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = islamic.border
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تحديث التطبيق",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "الإصدار الحالي: ${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onCheckForAppUpdate,
                            enabled = !isCheckingAppUpdate,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = islamic.emeraldSoft,
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("check_app_update_button")
                        ) {
                            if (isCheckingAppUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "جاري الفحص...",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.SystemUpdate,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "التحقق من التحديثات",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = islamic.border
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "عن التطبيق وحقوق الملكية",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "معلومات الإصدار وحقوق الطبع والموقع الرسمي",
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = {
                                performKeyTapHaptic(view)
                                onOpenAboutCopyright()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("open_about_copyright_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("عرض")
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = islamic.border
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تصفير ورد اليوم",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedButton(
                            onClick = {
                                performKeyTapHaptic(view)
                                onResetTracker()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("reset_today_tracker_button")
                        ) {
                            Text("إعادة ضبط")
                        }
                    }
                }
            }
        }

        // 4. About & Contact Section (عن التطبيق والتواصل)
        item(key = "about_contact_card") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("about_contact_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, islamic.gold.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        SectionHeading(title = "عن التطبيق والتواصل")
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Respectful Attribution Badge
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = islamic.goldSoft,
                        border = BorderStroke(1.dp, islamic.gold.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = null,
                                tint = islamic.goldText,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "صُنع هذا التطبيق بواسطة فاعل خير — نسألكم الدعاء",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = islamic.goldText
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Styled Green WhatsApp Contact Button
                    Button(
                        onClick = {
                            val opened = runCatching {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://wa.me/6285124189973")
                                ).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                                true
                            }.getOrDefault(false)
                            if (!opened) {
                                onShowToast("تعذّر فتح واتساب، يرجى التأكد من تثبيت المتصفح أو التطبيق")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("whatsapp_contact_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF25D366),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Chat,
                            contentDescription = "واتساب",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "تواصل معنا عبر واتساب",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // 5. Subtle Copyright Footer
        item(key = "copyright_footer") {
            Text(
                text = "© 2026 درب المسلم — جميع الحقوق محفوظة",
                style = MaterialTheme.typography.labelSmall,
                color = islamic.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp)
                    .testTag("settings_copyright_footer")
            )
        }
    }
}

@Composable
private fun QiblaCompassDial(
    qiblaAngleDeg: Float,
    headingDeg: Float
) {
    val islamic = LocalIslamicColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val borderColor = islamic.border
    val dialBg = islamic.cardAlt
    val mutedColor = islamic.textMuted
    val isAligned = com.example.sensor.QiblaMath.isAlignedToQibla(headingDeg, qiblaAngleDeg)
    val animatedDialRotation by animateFloatAsState(targetValue = -headingDeg, label = "compass_rot")
    val ringGlowColor = if (isAligned) com.example.ui.theme.ChampagneGold else SoftGold

    Box(
        modifier = Modifier.size(248.dp),
        contentAlignment = Alignment.Center
    ) {
        // Outer luminous halo when aligned with Qibla
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            if (isAligned) {
                drawCircle(
                    color = com.example.ui.theme.ChampagneGold.copy(alpha = 0.24f),
                    radius = radius,
                    center = center
                )
            }
            drawCircle(
                color = ringGlowColor.copy(alpha = if (isAligned) 0.9f else 0.55f),
                radius = radius - 4.dp.toPx(),
                center = center,
                style = Stroke(width = if (isAligned) 4.dp.toPx() else 2.5.dp.toPx())
            )
        }

        // Rotating Royal 3D compass dial
        Box(
            modifier = Modifier
                .size(230.dp)
                .rotate(animatedDialRotation),
            contentAlignment = Alignment.Center
        ) {
            // Subtle 3D Kaaba compass medallion backdrop
            Surface(
                modifier = Modifier.size(152.dp),
                shape = CircleShape,
                shadowElevation = 6.dp,
                border = BorderStroke(1.2.dp, ringGlowColor.copy(alpha = 0.65f))
            ) {
                com.example.ui.components.RoyalHeroImage(
                    drawableRes = com.example.R.drawable.img_royal_kaaba_compass,
                    contentDescription = "اتجاه الكعبة المشرفة",
                    modifier = Modifier.fillMaxSize()
                )
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                drawCircle(
                    color = borderColor.copy(alpha = 0.5f),
                    radius = radius - 6.dp.toPx(),
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )
                drawCircle(
                    color = ringGlowColor,
                    radius = radius - 15.dp.toPx(),
                    center = center,
                    style = Stroke(
                        width = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                    )
                )

                // Degree tick marks every 15 degrees
                for (deg in 0 until 360 step 15) {
                    val isMajor = deg % 90 == 0
                    val rad = Math.toRadians((deg - 90).toDouble())
                    val inner = radius - (if (isMajor) 20.dp.toPx() else 12.dp.toPx())
                    val outer = radius - 6.dp.toPx()
                    drawLine(
                        color = if (isMajor) ringGlowColor else mutedColor.copy(alpha = 0.55f),
                        start = Offset(
                            center.x + (kotlin.math.cos(rad) * inner).toFloat(),
                            center.y + (kotlin.math.sin(rad) * inner).toFloat()
                        ),
                        end = Offset(
                            center.x + (kotlin.math.cos(rad) * outer).toFloat(),
                            center.y + (kotlin.math.sin(rad) * outer).toFloat()
                        ),
                        strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Golden Qibla Pointer Arrow rotated to true qiblaAngleDeg from North
                rotate(degrees = qiblaAngleDeg, pivot = center) {
                    val arrowTipY = center.y - radius + 14.dp.toPx()
                    drawLine(
                        color = if (isAligned) com.example.ui.theme.ChampagneGold else primaryColor,
                        start = Offset(center.x, center.y - 54.dp.toPx()),
                        end = Offset(center.x, arrowTipY + 14.dp.toPx()),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    val tipPath = Path().apply {
                        moveTo(center.x, arrowTipY)
                        lineTo(center.x - 10.dp.toPx(), arrowTipY + 20.dp.toPx())
                        lineTo(center.x + 10.dp.toPx(), arrowTipY + 20.dp.toPx())
                        close()
                    }
                    drawPath(
                        path = tipPath,
                        color = if (isAligned) com.example.ui.theme.ChampagneGold else SoftGold
                    )
                }
            }

            // Cardinal letters positioned around dial
            Text(
                text = "ش",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFFD9534F),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp)
            )
            Text(
                text = "ج",
                style = MaterialTheme.typography.labelMedium,
                color = mutedColor,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
            )
            // Note: Inside RTL layout, CenterStart is physical right (East = ق) and CenterEnd is physical left (West = غ)
            Text(
                text = "ق",
                style = MaterialTheme.typography.labelMedium,
                color = mutedColor,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 20.dp)
            )
            Text(
                text = "غ",
                style = MaterialTheme.typography.labelMedium,
                color = mutedColor,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 20.dp)
            )
        }
    }
}

@Composable
private fun QiblaStatBox(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val islamic = LocalIslamicColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = islamic.cardAlt,
        border = BorderStroke(1.dp, islamic.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = islamic.textMuted
            )
        }
    }
}

@Composable
private fun GuideAccordionCard(
    guide: GuideSection,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val islamic = LocalIslamicColors.current
    val arrowRot by animateFloatAsState(targetValue = if (expanded) 180f else 0f, label = "guide_arrow")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("guide_card_${guide.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, islamic.border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = guide.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "طي" else "توسيع",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.rotate(arrowRot)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                ) {
                    HorizontalDivider(color = islamic.border)
                    Spacer(modifier = Modifier.height(10.dp))

                    if (guide.subtitle != null) {
                        Text(
                            text = guide.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = islamic.textMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    guide.steps.forEach { step ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(islamic.emeraldSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = step.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = step.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = step.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = islamic.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdhanReliabilityBannerCard(
    permissionsStatus: AppPermissionsStatus,
    onDisableBatteryOptimization: () -> Unit,
    onGrantExactAlarms: () -> Unit
) {
    val islamic = LocalIslamicColors.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("adhan_reliability_banner_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = islamic.goldSoft.copy(alpha = 0.65f)),
        border = BorderStroke(1.2.dp, islamic.gold)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(islamic.gold.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "تنبيه موثوقية الأذان",
                        tint = islamic.goldText
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "اضمن رنين الأذان بدقة في الليل والخلفية",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "بعض الهواتف تؤخر الأذان في وضع السكون. فعّل الأذونات التالية لضمان الرنين بالثانية حتى بعد إغلاق التطبيق:",
                        style = MaterialTheme.typography.bodySmall,
                        color = islamic.textMuted
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!permissionsStatus.batteryOptimizationIgnored) {
                    Button(
                        onClick = onDisableBatteryOptimization,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("banner_disable_battery_opt_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.BatteryChargingFull,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "إلغاء تحسين البطارية (مهم للأذان ليلاً)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (!permissionsStatus.exactAlarmsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    OutlinedButton(
                        onClick = onGrantExactAlarms,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("banner_grant_exact_alarm_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "السماح بالمنبهات الدقيقة (Android 12+)",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualPrayerTimeAdjustmentPanel(
    adjustments: PrayerTimeAdjustments,
    onSetGlobal: (Int) -> Unit,
    onSetPerPrayer: (String, Int) -> Unit,
    onResetAll: () -> Unit
) {
    val islamic = LocalIslamicColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .testTag("manual_prayer_adjustment_panel"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, islamic.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MinuteOffsetStepperRow(
                title = "تعديل عام (جميع الصلوات)",
                subtitle = "يُضاف لكل صلاة من -15 إلى +15 دقيقة",
                value = adjustments.globalMinutes,
                testTagPrefix = "adj_global",
                onValueChange = onSetGlobal
            )

            HorizontalDivider(color = islamic.border)

            Text(
                text = "تعديل مخصّص لكل صلاة:",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            PrayerScheduleStore.prayerOrder.forEach { (key, arabicName) ->
                val prayerDelta = adjustments.prayerOffsetMinutes(key)
                val totalEffective = adjustments.effectiveOffsetMinutes(key)
                val subtitle = if (adjustments.globalMinutes != 0 && prayerDelta != 0) {
                    "الإجمالي الفعلي: ${formatOffsetBadge(totalEffective)}"
                } else {
                    null
                }
                MinuteOffsetStepperRow(
                    title = "صلاة $arabicName",
                    subtitle = subtitle,
                    value = prayerDelta,
                    testTagPrefix = "adj_${key.lowercase()}",
                    onValueChange = { onSetPerPrayer(key, it) }
                )
            }

            if (adjustments.hasAnyAdjustment) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onResetAll,
                        modifier = Modifier.testTag("reset_prayer_time_adjustments_button")
                    ) {
                        Text(
                            text = "إعادة الكل إلى 0 (الافتراضي)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MinuteOffsetStepperRow(
    title: String,
    subtitle: String?,
    value: Int,
    testTagPrefix: String,
    onValueChange: (Int) -> Unit
) {
    val islamic = LocalIslamicColors.current
    val minVal = PrayerScheduleStore.MIN_TIME_ADJUSTMENT_MINUTES
    val maxVal = PrayerScheduleStore.MAX_TIME_ADJUSTMENT_MINUTES

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = islamic.textMuted
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = { if (value > minVal) onValueChange(value - 1) },
                enabled = value > minVal,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("${testTagPrefix}_minus")
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "إنقاص دقيقة واحدة لـ $title",
                    tint = if (value > minVal) MaterialTheme.colorScheme.primary else islamic.textMuted.copy(alpha = 0.4f)
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (value != 0) islamic.emeraldSoft else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (value != 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else islamic.border
                )
            ) {
                Text(
                    text = formatOffsetBadge(value),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (value != 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .width(56.dp)
                        .padding(vertical = 6.dp)
                )
            }

            IconButton(
                onClick = { if (value < maxVal) onValueChange(value + 1) },
                enabled = value < maxVal,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("${testTagPrefix}_plus")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "زيادة دقيقة واحدة لـ $title",
                    tint = if (value < maxVal) MaterialTheme.colorScheme.primary else islamic.textMuted.copy(alpha = 0.4f)
                )
            }
        }
    }
}

private fun formatOffsetBadge(minutes: Int): String = when {
    minutes > 0 -> "+$minutes د"
    minutes < 0 -> "$minutes د"
    else -> "0 د"
}
