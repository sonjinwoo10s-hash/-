package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.PostPrayerMode
import com.example.data.model.ZikrItem
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.DeepGreen
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LocalIslamicColors
import com.example.ui.theme.SoftGold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun hisnCategoryIcon(categoryName: String): ImageVector = when {
    categoryName.contains("الصباح") -> Icons.Default.WbSunny
    categoryName.contains("المساء") -> Icons.Default.NightsStay
    categoryName.contains("الصلاة والوضوء") -> Icons.Default.Mosque
    categoryName.contains("بعد الصلاة") -> Icons.Default.AutoAwesome
    categoryName.contains("النوم") -> Icons.Default.Bedtime
    categoryName.contains("الاستيقاظ") -> Icons.Default.LightMode
    categoryName.contains("المنزل") || categoryName.contains("السفر") -> Icons.Default.Home
    else -> Icons.Default.Favorite
}

@Composable
internal fun HisnAlMuslimHeroBanner(
    totalCount: Int,
    favoritesCount: Int,
    onOpenFavorites: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hisn_hero_banner")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(DeepGreen, EmeraldGreen, Color(0xFF157A5C))
                    )
                )
        ) {
            // Subtle Islamic 8-pointed star watermark geometry
            Canvas(modifier = Modifier.matchParentSize()) {
                val starColor = SoftGold.copy(alpha = 0.13f)
                val cx = size.width * 0.12f
                val cy = size.height * 0.5f
                val outerR = size.height * 0.62f
                val innerR = outerR * 0.48f
                val path = Path()
                for (i in 0 until 16) {
                    val angle = (i * PI / 8.0)
                    val r = if (i % 2 == 0) outerR else innerR
                    val x = cx + (r * cos(angle)).toFloat()
                    val y = cy + (r * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path = path, color = starColor, style = Stroke(width = 1.5.dp.toPx()))
                drawCircle(
                    color = SoftGold.copy(alpha = 0.08f),
                    radius = outerR * 1.15f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SoftGold.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MenuBook,
                            contentDescription = null,
                            tint = Color(0xFFF6DF99),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.hisn_al_muslim_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = if (totalCount > 0) {
                                "${stringResource(R.string.hisn_al_muslim_subtitle)} • $totalCount ذكراً"
                            } else {
                                stringResource(R.string.hisn_al_muslim_subtitle)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Quick-access Favorites Counter Pill
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, SoftGold.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenFavorites)
                        .testTag("hisn_hero_favorites_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bookmark,
                            contentDescription = stringResource(R.string.hisn_favorites_tab),
                            tint = Color(0xFFF6DF99),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = favoritesCount.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun HisnSearchBar(
    query: String,
    placeholder: String,
    testTagName: String,
    onQueryChange: (String) -> Unit
) {
    val islamic = LocalIslamicColors.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodySmall,
                color = islamic.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.testTag("${testTagName}_clear")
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
            .testTag(testTagName)
    )
}

@Composable
internal fun HisnFontSizeStepper(
    fontSizeSp: Float,
    onFontSizeChange: (Float) -> Unit
) {
    val islamic = LocalIslamicColors.current
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, islamic.border)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(enabled = fontSizeSp > 16f) {
                        onFontSizeChange((fontSizeSp - 2f).coerceAtLeast(16f))
                    }
                    .testTag("hisn_font_decrease"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "أ-",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (fontSizeSp > 16f) MaterialTheme.colorScheme.primary else islamic.textMuted
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(enabled = fontSizeSp < 32f) {
                        onFontSizeChange((fontSizeSp + 2f).coerceAtMost(32f))
                    }
                    .testTag("hisn_font_increase"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "أ+",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (fontSizeSp < 32f) MaterialTheme.colorScheme.primary else islamic.textMuted
                )
            }
        }
    }
}

@Composable
internal fun PostPrayerModeBanner(
    activeMode: PostPrayerMode,
    isAutoMode: Boolean,
    onSelectMode: (PostPrayerMode?) -> Unit
) {
    val islamic = LocalIslamicColors.current
    val modeIcon = when (activeMode) {
        PostPrayerMode.FAJR -> Icons.Default.WbSunny
        PostPrayerMode.MAGHRIB -> Icons.Default.NightsStay
        PostPrayerMode.OTHER -> Icons.Default.Schedule
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("post_prayer_mode_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(islamic.emeraldSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = modeIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isAutoMode) activeMode.autoBannerTitle else activeMode.manualBannerTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = activeMode.windowHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = islamic.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!isAutoMode) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = islamic.goldSoft,
                        border = BorderStroke(1.dp, islamic.gold.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onSelectMode(null) }
                            .testTag("post_prayer_mode_auto_reset")
                    ) {
                        Text(
                            text = "تلقائي",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = islamic.goldText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Manual toggle buttons/chips: الفجر / المغرب / باقي الصلوات
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PostPrayerMode.entries.forEach { mode ->
                    val selected = mode == activeMode
                    val chipBg by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else islamic.cardAlt,
                        label = "post_prayer_chip_bg_${mode.name}"
                    )
                    val chipText by animateColorAsState(
                        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                        label = "post_prayer_chip_text_${mode.name}"
                    )
                    val chipBorder by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else islamic.border,
                        label = "post_prayer_chip_border_${mode.name}"
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = chipBg,
                        border = BorderStroke(1.dp, chipBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectMode(mode) }
                            .testTag("post_prayer_mode_${mode.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = chipText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HisnZikrInteractiveCard(
    zikr: ZikrItem,
    remaining: Int,
    isFavorite: Boolean,
    fontSizeSp: Float,
    showCategoryBadge: Boolean,
    onTap: () -> Unit,
    onToggleFavorite: () -> Unit,
    onResetSingle: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onCategoryClick: ((String) -> Unit)? = null
) {
    val islamic = LocalIslamicColors.current
    val isCompleted = remaining == 0
    val progress = ((zikr.requiredCount - remaining).toFloat() / zikr.requiredCount.toFloat())
        .coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(targetValue = progress, label = "zikr_ring")
    val cardBg by animateColorAsState(
        targetValue = if (isCompleted) islamic.emeraldSoft else MaterialTheme.colorScheme.surface,
        label = "zikr_card_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isCompleted -> MaterialTheme.colorScheme.primary
            isFavorite -> islamic.gold.copy(alpha = 0.55f)
            else -> islamic.border
        },
        label = "zikr_card_border"
    )
    val bookmarkTint by animateColorAsState(
        targetValue = if (isFavorite) islamic.gold else islamic.textMuted,
        label = "zikr_fav_tint"
    )
    val ringColor = if (isCompleted) islamic.gold else MaterialTheme.colorScheme.primary
    val trackColor = islamic.border

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("zikr_card_${zikr.id}")
            .clickable(onClick = onTap),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(if (isFavorite && !isCompleted) 1.3.dp else 1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 14.dp)) {
            // Top bar: Title / Category badge + Favorite, Copy, Share, Reset controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (showCategoryBadge && zikr.categoryName.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = islamic.emeraldSoft,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .then(
                                    if (onCategoryClick != null) {
                                        Modifier.clickable { onCategoryClick(zikr.categoryName) }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = hisnCategoryIcon(zikr.categoryName),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = zikr.categoryName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (zikr.title.isNotBlank()) {
                        Text(
                            text = zikr.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val modeBadge = zikr.prayerModeBadgeLabel()
                    if (modeBadge != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = islamic.goldSoft,
                            border = BorderStroke(1.dp, islamic.gold.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = modeBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = islamic.goldText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (remaining < zikr.requiredCount) {
                        IconButton(
                            onClick = onResetSingle,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("zikr_reset_${zikr.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "إعادة تصفير الذكر",
                                tint = islamic.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("zikr_copy_${zikr.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "نسخ الذكر",
                            tint = islamic.textMuted,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("zikr_share_${zikr.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "مشاركة الذكر",
                            tint = islamic.textMuted,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("zikr_favorite_${zikr.id}")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = stringResource(
                                if (isFavorite) R.string.hisn_bookmark_remove else R.string.hisn_bookmark_add
                            ),
                            tint = bookmarkTint,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Dhikr Arabic Text
            Text(
                text = zikr.text,
                fontFamily = AmiriFontFamily,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp * 1.78f).sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(end = 4.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = islamic.border)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (zikr.virtue.isNotBlank()) {
                        Text(
                            text = zikr.virtue,
                            style = MaterialTheme.typography.bodySmall,
                            color = islamic.textMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isCompleted) {
                            "تم إتمام التكرار (${zikr.requiredCount})"
                        } else {
                            "التكرار المطلوب: ${zikr.requiredCount} • اضغط على البطاقة للعدّ"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = if (isCompleted) MaterialTheme.colorScheme.primary else islamic.goldText
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Smooth Circular Progress Ring
                Box(
                    modifier = Modifier.size(56.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
                        drawCircle(color = trackColor, style = stroke)
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = animatedProgress * 360f,
                            useCenter = false,
                            style = stroke
                        )
                    }
                    if (isCompleted) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "مكتمل",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Text(
                            text = remaining.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
