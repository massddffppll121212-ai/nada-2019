package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val DarkColorScheme = darkColorScheme(
    primary = LabiqEmeraldLight,
    onPrimary = Color(0xFF003641),
    primaryContainer = Color(0xFF0E4958),
    onPrimaryContainer = LabiqEmeraldContainer,
    secondary = LabiqGoldSoft,
    onSecondary = Color(0xFF402800),
    secondaryContainer = Color(0xFF5B3B05),
    onSecondaryContainer = LabiqGoldContainer,
    tertiary = LabiqSageLight,
    onTertiary = Color(0xFF00382D),
    tertiaryContainer = Color(0xFF085143),
    onTertiaryContainer = LabiqSageContainer,
    background = LabiqDarkBg,
    onBackground = LabiqInkLight,
    surface = LabiqCardDark,
    onSurface = LabiqInkLight,
    surfaceVariant = LabiqSurfaceVariantDark,
    onSurfaceVariant = LabiqMutedTextDark,
)

private val LightColorScheme = lightColorScheme(
    primary = LabiqEmeraldDeep,
    onPrimary = Color.White,
    primaryContainer = LabiqEmeraldContainer,
    onPrimaryContainer = LabiqOnEmeraldContainer,
    secondary = LabiqGoldWarm,
    onSecondary = Color.White,
    secondaryContainer = LabiqGoldContainer,
    onSecondaryContainer = LabiqOnGoldContainer,
    tertiary = LabiqSage,
    onTertiary = Color.White,
    tertiaryContainer = LabiqSageContainer,
    onTertiaryContainer = LabiqOnSageContainer,
    background = LabiqCreamBg,
    onBackground = LabiqInkDark,
    surface = LabiqCardLight,
    onSurface = LabiqInkDark,
    surfaceVariant = LabiqSurfaceVariantLight,
    onSurfaceVariant = LabiqMutedTextLight,
)

@Composable
fun LabiqTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    // فرض اتجاه اليمين إلى اليسار (RTL) بالكامل على مستوى التطبيق
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LabiqTypography,
            content = content,
        )
    }
}
