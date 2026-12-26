package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AdhanBackgroundKind
import com.example.data.local.AdhanVisualPrefs
import com.example.data.local.AdhanVisualSettings
import com.example.ui.components.RoyalGoldFrameCard
import com.example.ui.components.RoyalHeroImage
import com.example.ui.components.royalGoldBrush
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.LocalIslamicColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalDarkGreen

@Composable
fun AdhanVisualSettingsModal(
    activeMuezzinName: String,
    onClose: () -> Unit,
    onSaved: (AdhanVisualSettings) -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val islamic = LocalIslamicColors.current
    var settings by remember { mutableStateOf(AdhanVisualPrefs.load(context)) }

    fun update(block: (AdhanVisualSettings) -> AdhanVisualSettings) {
        val next = block(settings)
        settings = next
        AdhanVisualPrefs.save(context, next)
        onSaved(next)
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("adhan_visual_settings_modal"),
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
                    .padding(horizontal = 16.dp, vertical = 14.dp)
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
                                .testTag("close_adhan_visual_modal")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "إغلاق",
                                tint = ChampagneGold
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "واجهة الأذان الملكية",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "تخصيص شاشة الأذان المنبثقة والخلفيات ثلاثية الأبعاد",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    RoyalGoldFrameCard(showPatternOverlay = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تفعيل شاشة الأذان بملء الشاشة",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "تظهر فوق شاشة القفل عند دخول وقت الصلاة مع أزرار الإيقاف والغفوة",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = islamic.textMuted
                                )
                            }
                            Switch(
                                checked = settings.popupEnabled,
                                onCheckedChange = { checked -> update { it.copy(popupEnabled = checked) } }
                            )
                        }
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "في أندرويد 14+: إذا أُوقف إذن التنبيه بملء الشاشة من إعدادات النظام، فسيظهر الأذان كإشعار بارز مع استمرار الصوت طبيعياً.",
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.textMuted
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.BatterySaver, contentDescription = null, tint = islamic.goldText)
                                Column {
                                    Text(
                                        text = "وضع توفير البطارية (خلفية ثابتة)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "مُفعّل افتراضياً لعرض صور المساجد ثلاثية الأبعاد دون استهلاك الطاقة",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = islamic.textMuted
                                    )
                                }
                            }
                            Switch(
                                checked = settings.batterySaverStaticDefault,
                                onCheckedChange = { checked ->
                                    update { it.copy(batterySaverStaticDefault = checked, videoBackgroundEnabled = if (checked) false else it.videoBackgroundEnabled) }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "مدة الغفوة: ${settings.snoozeMinutes} دقائق",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(3, 5, 10, 15).forEach { mins ->
                                val selected = settings.snoozeMinutes == mins
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) AntiqueGold else islamic.cardAlt,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { update { it.copy(snoozeMinutes = mins) } }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "$mins د",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) ObsidianBlack else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "اختر خلفية الأذان",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                items(AdhanVisualPrefs.presets, key = { it.id }) { preset ->
                    val selected = settings.selectedPresetId == preset.id
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            brush = royalGoldBrush(if (selected) 0.9f else 0.3f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                update {
                                    it.copy(
                                        selectedPresetId = preset.id,
                                        videoBackgroundEnabled = preset.kind == AdhanBackgroundKind.LICENSED_VIDEO_URL && !it.batterySaverStaticDefault
                                    )
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RoyalHeroImage(
                                drawableRes = preset.fallbackDrawableRes,
                                contentDescription = preset.titleArabic,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.titleArabic,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = preset.subtitleArabic,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = islamic.textMuted
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "محددة",
                                    tint = AntiqueGold
                                )
                            }
                        }
                    }
                }

                if (settings.selectedPresetId == "custom_licensed_video") {
                    item {
                        RoyalGoldFrameCard {
                            Text(
                                text = "رابط فيديو إسلامي مرخّص (HTTPS أو محلي)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = settings.customVideoUrl,
                                onValueChange = { url ->
                                    update { it.copy(customVideoUrl = url, videoBackgroundEnabled = AdhanVisualPrefs.isSafeVideoUrl(url), batterySaverStaticDefault = false) }
                                },
                                placeholder = { Text("https://.../mosque_ambience.mp4") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "يُعرض الفيديو بدون صوت مع العودة تلقائياً للخلفية الثابتة إذا تعذّر التحميل.",
                                style = MaterialTheme.typography.labelSmall,
                                color = islamic.textMuted
                            )
                        }
                    }
                }

                item {
                    Button(
                        onClick = {
                            val previewIntent = Intent(context, AdhanPopupActivity::class.java).apply {
                                putExtra(AdhanPopupActivity.EXTRA_PRAYER_NAME, "المغرب")
                                putExtra(AdhanPopupActivity.EXTRA_PRAYER_TIME, "06:18")
                                putExtra(AdhanPopupActivity.EXTRA_MUEZZIN_NAME, activeMuezzinName)
                                putExtra(AdhanPopupActivity.EXTRA_IS_PREVIEW, true)
                            }
                            context.startActivity(previewIntent)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("preview_adhan_popup_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RoyalDarkGreen,
                            contentColor = ChampagneGold
                        )
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("معاينة شاشة الأذان الآن", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
