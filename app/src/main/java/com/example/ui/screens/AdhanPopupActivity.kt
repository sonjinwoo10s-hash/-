package com.example.ui.screens

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.alarm.PrayerAlarmScheduler
import com.example.data.local.AdhanVisualPrefs
import com.example.service.AdhanPlaybackService
import com.example.data.model.AdhanPlaybackStatus
import com.example.ui.components.RoyalBadgePill
import com.example.ui.components.RoyalGeometricPatternOverlay
import com.example.ui.components.RoyalHeroImage
import com.example.ui.components.royalGoldBrush
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RafiqAlMuslimTheme
import com.example.ui.theme.RoyalDarkGreen
import com.example.ui.theme.TajawalFontFamily
import com.example.ui.vfx.LocalRoyalVfxState
import com.example.ui.vfx.PrayerAtmosphere
import com.example.ui.vfx.RoyalCrescentGlow
import com.example.ui.vfx.RoyalGoldenDustParticles
import com.example.ui.vfx.RoyalGoldenLightRays
import com.example.ui.vfx.RoyalMovingArabesqueOverlay
import com.example.ui.vfx.RoyalVfxLevel
import com.example.ui.vfx.rememberRoyalVfxRuntimeState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AdhanPopupActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PRAYER_NAME = "extra_popup_prayer_name"
        const val EXTRA_PRAYER_TIME = "extra_popup_prayer_time"
        const val EXTRA_MUEZZIN_NAME = "extra_popup_muezzin_name"
        const val EXTRA_PRAYER_KEY = "extra_popup_prayer_key"
        const val EXTRA_IS_PREVIEW = "extra_popup_is_preview"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenFlags()

        val prayerName = intent?.getStringExtra(EXTRA_PRAYER_NAME)?.takeIf { it.isNotBlank() } ?: "الصلاة"
        val prayerTime = intent?.getStringExtra(EXTRA_PRAYER_TIME).orEmpty()
        val muezzinName = intent?.getStringExtra(EXTRA_MUEZZIN_NAME).orEmpty()
        val prayerKey = intent?.getStringExtra(EXTRA_PRAYER_KEY) ?: "Fajr"
        val isPreview = intent?.getBooleanExtra(EXTRA_IS_PREVIEW, false) ?: false
        val visualSettings = AdhanVisualPrefs.load(this)

        setContent {
            val baseAtmosphere = remember(prayerKey, prayerName) {
                PrayerAtmosphere.fromCurrentPrayerKey(
                    prayerKey = prayerKey,
                    prayerName = prayerName,
                    hourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                )
            }
            val rawVfxState = rememberRoyalVfxRuntimeState(atmosphere = baseAtmosphere)
            val popupVfxState = if (visualSettings.batterySaverStaticDefault) {
                rawVfxState.copy(settings = rawVfxState.settings.copy(level = RoyalVfxLevel.OFF))
            } else {
                rawVfxState
            }
            CompositionLocalProvider(LocalRoyalVfxState provides popupVfxState) {
                RafiqAlMuslimTheme(darkTheme = true) {
                    AdhanPopupScreen(
                        prayerName = prayerName,
                        prayerTime = prayerTime,
                        muezzinName = muezzinName,
                        isPreview = isPreview,
                        settings = visualSettings,
                    onStopAndDismiss = {
                        if (!isPreview) {
                            stopServiceAdhan()
                        }
                        finish()
                    },
                    onSnooze = { minutes ->
                        if (!isPreview) {
                            val snoozeIntent = Intent(this, AdhanPlaybackService::class.java).apply {
                                action = AdhanPlaybackService.ACTION_SNOOZE_ADHAN
                                putExtra(PrayerAlarmScheduler.EXTRA_PRAYER_KEY, prayerKey)
                                putExtra(PrayerAlarmScheduler.EXTRA_PRAYER_NAME, prayerName)
                                putExtra(PrayerAlarmScheduler.EXTRA_PRAYER_TIME, prayerTime)
                                putExtra(PrayerAlarmScheduler.EXTRA_OFFSET_MINUTES, minutes)
                            }
                            runCatching { startService(snoozeIntent) }
                        }
                        finish()
                    }
                )
            }
            }
        }
    }

    private fun stopServiceAdhan() {
        val stopIntent = Intent(this, AdhanPlaybackService::class.java).apply {
            action = AdhanPlaybackService.ACTION_STOP_ADHAN
        }
        runCatching { startService(stopIntent) }
    }

    private fun configureLockScreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

