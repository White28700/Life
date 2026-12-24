package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppThemeMode

private val LightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = OnForestPrimary,
    primaryContainer = ForestContainer,
    onPrimaryContainer = OnForestContainer,
    secondary = TerracottaSecondary,
    onSecondary = OnTerracottaSecondary,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = OnTerracottaContainer,
    tertiary = TwilightTertiary,
    onTertiary = OnTwilightTertiary,
    tertiaryContainer = TwilightContainer,
    onTertiaryContainer = OnTwilightContainer,
    background = WarmAlabasterBg,
    onBackground = DeepEspressoInk,
    surface = PorcelainSurface,
    onSurface = DeepEspressoInk,
    surfaceVariant = SoftSandSurfaceVariant,
    onSurfaceVariant = MutedStoneInk,
    surfaceContainerLow = SoftCardContainer,
    surfaceContainer = SoftCardContainer,
    surfaceContainerHigh = SoftSandSurfaceVariant,
    outline = SubtleWarmOutline,
    outlineVariant = SubtleOutlineVariant,
    error = SoftError,
    onError = OnSoftError,
    errorContainer = SoftErrorContainer,
    onErrorContainer = OnSoftErrorContainer
)

private val ColorErrorDark = androidx.compose.ui.graphics.Color(0xFFFFB4AB)
private val ColorOnErrorDark = androidx.compose.ui.graphics.Color(0xFF690005)
private val ColorErrorContainerDark = androidx.compose.ui.graphics.Color(0xFF93000A)
private val ColorOnErrorContainerDark = androidx.compose.ui.graphics.Color(0xFFFFDAD6)

private val DarkColorScheme = darkColorScheme(
    primary = MintPrimaryDark,
    onPrimary = OnMintPrimaryDark,
    primaryContainer = MintContainerDark,
    onPrimaryContainer = OnMintContainerDark,
    secondary = ApricotSecondaryDark,
    onSecondary = OnApricotSecondaryDark,
    secondaryContainer = ApricotContainerDark,
    onSecondaryContainer = OnApricotContainerDark,
    tertiary = PeriwinkleTertiaryDark,
    onTertiary = OnPeriwinkleTertiaryDark,
    tertiaryContainer = PeriwinkleContainerDark,
    onTertiaryContainer = OnPeriwinkleContainerDark,
    background = ObsidianBgDark,
    onBackground = WarmIvoryInkDark,
    surface = CharcoalMossSurfaceDark,
    onSurface = WarmIvoryInkDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = MutedSageInkDark,
    surfaceContainerLow = CharcoalMossSurfaceDark,
    surfaceContainer = ElevatedMossContainerDark,
    surfaceContainerHigh = SurfaceVariantDark,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = ColorErrorDark,
    onError = ColorOnErrorDark,
    errorContainer = ColorErrorContainerDark,
    onErrorContainer = ColorOnErrorContainerDark
)

val LifeShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LifeTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = LifeTypography,
        shapes = LifeShapes,
        content = content
    )
}
