package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.AudioPlayerState
import com.example.audio.QuranPlaybackSpeeds
import com.example.audio.QuranRepeatMode
import com.example.ui.theme.AmiriQuranFontFamily
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalDarkGreen
import com.example.ui.theme.TajawalFontFamily
import java.util.Locale

@Composable
fun QuranFullPlayerSheet(
    visible: Boolean,
    audioState: AudioPlayerState,
    onDismiss: () -> Unit,
    onTogglePlay: () -> Unit,
    onPreviousSurah: () -> Unit,
    onNextSurah: () -> Unit,
    onSeekByMs: (Int) -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSelectPlaybackSpeed: (Float) -> Unit,
    onCycleRepeatMode: () -> Unit,
    onSetSleepTimerMinutes: (Int?) -> Unit,
    onDownloadMp3: () -> Unit,
    onOpenReciterLibrary: () -> Unit,
    isCurrentSurahDownloaded: Boolean = false,
    isCurrentSurahDownloading: Boolean = false,
    downloadProgress: Float? = null
) {
    AnimatedVisibility(
        visible = visible && audioState.loadedSurahNumber != null,
        enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut()
    ) {
        val surahNum = audioState.loadedSurahNumber ?: return@AnimatedVisibility
        val view = LocalView.current
        var showSleepMenu by remember { mutableStateOf(false) }

        BackHandler(enabled = visible) { onDismiss() }

        val durationMs = audioState.durationMs.coerceAtLeast(0)
        val positionMs = audioState.currentPositionMs.coerceIn(0, durationMs.coerceAtLeast(audioState.currentPositionMs))
        val remainingMs = (durationMs - positionMs).coerceAtLeast(0)
        val fraction = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF06382B),
                            RoyalDarkGreen,
                            Color(0xFF051C16),
                            ObsidianBlack
                        )
                    )
                )
                .testTag("quran_full_player_sheet")
        ) {
            RoyalGeometricPatternOverlay(
                modifier = Modifier.fillMaxSize(),
                color = ChampagneGold,
                alpha = 0.045f,
                cellSizeDp = 62.dp
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("full_player_collapse_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "تصغير المشغل",
                                tint = ChampagneGold
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "الاستماع إلى القرآن الكريم",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = TajawalFontFamily),
                            color = ChampagneGold.copy(alpha = 0.9f)
                        )
                        Text(
                            text = "سورة رقم $surahNum من ١١٤",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }

                    IconButton(
                        onClick = onDownloadMp3,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("full_player_download_button")
                    ) {
                        when {
                            isCurrentSurahDownloading -> CircularProgressIndicator(
                                progress = { (downloadProgress ?: 0f).coerceIn(0f, 1f) },
                                modifier = Modifier.size(22.dp),
                                color = ChampagneGold,
                                strokeWidth = 2.4.dp
                            )
                            isCurrentSurahDownloaded || audioState.isPlayingOffline -> Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "محمّلة للعمل أوفلاين",
                                tint = Color(0xFF4ADE80)
                            )
                            else -> Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "تحميل السورة أوفلاين",
                                tint = ChampagneGold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Royal 3D Framed Medallion Artwork
                RoyalProgressRing(
                    progress = fraction,
                    size = 248.dp,
                    strokeWidth = 5.dp,
                    trackColor = AntiqueGold.copy(alpha = 0.22f)
                ) {
                    Surface(
                        modifier = Modifier.size(224.dp),
                        shape = CircleShape,
                        shadowElevation = 14.dp,
                        border = BorderStroke(1.5.dp, royalGoldBrush(alpha = 0.72f))
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            RoyalHeroImage(
                                drawableRes = R.drawable.img_royal_quran_stand,
                                contentDescription = "المصحف الشريف",
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                ObsidianBlack.copy(alpha = 0.55f)
                                            )
                                        )
                                    )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Surah Title & Reciter Badge
                Text(
                    text = audioState.loadedSurahName.ifBlank { "سورة رقم $surahNum" },
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = AmiriQuranFontFamily,
                        fontSize = 30.sp,
                        lineHeight = 44.sp
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = AntiqueGold.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .testTag("full_player_reciter_picker_button")
                        .clickable(onClick = onOpenReciterLibrary)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RecordVoiceOver,
                            contentDescription = "تغيير القارئ",
                            tint = ChampagneGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = audioState.selectedReciter.arabicName,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = TajawalFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ChampagneGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${audioState.selectedReciter.riwayahName} • اضغط لتبديل القارئ",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Interactive Seekbar + Elapsed / Remaining mm:ss
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Slider(
                            value = fraction,
                            onValueChange = onSeekFraction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("full_player_seek_slider"),
                            colors = SliderDefaults.colors(
                                thumbColor = ChampagneGold,
                                activeTrackColor = AntiqueGold,
                                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatMmSs(positionMs),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = TajawalFontFamily),
                                color = ChampagneGold
                            )
                            Text(
                                text = "-${formatMmSs(remainingMs)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = TajawalFontFamily),
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Primary Transport Row: Prev, -10s, Play/Pause, +10s, Next
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPreviousSurah,
                        enabled = surahNum > 1,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("full_player_prev_surah")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "السورة السابقة",
                            tint = if (surahNum > 1) Color.White else Color.White.copy(alpha = 0.3f),
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    IconButton(
                        onClick = { onSeekByMs(-10_000) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("full_player_rewind_10")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay10,
                            contentDescription = "رجوع 10 ثوانٍ",
                            tint = ChampagneGold,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("full_player_play_pause")
                            .clickable(enabled = !audioState.isBuffering) {
                                performKeyTapHaptic(view)
                                onTogglePlay()
                            },
                        shape = CircleShape,
                        color = AntiqueGold,
                        shadowElevation = 10.dp,
                        border = BorderStroke(1.5.dp, ChampagneGold)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (audioState.isBuffering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = ObsidianBlack,
                                    strokeWidth = 3.dp
                                )
                            } else {
                                Icon(
                                    imageVector = if (audioState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (audioState.isPlaying) "إيقاف مؤقت" else "تشغيل",
                                    tint = ObsidianBlack,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { onSeekByMs(10_000) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("full_player_forward_10")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Forward10,
                            contentDescription = "تقديم 10 ثوانٍ",
                            tint = ChampagneGold,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    IconButton(
                        onClick = onNextSurah,
                        enabled = surahNum < 114,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("full_player_next_surah")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = "السورة التالية",
                            tint = if (surahNum < 114) Color.White else Color.White.copy(alpha = 0.3f),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Speed chips row
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(QuranPlaybackSpeeds.options) { speed ->
                        val selected = audioState.playbackSpeed == speed
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) AntiqueGold else Color.White.copy(alpha = 0.10f),
                            border = BorderStroke(
                                1.dp,
                                if (selected) ChampagneGold else AntiqueGold.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("full_speed_chip_${QuranPlaybackSpeeds.formatLabel(speed)}")
                                .clickable { onSelectPlaybackSpeed(speed) }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = QuranPlaybackSpeeds.formatLabel(speed),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) ObsidianBlack else Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Secondary Tools Row: Repeat Mode & Sleep Timer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("full_player_repeat_button")
                            .clickable(onClick = onCycleRepeatMode),
                        shape = RoundedCornerShape(14.dp),
                        color = if (audioState.repeatMode != QuranRepeatMode.OFF) {
                            AntiqueGold.copy(alpha = 0.24f)
                        } else {
                            Color.White.copy(alpha = 0.08f)
                        },
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (audioState.repeatMode == QuranRepeatMode.ONE) {
                                    Icons.Default.RepeatOne
                                } else {
                                    Icons.Default.Repeat
                                },
                                contentDescription = "وضع التكرار",
                                tint = ChampagneGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = audioState.repeatMode.arabicLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = TajawalFontFamily),
                                color = ChampagneGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("full_player_sleep_timer_button")
                            .clickable { showSleepMenu = !showSleepMenu },
                        shape = RoundedCornerShape(14.dp),
                        color = if (audioState.sleepTimerRemainingSeconds > 0) {
                            AntiqueGold.copy(alpha = 0.24f)
                        } else {
                            Color.White.copy(alpha = 0.08f)
                        },
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bedtime,
                                contentDescription = "مؤقت النوم",
                                tint = ChampagneGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (audioState.sleepTimerRemainingSeconds > 0) {
                                    "النوم: ${formatMmSs(audioState.sleepTimerRemainingSeconds * 1000)}"
                                } else {
                                    "مؤقت النوم"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = TajawalFontFamily),
                                color = ChampagneGold,
                                maxLines = 1
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showSleepMenu) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(null to "إيقاف", 15 to "15 د", 30 to "30 د", 60 to "60 د").forEach { (mins, label) ->
                            val selected = audioState.sleepTimerMinutes == mins
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) AntiqueGold else Color.White.copy(alpha = 0.1f),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable {
                                        onSetSleepTimerMinutes(mins)
                                        showSleepMenu = false
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) ObsidianBlack else Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                if (!audioState.errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x33FF9800),
                        border = BorderStroke(1.dp, Color(0x66FF9800)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = audioState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFFE0B2),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

private fun formatMmSs(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val m = totalSec / 60
    val s = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", m, s)
}
