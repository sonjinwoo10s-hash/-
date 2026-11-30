package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.HisnCategory
import com.example.data.model.PostPrayerMode
import com.example.data.repository.OfflineAdhkarRepository
import com.example.ui.components.performKeyTapHaptic
import com.example.ui.theme.DeepGreen
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalIslamicColors
import com.example.ui.theme.SoftGold

@Composable
internal fun HisnDhikrReaderScreen(
    category: HisnCategory,
    remainingCounts: Map<String, Int>,
    favoriteAzkarIds: Set<String>,
    isCategoryBookmarked: Boolean,
    fontSizeSp: Float,
    activePostPrayerMode: PostPrayerMode,
    isPostPrayerModeAuto: Boolean,
    onBack: () -> Unit,
    onToggleCategoryBookmark: () -> Unit,
    onSelectPostPrayerMode: (PostPrayerMode?) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onDecrementZikr: (String) -> Unit,
    onResetSingleZikr: (String) -> Unit,
    onResetCategory: () -> Unit,
    onToggleFavoriteZikr: (String) -> Unit,
    onShowToast: (String) -> Unit
) {
    val islamic = LocalIslamicColors.current
    val context = LocalContext.current
    val view = LocalView.current

    BackHandler(onBack = onBack)

    val displayedItems = remember(category, activePostPrayerMode) {
        OfflineAdhkarRepository.resolveCategoryItems(category, activePostPrayerMode)
    }

    val completedCount = displayedItems.count { item ->
        (remainingCounts[item.id] ?: item.requiredCount) == 0
    }
    val allCompleted = displayedItems.isNotEmpty() && completedCount == displayedItems.size
    val fraction = if (displayedItems.isEmpty()) 0f else completedCount.toFloat() / displayedItems.size.toFloat()
    val animatedFraction by animateFloatAsState(targetValue = fraction, label = "reader_progress")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("hisn_dhikr_reader_screen")
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Emerald & Gold Reader Top Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(DeepGreen, EmeraldGreen, Color(0xFF157A5C))
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("hisn_reader_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.hisn_reader_back),
                            tint = Color.White
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = category.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$completedCount / ${displayedItems.size} مكتمل",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFF6DF99),
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(
                        onClick = {
                            performKeyTapHaptic(view)
                            onToggleCategoryBookmark()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("hisn_reader_category_bookmark")
                    ) {
                        Icon(
                            imageVector = if (isCategoryBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = stringResource(
                                if (isCategoryBookmarked) R.string.hisn_category_bookmark_remove
                                else R.string.hisn_category_bookmark_add
                            ),
                            tint = if (isCategoryBookmarked) Color(0xFFF6DF99) else Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                LinearProgressIndicator(
                    progress = { animatedFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(50)),
                    color = SoftGold,
                    trackColor = Color.White.copy(alpha = 0.22f)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Controls Bar: Font Size Controls (+/-) + Reset Category Counter Button ("إعادة العداد")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            HisnFontSizeStepper(
                fontSizeSp = fontSizeSp,
                onFontSizeChange = onFontSizeChange
            )

            MiniActionPill(
                icon = Icons.Default.Refresh,
                label = stringResource(R.string.hisn_reset_counter),
                onClick = {
                    performKeyTapHaptic(view)
                    onResetCategory()
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 26.dp),
            modifier = Modifier
                .weight(1f)
                .testTag("hisn_reader_list")
        ) {
            if (category.isPostPrayer) {
                item(key = "post_prayer_banner") {
                    PostPrayerModeBanner(
                        activeMode = activePostPrayerMode,
                        isAutoMode = isPostPrayerModeAuto,
                        onSelectMode = onSelectPostPrayerMode
                    )
                }
            }

            items(displayedItems, key = { it.id }) { zikr ->
                val remaining = remainingCounts[zikr.id] ?: zikr.requiredCount
                val isFavorite = zikr.id in favoriteAzkarIds
                HisnZikrInteractiveCard(
                    zikr = zikr,
                    remaining = remaining,
                    isFavorite = isFavorite,
                    fontSizeSp = fontSizeSp,
                    showCategoryBadge = false,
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
                    }
                )
            }

            if (allCompleted) {
                item(key = "category_completed_card") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = islamic.emeraldSoft),
                        border = BorderStroke(1.3.dp, islamic.gold.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hisn_reader_completed_banner")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "تم إتمام الأذكار",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "تقبّل الله منك! أتممت جميع أذكار هذا الباب",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = {
                                    performKeyTapHaptic(view)
                                    onResetCategory()
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.testTag("hisn_reader_reset_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.hisn_reset_counter),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
