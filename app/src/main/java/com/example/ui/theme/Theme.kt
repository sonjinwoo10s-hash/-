package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

data class IslamicExtendedColors(
    val deepGreen: Color,
    val gold: Color,
    val goldSoft: Color,
    val goldText: Color,
    val emeraldSoft: Color,
    val cardAlt: Color,
    val border: Color,
    val textMuted: Color,
    val champagneGold: Color = ChampagneGold,
    val obsidian: Color = ObsidianBlack,
    val goldBorder: Color = AntiqueGold.copy(alpha = 0.42f),
    val royalAccent: Color = RoyalDarkGreen,
    val isDark: Boolean = false
)

val LocalIslamicColors = staticCompositionLocalOf {
    IslamicExtendedColors(
        deepGreen = DeepGreen,
        gold = SoftGold,
        goldSoft = GoldSoft,
        goldText = GoldDeepText,
        emeraldSoft = EmeraldSoft,
        cardAlt = CardAltLight,
        border = BorderLight,
        textMuted = TextMutedLight,
        champagneGold = ChampagneGold,
        obsidian = ObsidianBlack,
        goldBorder = AntiqueGold.copy(alpha = 0.38f),
        royalAccent = RoyalDarkGreen,
        isDark = false
    )
}

private val LightColorScheme = lightColorScheme(
    primary = EmeraldGreen,
    onPrimary = Color.White,
    primaryContainer = EmeraldSoft,
    onPrimaryContainer = DeepGreen,
    secondary = AntiqueGold,
    onSecondary = Color(0xFF1A1405),
    secondaryContainer = GoldSoft,
    onSecondaryContainer = GoldDeepText,
    tertiary = RoyalDarkGreen,
    onTertiary = Color.White,
    background = WarmIvory,
    onBackground = TextMainLight,
    surface = CardLight,
    onSurface = TextMainLight,
    surfaceVariant = CardAltLight,
    onSurfaceVariant = TextMutedLight,
    outline = BorderLight,
    outlineVariant = BorderLight
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldDarkPrimary,
    onPrimary = Color(0xFF041C14),
    primaryContainer = EmeraldSoftDark,
    onPrimaryContainer = Color(0xFFA6ECD3),
    secondary = GoldDark,
    onSecondary = Color(0xFF1B1406),
    secondaryContainer = GoldSoftDark,
    onSecondaryContainer = ChampagneGold,
    tertiary = RoyalDarkGreen,
    onTertiary = WarmIvory,
    background = BackgroundDark,
    onBackground = TextMainDark,
    surface = CardDark,
    onSurface = TextMainDark,
    surfaceVariant = CardAltDark,
    onSurfaceVariant = TextMutedDark,
    outline = BorderDark,
    outlineVariant = BorderDark
)

@Composable
fun RafiqAlMuslimTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) {
        IslamicExtendedColors(
            deepGreen = DeepGreenDark,
            gold = GoldDark,
            goldSoft = GoldSoftDark,
            goldText = ChampagneGold,
            emeraldSoft = EmeraldSoftDark,
            cardAlt = CardAltDark,
            border = BorderDark,
            textMuted = TextMutedDark,
            champagneGold = ChampagneGold,
            obsidian = ObsidianBlack,
            goldBorder = GoldDark.copy(alpha = 0.40f),
            royalAccent = Color(0xFF0C4837),
            isDark = true
        )
    } else {
        IslamicExtendedColors(
            deepGreen = DeepGreen,
            gold = AntiqueGold,
            goldSoft = GoldSoft,
            goldText = GoldDeepText,
            emeraldSoft = EmeraldSoft,
            cardAlt = CardAltLight,
            border = BorderLight,
            textMuted = TextMutedLight,
            champagneGold = ChampagneGold,
            obsidian = ObsidianBlack,
            goldBorder = AntiqueGold.copy(alpha = 0.42f),
            royalAccent = RoyalDarkGreen,
            isDark = false
        )
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalIslamicColors provides extendedColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content
        )
    }
}
