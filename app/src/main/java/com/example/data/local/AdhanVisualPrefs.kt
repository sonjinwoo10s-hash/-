package com.example.data.local

import android.content.Context
import androidx.annotation.DrawableRes
import com.example.R

enum class AdhanBackgroundKind {
    STATIC_IMAGE,
    LICENSED_VIDEO_URL
}

data class AdhanVisualPreset(
    val id: String,
    val titleArabic: String,
    val subtitleArabic: String,
    val kind: AdhanBackgroundKind,
    @DrawableRes val fallbackDrawableRes: Int,
    val videoUrl: String? = null,
    val isLicensedPublicSource: Boolean = true
)

data class AdhanVisualSettings(
    val popupEnabled: Boolean = true,
    val videoBackgroundEnabled: Boolean = false,
    val batterySaverStaticDefault: Boolean = true,
    val selectedPresetId: String = "royal_dusk_mosque",
    val customVideoUrl: String = "",
    val snoozeMinutes: Int = 5
)

object AdhanVisualPrefs {
    private const val PREF_NAME = "darb_adhan_visual_prefs"
    private const val KEY_POPUP_ENABLED = "popup_enabled"
    private const val KEY_VIDEO_ENABLED = "video_enabled"
    private const val KEY_BATTERY_SAVER = "battery_saver_static"
    private const val KEY_PRESET_ID = "selected_preset_id"
    private const val KEY_CUSTOM_VIDEO_URL = "custom_video_url"
    private const val KEY_SNOOZE_MIN = "snooze_minutes"

    val presets: List<AdhanVisualPreset> = listOf(
        AdhanVisualPreset(
            id = "royal_dusk_mosque",
            titleArabic = "رحاب المسجد الملكي عند الغسق",
            subtitleArabic = "خلفية ثلاثية الأبعاد عالية الدقة • موفرة للبطارية",
            kind = AdhanBackgroundKind.STATIC_IMAGE,
            fallbackDrawableRes = R.drawable.img_royal_adhan_bg
        ),
        AdhanVisualPreset(
            id = "emerald_sanctuary",
            titleArabic = "صحن الحرم الزمردي والذهب",
            subtitleArabic = "إضاءة ليلية هادئة • صورة ثابتة",
            kind = AdhanBackgroundKind.STATIC_IMAGE,
            fallbackDrawableRes = R.drawable.img_royal_mosque_hero
        ),
        AdhanVisualPreset(
            id = "crescent_arch_lantern",
            titleArabic = "قوس الهلال والفانوس الذهبي",
            subtitleArabic = "زخرفة أندلسية ملكية • صورة ثابتة",
            kind = AdhanBackgroundKind.STATIC_IMAGE,
            fallbackDrawableRes = R.drawable.img_royal_crescent_arch
        ),
        AdhanVisualPreset(
            id = "custom_licensed_video",
            titleArabic = "رابط فيديو إسلامي مرخّص / محلي",
            subtitleArabic = "يشتغل بدون صوت ويعود تلقائياً للخلفية الثابتة عند التعذّر",
            kind = AdhanBackgroundKind.LICENSED_VIDEO_URL,
            fallbackDrawableRes = R.drawable.img_royal_adhan_bg
        )
    )

    fun load(context: Context): AdhanVisualSettings {
        val prefs = SafePrefs.getSharedPreferences(context, PREF_NAME)
        return AdhanVisualSettings(
            popupEnabled = prefs.getBoolean(KEY_POPUP_ENABLED, true),
            videoBackgroundEnabled = prefs.getBoolean(KEY_VIDEO_ENABLED, false),
            batterySaverStaticDefault = prefs.getBoolean(KEY_BATTERY_SAVER, true),
            selectedPresetId = prefs.getString(KEY_PRESET_ID, "royal_dusk_mosque") ?: "royal_dusk_mosque",
            customVideoUrl = prefs.getString(KEY_CUSTOM_VIDEO_URL, "").orEmpty(),
            snoozeMinutes = prefs.getInt(KEY_SNOOZE_MIN, 5).coerceIn(1, 30)
        )
    }

    fun save(context: Context, settings: AdhanVisualSettings) {
        val prefs = SafePrefs.getSharedPreferences(context, PREF_NAME)
        prefs.edit()
            .putBoolean(KEY_POPUP_ENABLED, settings.popupEnabled)
            .putBoolean(KEY_VIDEO_ENABLED, settings.videoBackgroundEnabled)
            .putBoolean(KEY_BATTERY_SAVER, settings.batterySaverStaticDefault)
            .putString(KEY_PRESET_ID, settings.selectedPresetId)
            .putString(KEY_CUSTOM_VIDEO_URL, settings.customVideoUrl.trim())
            .putInt(KEY_SNOOZE_MIN, settings.snoozeMinutes.coerceIn(1, 30))
            .apply()
    }

    fun resolvePreset(settings: AdhanVisualSettings): AdhanVisualPreset {
        return presets.firstOrNull { it.id == settings.selectedPresetId } ?: presets.first()
    }

    fun isSafeVideoUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        return trimmed.startsWith("https://") ||
            trimmed.startsWith("content://") ||
            trimmed.startsWith("file://")
    }
}
