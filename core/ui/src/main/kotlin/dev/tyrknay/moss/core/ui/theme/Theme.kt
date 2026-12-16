package dev.tyrknay.moss.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import android.os.Build
import dev.tyrknay.moss.core.model.AppTheme

private val DarkScheme = darkColorScheme(
    primary = MossGreen,
    onPrimary = Color(0xFF0E2A1A),
    primaryContainer = Color(0xFF2C4A37),
    onPrimaryContainer = Color(0xFFC4EBD0),
    secondary = Amber,
    onSecondary = Color(0xFF2E2716),
    secondaryContainer = Color(0xFF3E3724),
    onSecondaryContainer = Color(0xFFF2E7C9),
    tertiary = Color(0xFFB9C7D9),
    background = Forest,
    onBackground = Mist,
    surface = Forest,
    onSurface = Mist,
    surfaceVariant = ForestRaised,
    onSurfaceVariant = Sage,
    surfaceContainer = ForestRaised,
    surfaceContainerHigh = Color(0xFF232B26),
    outline = Color(0xFF55615A),
    outlineVariant = Color(0xFF2C3530),
    error = Color(0xFFFFB4AB),
)

private val LightScheme = lightColorScheme(
    primary = MossGreenDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBD8),
    onPrimaryContainer = Color(0xFF10301F),
    secondary = Color(0xFF6B5A2E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF2E7C9),
    onSecondaryContainer = Color(0xFF2E2716),
    tertiary = Color(0xFF4A5B70),
    background = Color(0xFFF7F9F4),
    onBackground = Color(0xFF181D19),
    surface = Color(0xFFF7F9F4),
    onSurface = Color(0xFF181D19),
    surfaceVariant = Color(0xFFE3E8E1),
    onSurfaceVariant = Color(0xFF444C46),
    surfaceContainer = Color(0xFFEDF1EA),
    surfaceContainerHigh = Color(0xFFE7ECE5),
    outline = Color(0xFF747C75),
    outlineVariant = Color(0xFFC4CCC5),
    error = Color(0xFFBA1A1A),
)

@Composable
fun MossTheme(
    appTheme: AppTheme = AppTheme.DARK,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (appTheme) {
        AppTheme.SYSTEM -> isSystemInDarkTheme()
        AppTheme.DARK -> true
        AppTheme.LIGHT -> false
    }
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkScheme
        else -> LightScheme
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = MossTypography,
        content = content,
    )
}
