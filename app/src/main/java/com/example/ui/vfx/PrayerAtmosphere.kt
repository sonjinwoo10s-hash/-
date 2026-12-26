package com.example.ui.vfx

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepGreen
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalDarkGreen

/**
 * Pure visual atmospheric mood aligned with the current prayer window.
 * Strictly read-only for UI lighting — never modifies prayer calculations, alarms, or notifications.
 */
enum class PrayerAtmosphere(
    val arabicLabel: String,
    val primaryGlowDark: Color,
    val secondaryGlowDark: Color,
    val primaryGlowLight: Color,
    val secondaryGlowLight: Color,
    val rayTint: Color,
    val particleTint: Color,
    val hasStarfield: Boolean,
    val hasCrescentGlow: Boolean,
    val baseOverlayAlpha: Float
) {
    FAJR(
        arabicLabel = "أجواء الفجر والسكينة",
        primaryGlowDark = Color(0xFF1D4F5C),
        secondaryGlowDark = Color(0xFFCFA58A),
        primaryGlowLight = Color(0xFFD5E9EE),
        secondaryGlowLight = Color(0xFFF6E3D5),
        rayTint = Color(0xFFF6DCC3),
        particleTint = ChampagneGold,
        hasStarfield = true,
        hasCrescentGlow = true,
        baseOverlayAlpha = 0.24f
    ),
    DHUHR(
        arabicLabel = "إشراقة الظهر المتزنة",
        primaryGlowDark = RoyalDarkGreen,
        secondaryGlowDark = AntiqueGold,
        primaryGlowLight = Color(0xFFD9EFE7),
        secondaryGlowLight = Color(0xFFF4E6C5),
        rayTint = ChampagneGold,
        particleTint = ChampagneGold,
        hasStarfield = false,
        hasCrescentGlow = false,
        baseOverlayAlpha = 0.16f
    ),
    ASR(
        arabicLabel = "دفء العصر الذهبي",
        primaryGlowDark = Color(0xFF123F31),
        secondaryGlowDark = Color(0xFFD6A349),
        primaryGlowLight = Color(0xFFECE6D4),
        secondaryGlowLight = Color(0xFFF3DCAD),
        rayTint = Color(0xFFF3D08D),
        particleTint = Color(0xFFF5D89B),
        hasStarfield = false,
        hasCrescentGlow = false,
        baseOverlayAlpha = 0.20f
    ),
    MAGHRIB(
        arabicLabel = "شفَق المغرب المهيب",
        primaryGlowDark = Color(0xFF281D2B),
        secondaryGlowDark = Color(0xFFC97B4B),
        primaryGlowLight = Color(0xFFF1E2D8),
        secondaryGlowLight = Color(0xFFEAC2A4),
        rayTint = Color(0xFFEAB388),
        particleTint = Color(0xFFF2CAA0),
        hasStarfield = false,
        hasCrescentGlow = true,
        baseOverlayAlpha = 0.26f
    ),
    ISHA(
        arabicLabel = "هدوء العشاء والليل",
        primaryGlowDark = DeepGreen,
        secondaryGlowDark = ObsidianBlack,
        primaryGlowLight = Color(0xFFDAE4E2),
        secondaryGlowLight = Color(0xFFECE3CF),
        rayTint = ChampagneGold,
        particleTint = Color(0xFFF7E7BE),
        hasStarfield = true,
        hasCrescentGlow = true,
        baseOverlayAlpha = 0.28f
    );

    companion object {
        /**
         * Derives the visual period strictly from the next prayer key/name or falls back to clock hour.
         */
        fun resolveFromPrayerTimes(
            nextPrayerKey: String?,
            nextPrayerName: String? = null,
            hourOfDay: Int
        ): PrayerAtmosphere {
            val normalizedKey = nextPrayerKey?.trim()?.lowercase().orEmpty()
            val normalizedName = nextPrayerName?.trim().orEmpty()

            return when {
                normalizedKey == "sunrise" || normalizedKey == "shuruq" || normalizedKey == "dhuhr" ||
                    normalizedName.contains("الشروق") || normalizedName.contains("الظهر") -> FAJR
                normalizedKey == "asr" || normalizedName.contains("العصر") -> DHUHR
                normalizedKey == "maghrib" || normalizedName.contains("المغرب") -> ASR
                normalizedKey == "isha" || normalizedName.contains("العشاء") -> MAGHRIB
                normalizedKey == "fajr" || normalizedName.contains("الفجر") -> ISHA
                else -> fromHourOfDay(hourOfDay)
            }
        }

        fun fromCurrentPrayerKey(
            prayerKey: String?,
            prayerName: String? = null,
            hourOfDay: Int
        ): PrayerAtmosphere {
            val normalizedKey = prayerKey?.trim()?.lowercase().orEmpty()
            val normalizedName = prayerName?.trim().orEmpty()
            return when {
                normalizedKey == "fajr" || normalizedName.contains("الفجر") -> FAJR
                normalizedKey == "dhuhr" || normalizedName.contains("الظهر") || normalizedName.contains("الجمعة") -> DHUHR
                normalizedKey == "asr" || normalizedName.contains("العصر") -> ASR
                normalizedKey == "maghrib" || normalizedName.contains("المغرب") -> MAGHRIB
                normalizedKey == "isha" || normalizedName.contains("العشاء") -> ISHA
                else -> fromHourOfDay(hourOfDay)
            }
        }

        fun fromHourOfDay(hourOfDay: Int): PrayerAtmosphere {
            val h = hourOfDay.coerceIn(0, 23)
            return when (h) {
                in 4..6 -> FAJR
                in 7..13 -> DHUHR
                in 14..16 -> ASR
                in 17..19 -> MAGHRIB
                else -> ISHA
            }
        }
    }
}
