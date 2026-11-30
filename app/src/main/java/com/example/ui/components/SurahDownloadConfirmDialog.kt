package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ReciterOption
import com.example.ui.theme.LocalIslamicColors

data class SurahDownloadConfirmState(
    val surahNumber: Int,
    val surahName: String,
    val reciter: ReciterOption,
    val streamUrl: String,
    val isFetchingSize: Boolean = true,
    val formattedSize: String? = null,
    val isEstimatedSize: Boolean = false
)

@Composable
fun SurahDownloadConfirmDialog(
    state: SurahDownloadConfirmState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val islamic = LocalIslamicColors.current
    val displaySurahLabel = formatSurahLabelWithoutDuplicatePrefix(state.surahName)
    val sizeDisplay = when {
        state.isFetchingSize -> stringResource(R.string.surah_download_calculating_size)
        !state.formattedSize.isNullOrBlank() && state.isEstimatedSize -> "${state.formattedSize} (تقديري)"
        !state.formattedSize.isNullOrBlank() -> state.formattedSize
        else -> "غير محدد"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Default.Download,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.surah_download_confirm_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("surah_download_confirm_title")
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "هل تريد تحميل $displaySurahLabel بصوت ${state.reciter.arabicName}؟",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = islamic.goldSoft,
                    border = BorderStroke(1.dp, islamic.gold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storage,
                            contentDescription = null,
                            tint = islamic.goldText,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "حجم الملف:",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = islamic.goldText
                        )
                        if (state.isFetchingSize) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = sizeDisplay,
                                style = MaterialTheme.typography.labelMedium,
                                color = islamic.textMuted,
                                modifier = Modifier.testTag("surah_download_size_label")
                            )
                        } else {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = sizeDisplay,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("surah_download_size_label")
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_surah_download_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.surah_download_now),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("cancel_surah_download_button")
            ) {
                Text(
                    text = stringResource(R.string.surah_download_cancel),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

private fun formatSurahLabelWithoutDuplicatePrefix(rawName: String): String {
    val trimmed = rawName.trim()
    if (trimmed.isEmpty()) return "السورة"
    val strippedDiacritics = trimmed.replace(Regex("[\u064B-\u065F\u0670\u0640]"), "")
    return if (strippedDiacritics.startsWith("سورة")) {
        trimmed
    } else {
        "سورة $trimmed"
    }
}
