package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val BastionColorScheme = darkColorScheme(
    primary = SovereignGold,
    onPrimary = OnGoldDark,
    primaryContainer = SovereignGoldDim,
    onPrimaryContainer = ParchmentInk,
    secondary = RoyalAzure,
    onSecondary = ParchmentInk,
    secondaryContainer = RoyalAzureSoft,
    onSecondaryContainer = RoyalAzureGlow,
    tertiary = CrimsonBanner,
    onTertiary = ParchmentInk,
    tertiaryContainer = CrimsonSoft,
    onTertiaryContainer = CrimsonGlow,
    background = ObsidianNight,
    onBackground = ParchmentInk,
    surface = SlateSurface,
    onSurface = ParchmentInk,
    surfaceVariant = SlateSurfaceHigh,
    onSurfaceVariant = MutedSilver,
    outline = SlateBorder,
    error = CrimsonBanner,
    onError = ParchmentInk
)

@Composable
fun BastionDuelTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BastionColorScheme,
        typography = BastionTypography,
        content = content
    )
}
