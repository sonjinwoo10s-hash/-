package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioPlayerState
import com.example.audio.QuranPlaybackSpeeds
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalDarkGreen
import com.example.ui.theme.TajawalFontFamily
import java.util.Locale

@Composable
fun StickyQuranMiniPlayer(
    audioState: AudioPlayerState,
    onTogglePlay: () -> Unit,
    onPreviousSurah: () -> Unit,
    onNextSurah: () -> Unit,
    onSeek: (Float) -> Unit,
    onSelectPlaybackSpeed: (Float) -> Unit,
    onDownloadMp3: () -> Unit,
    onOpenReciterLibrary: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isCurrentSurahDownloaded: Boolean = false,
    isCurrentSurahDownloading: Boolean = false,
    downloadProgress: Float? = null,
    onExpand: (() -> Unit)? = null
) {
    val surahNum = audioState.loadedSurahNumber ?: return
    val view = LocalView.current
    var showSpeedChips by remember { mutableStateOf(false) }

    val fraction = if (audioState.durationMs > 0) {
        (audioState.currentPositionMs.toFloat() / audioState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("sticky_quran_mini_player"),
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, royalGoldBrush(alpha = 0.62f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(ObsidianBlack, RoyalDarkGreen, Color(0xFF0A4A39))
                    )
                )
        ) {
            // Thin top metallic gold progress indicator (Quranify-style)
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = ChampagneGold,
                trackColor = Color.White.copy(alpha = 0.14f)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { (onExpand ?: onOpenReciterLibrary)() }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Expand chevron indicator
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(AntiqueGold.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ExpandLess,
                        contentDescription = "فتح المشغل الكامل",
                        tint = ChampagneGold,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Surah Title + Exact Reciter + Riwayah/Style
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = audioState.loadedSurahName.ifBlank { "سورة رقم $surahNum" },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = TajawalFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.RecordVoiceOver,
                            contentDescription = null,
                            tint = ChampagneGold,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = buildString {
                                append(audioState.selectedReciter.arabicName)
                                append(" • ")
                                append(audioState.selectedReciter.riwayahName)
                                if (isCurrentSurahDownloading) {
                                    val pct = downloadProgress?.let { (it * 100).toInt().coerceIn(0, 100) }
                                    append(if (pct != null && pct > 0) " • $pct%" else " • تحميل...")
                                } else if (audioState.isPlayingOffline || isCurrentSurahDownloaded) {
                                    append(" • أوفلاين")
                                } else if (audioState.isBuffering) {
                                    append(" • تجهيز...")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = ChampagneGold.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Quick Play / Pause button (48.dp touch target)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mini_player_play_pause")
                        .clickable(enabled = !audioState.isBuffering) {
                            performKeyTapHaptic(view)
                            onTogglePlay()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(AntiqueGold),
                        contentAlignment = Alignment.Center
                    ) {
                        if (audioState.isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.2.dp,
                                color = ObsidianBlack
                            )
                        } else {
                            Icon(
                                imageVector = if (audioState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (audioState.isPlaying) "إيقاف مؤقت" else "تشغيل",
                                tint = ObsidianBlack,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Close button (48.dp touch target)
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mini_player_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إغلاق المشغل",
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Compact bottom utility strip (prev/next, time, download, speed)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onPreviousSurah,
                        enabled = surahNum > 1,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("mini_player_prev_surah")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "السورة السابقة",
                            tint = if (surahNum > 1) Color.White else Color.White.copy(alpha = 0.3f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onNextSurah,
                        enabled = surahNum < 114,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("mini_player_next_surah")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = "السورة التالية",
                            tint = if (surahNum < 114) Color.White else Color.White.copy(alpha = 0.3f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = "${fmtMs(audioState.currentPositionMs)} / ${fmtMs(audioState.durationMs)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (showSpeedChips || audioState.playbackSpeed != 1.0f) AntiqueGold else Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .testTag("mini_player_speed_button")
                            .clickable { showSpeedChips = !showSpeedChips }
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = QuranPlaybackSpeeds.formatLabel(audioState.playbackSpeed),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = if (showSpeedChips || audioState.playbackSpeed != 1.0f) ObsidianBlack else Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDownloadMp3,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("mini_player_download_button")
                    ) {
                        when {
                            isCurrentSurahDownloading -> CircularProgressIndicator(
                                progress = { (downloadProgress ?: 0f).coerceIn(0f, 1f) },
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = ChampagneGold
                            )
                            isCurrentSurahDownloaded || audioState.isPlayingOffline -> Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "تم تحميل السورة",
                                tint = Color(0xFF4ADE80),
                                modifier = Modifier.size(17.dp)
                            )
                            else -> Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "تحميل السورة",
                                tint = ChampagneGold,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showSpeedChips) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(QuranPlaybackSpeeds.options) { speed ->
                        val selected = audioState.playbackSpeed == speed
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) AntiqueGold else Color.White.copy(alpha = 0.14f),
                            modifier = Modifier
                                .testTag("mini_speed_chip_${QuranPlaybackSpeeds.formatLabel(speed)}")
                                .clickable {
                                    onSelectPlaybackSpeed(speed)
                                    showSpeedChips = false
                                }
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = QuranPlaybackSpeeds.formatLabel(speed),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) ObsidianBlack else Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!audioState.errorMessage.isNullOrBlank()) {
                Text(
                    text = audioState.errorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFFD599),
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                )
            }
        }
    }
}

private fun fmtMs(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val m = totalSec / 60
    val s = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", m, s)
}