@Composable
private fun AdhanPopupScreen(
    prayerName: String,
    prayerTime: String,
    muezzinName: String,
    isPreview: Boolean,
    settings: com.example.data.local.AdhanVisualSettings,
    onStopAndDismiss: () -> Unit,
    onSnooze: (Int) -> Unit
) {
    val playbackState by AdhanPlaybackService.playbackState.collectAsState()
    val preset = remember(settings) { AdhanVisualPrefs.resolvePreset(settings) }
    var currentClockText by remember { mutableStateOf("") }
    var videoFailed by remember { mutableStateOf(false) }

    val timeFormatter = remember { SimpleDateFormat("hh:mm", Locale.getDefault()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentClockText = timeFormatter.format(Date())
            delay(15_000L)
        }
    }

    val useVideo = settings.videoBackgroundEnabled &&
        !settings.batterySaverStaticDefault &&
        !videoFailed &&
        AdhanVisualPrefs.isSafeVideoUrl(settings.customVideoUrl)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .testTag("adhan_popup_screen")
    ) {
        // Static 3D Mosque Artwork (always shown as base layer and battery-saver default)
        RoyalHeroImage(
            drawableRes = preset.fallbackDrawableRes,
            contentDescription = preset.titleArabic,
            modifier = Modifier.fillMaxSize()
        )

        // Optional muted looping licensed video overlay when explicitly enabled
        if (useVideo) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(Uri.parse(settings.customVideoUrl.trim()))
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            mp.setVolume(0f, 0f)
                            start()
                        }
                        setOnErrorListener { _, _, _ ->
                            videoFailed = true
                            true
                        }
                    }
                }
            )
        }

        // Royal emerald & obsidian atmospheric scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ObsidianBlack.copy(alpha = 0.55f),
                            RoyalDarkGreen.copy(alpha = 0.58f),
                            ObsidianBlack.copy(alpha = 0.88f)
                        )
                    )
                )
        )

        RoyalMovingArabesqueOverlay(
            modifier = Modifier.fillMaxSize(),
            color = ChampagneGold,
            alpha = 0.055f,
            cellSizeDp = 64.dp
        )
        RoyalGoldenLightRays(
            modifier = Modifier.fillMaxSize(),
            intensity = 1.15f
        )
        RoyalGoldenDustParticles(
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top badge row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoyalBadgePill(
                    text = if (isPreview) "معاينة شاشة الأذان" else "حان الآن موعد الأذان",
                    icon = Icons.Default.VolumeUp,
                    containerColor = AntiqueGold.copy(alpha = 0.22f),
                    contentColor = ChampagneGold
                )

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("adhan_popup_close_button")
                        .clickable(onClick = onStopAndDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق شاشة الأذان",
                            tint = Color.White
                        )
                    }
                }
            }

            // Center Prayer Callout
            Box(contentAlignment = Alignment.Center) {
                RoyalCrescentGlow(
                    modifier = Modifier.size(280.dp),
                    glowColor = ChampagneGold,
                    maxAlpha = 0.22f
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = 12.dp)
                ) {
                    Text(
                        text = "اللهُ أَكْبَرُ • اللهُ أَكْبَرُ",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = AmiriFontFamily,
                            fontSize = 24.sp
                        ),
                        color = ChampagneGold.copy(alpha = 0.95f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "أذان $prayerName",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = AmiriFontFamily,
                            fontSize = 44.sp,
                            lineHeight = 56.sp
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = prayerTime.ifBlank { currentClockText },
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = TajawalFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp
                    ),
                    color = ChampagneGold
                )
                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = RoyalDarkGreen.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, royalGoldBrush(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = ChampagneGold,
                            modifier = Modifier.size(18.dp)
                        )
                        val resolvedMuezzin = muezzinName.ifBlank {
                            playbackState.activeMuezzinName.orEmpty().ifBlank { "المؤذن المختار" }
                        }
                        val statusLabel = when {
                            isPreview -> "معاينة مرئية"
                            playbackState.status == AdhanPlaybackStatus.PLAYING -> "جاري رفع الأذان"
                            playbackState.status == AdhanPlaybackStatus.FALLBACK_PLAYING -> "تشغيل صوت الأذان الاحتياطي"
                            playbackState.status == AdhanPlaybackStatus.LOADING -> "جاري تجهيز الصوت..."
                            else -> "إشعار الصلاة"
                        }
                        Text(
                            text = "$resolvedMuezzin • $statusLabel",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = TajawalFontFamily),
                            color = Color.White
                        )
                    }
                }
            }
            }

            // Bottom Actions: Stop / Dismiss & Snooze
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onStopAndDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("adhan_popup_stop_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AntiqueGold,
                        contentColor = ObsidianBlack
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsOff,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPreview) "إغلاق المعاينة" else "إيقاف الأذان وإغلاق",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = TajawalFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                OutlinedButton(
                    onClick = { onSnooze(settings.snoozeMinutes) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("adhan_popup_snooze_button"),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.2.dp, ChampagneGold.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = ChampagneGold,
                        containerColor = ObsidianBlack.copy(alpha = 0.45f)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Snooze,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "غفوة وتذكير بعد ${settings.snoozeMinutes} دقائق",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = TajawalFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}
