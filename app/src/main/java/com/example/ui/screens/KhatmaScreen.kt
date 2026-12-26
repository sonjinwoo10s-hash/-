package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.KhatmaStore
import com.example.data.model.KhatmaPlan
import com.example.data.model.KhatmaUnit
import com.example.ui.components.RoyalBadgePill
import com.example.ui.components.RoyalGoldFrameCard
import com.example.ui.components.RoyalHeroBanner
import com.example.ui.components.RoyalProgressRing
import com.example.ui.components.RoyalSectionHeader
import com.example.ui.components.royalGoldBrush
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.LocalIslamicColors
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalDarkGreen
import com.example.ui.vfx.RoyalCelebrationBurst
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun KhatmaScreen(
    onClose: () -> Unit,
    onOpenMushafPage: (Int) -> Unit,
    onShowToast: (String) -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val islamic = LocalIslamicColors.current

    var plans by remember { mutableStateOf(KhatmaStore.loadPlans(context)) }
    var activePlanId by remember {
        mutableStateOf(KhatmaStore.getActivePlanId(context) ?: plans.firstOrNull()?.id)
    }
    var showCreateForm by remember { mutableStateOf(plans.isEmpty()) }
    var newTitle by remember { mutableStateOf("ختمة مباركة") }
    var selectedPresetDays by remember { mutableIntStateOf(30) }
    var customDaysText by remember { mutableStateOf("") }
    var selectedUnit by remember { mutableStateOf(KhatmaUnit.PAGES) }
    var celebrationTrigger by remember { mutableIntStateOf(0) }

    val activePlan = remember(plans, activePlanId) {
        plans.firstOrNull { it.id == activePlanId } ?: plans.firstOrNull()
    }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale("ar")) }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("khatma_screen"),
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
                                .testTag("close_khatma_screen")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = ChampagneGold)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "ختمتي — متابعة ختم القرآن",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "مرتبطة بمصحف المدينة المنورة (٦٠٤ صفحات)",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                        }
                    }

                    IconButton(
                        onClick = { showCreateForm = !showCreateForm },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("toggle_create_khatma_button")
                    ) {
                        Icon(
                            imageVector = if (showCreateForm) Icons.Default.Close else Icons.Default.Add,
                            contentDescription = "إنشاء ختمة جديدة",
                            tint = ChampagneGold
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Banner
                item {
                    RoyalHeroBanner(
                        drawableRes = R.drawable.img_royal_quran_stand,
                        contentDescription = "مخطط ختمة القرآن الكريم",
                        height = 148.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            RoyalBadgePill(
                                text = if (plans.isEmpty()) "ابدأ رحلتك المباركة" else "${plans.size} ختمة محفوظة",
                                containerColor = AntiqueGold.copy(alpha = 0.24f),
                                contentColor = ChampagneGold
                            )
                            Column {
                                Text(
                                    text = activePlan?.title ?: "خطط ختم القرآن الكريم بمرونة",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "اختر المدة (٧، ١٥، ٣٠، ٤٠، ٦٠ يوماً أو مخصصة) مع إعادة الجدولة التلقائية",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampagneGold.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }

                // Active Plan Dashboard
                if (activePlan != null) {
                    item {
                        val todayRange = activePlan.todayReadingRange()
                        val estDate = dateFormat.format(Date(activePlan.estimatedCompletionMillis()))
                        val behind = activePlan.isBehindSchedule()

                        RoyalGoldFrameCard(
                            showPatternOverlay = true,
                            borderAlpha = 0.55f,
                            enableGoldSweep = activePlan.remainingPages <= 0
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    RoyalProgressRing(
                                        progress = activePlan.progressFraction,
                                        size = 112.dp,
                                        strokeWidth = 9.dp
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "${(activePlan.progressFraction * 100).toInt()}%",
                                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                                color = islamic.goldText
                                            )
                                            Text(
                                                text = "الجزء ${activePlan.currentJuz}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = islamic.textMuted
                                            )
                                        }
                                    }
                                    RoyalCelebrationBurst(
                                        triggerKey = celebrationTrigger,
                                        modifier = Modifier.size(132.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = activePlan.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "أتممت ${activePlan.completedPages} من ٦٠٤ صفحة • المتبقي ${activePlan.remainingPages}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = islamic.textMuted
                                    )
                                    Text(
                                        text = "الأيام المتبقية: ${activePlan.calculateDaysRemaining()} • الختم المتوقع: $estDate",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = AntiqueGold, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "سلسلة الالتزام: ${activePlan.streakDays} يوم",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = islamic.goldText
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Today's Reading Range Box
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = islamic.emeraldSoft,
                                border = BorderStroke(0.8.dp, islamic.goldBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = if (activePlan.remainingPages <= 0) {
                                            "مبارك! أتممت هذه الختمة الكريمة 🎉"
                                        } else {
                                            "ورد اليوم: من صفحة ${todayRange.first} إلى صفحة ${todayRange.last} (${todayRange.last - todayRange.first + 1} صفحة)"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (behind && activePlan.remainingPages > 0) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "أنت متأخر قليلاً عن الجدول — يمكنك إعادة توزيع الورد المتبقي بلطف.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = islamic.goldText
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onOpenMushafPage(todayRange.first) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("khatma_open_mushaf_button"),
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = RoyalDarkGreen,
                                                contentColor = ChampagneGold
                                            )
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("فتح في المصحف", fontWeight = FontWeight.Bold, maxLines = 1)
                                        }

                                        if (activePlan.remainingPages > 0) {
                                            Button(
                                                onClick = {
                                                    plans = KhatmaStore.markPagesCompleted(context, activePlan.id, todayRange.last)
                                                    celebrationTrigger++
                                                    onShowToast("تقبل الله طاعتك! تم تحديث تقدم الختمة ✓")
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("khatma_mark_complete_button"),
                                                shape = RoundedCornerShape(14.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = AntiqueGold,
                                                    contentColor = ObsidianBlack
                                                )
                                            ) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("تمت القراءة", fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        plans = KhatmaStore.recalculateCatchUp(context, activePlan.id)
                                        onShowToast("تمت إعادة جدولة الورد اليومي حسب الأيام المتبقية")
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("إعادة جدولة", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }

                                OutlinedButton(
                                    onClick = {
                                        plans = KhatmaStore.togglePause(context, activePlan.id)
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (activePlan.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (activePlan.isPaused) "استئناف" else "إيقاف مؤقت",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Create New Plan Form
                item {
                    AnimatedVisibility(visible = showCreateForm) {
                        RoyalGoldFrameCard(showPatternOverlay = false) {
                            Text(
                                text = "إنشاء خطة ختمة جديدة",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = newTitle,
                                onValueChange = { newTitle = it },
                                label = { Text("اسم الخطة (مثال: ختمة رمضان)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("مدة الختمة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf(7, 15, 30, 40, 60)) { days ->
                                    val selected = customDaysText.isBlank() && selectedPresetDays == days
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) AntiqueGold else islamic.cardAlt,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clickable {
                                                selectedPresetDays = days
                                                customDaysText = ""
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                                            Text(
                                                text = "$days يوم",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) ObsidianBlack else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = customDaysText,
                                onValueChange = { customDaysText = it.filter { ch -> ch.isDigit() }.take(3) },
                                label = { Text("أو عدد أيام مخصّص (مثال: 90)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("طريقة العرض المفضلة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                KhatmaUnit.entries.forEach { unit ->
                                    val selected = selectedUnit == unit
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) RoyalDarkGreen else islamic.cardAlt,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clickable { selectedUnit = unit }
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                            Text(
                                                text = unit.arabicLabel,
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
                            Button(
                                onClick = {
                                    val days = customDaysText.toIntOrNull()?.coerceIn(1, 365) ?: selectedPresetDays
                                    val created = KhatmaStore.createPlan(
                                        context = context,
                                        title = newTitle,
                                        totalDays = days,
                                        unit = selectedUnit
                                    )
                                    plans = KhatmaStore.loadPlans(context)
                                    activePlanId = created.id
                                    showCreateForm = false
                                    onShowToast("تم إنشاء خطة «${created.title}» (${created.recommendedPagesPerDay} صفحة/يوم)")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("create_khatma_confirm_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AntiqueGold,
                                    contentColor = ObsidianBlack
                                )
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("بدء الخطة الآن", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }

                // All Saved Plans Switcher
                if (plans.isNotEmpty()) {
                    item {
                        RoyalSectionHeader(title = "جميع الختمات المحفوظة (${plans.size})")
                    }
                    items(plans, key = { it.id }) { plan: KhatmaPlan ->
                        val isCurrent = plan.id == activePlan?.id
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isCurrent) islamic.emeraldSoft else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(if (isCurrent) 1.5.dp else 1.dp, royalGoldBrush(if (isCurrent) 0.7f else 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { activePlanId = plan.id }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(plan.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${plan.completedPages}/604 صفحة • ${(plan.progressFraction * 100).toInt()}% • ${plan.totalDays} يوم",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = islamic.textMuted
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        plans = KhatmaStore.deletePlan(context, plan.id)
                                        activePlanId = plans.firstOrNull()?.id
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف الخطة", tint = islamic.textMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
