package com.keyforge.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.keyforge.app.data.ThemeMode

private val KeyForgeDarkColors = darkColorScheme(
    primary = IndigoPrimary,
    onPrimary = IndigoOnPrimary,
    primaryContainer = IndigoContainer,
    onPrimaryContainer = IndigoOnContainer,
    secondary = SlateSecondary,
    onSecondary = SlateOnSecondary,
    secondaryContainer = SlateSecondaryContainer,
    onSecondaryContainer = SlateOnSecondaryContainer,
    tertiary = StrengthVeryStrong,
    background = SlateBackground,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateCard,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = SlateBackground,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateCardHigh,
    outline = SlateOutline,
    outlineVariant = SlateOutlineSubtle
)

private val KeyForgeLightColors = lightColorScheme(
    primary = IndigoPrimaryLight,
    onPrimary = IndigoOnPrimaryLight,
    primaryContainer = IndigoContainerLight,
    onPrimaryContainer = IndigoOnContainerLight,
    secondary = Color(0xFF4F5D78),
    onSecondary = Color.White,
    secondaryContainer = LightCardHigh,
    onSecondaryContainer = TextPrimaryLight,
    tertiary = StrengthStrong,
    background = LightBackground,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightCard,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightBackground,
    surfaceContainer = LightCard,
    surfaceContainerHigh = LightCardHigh,
    outline = LightOutline,
    outlineVariant = Color(0xFFDCE2EE)
)

data class KeyForgeSyntaxColors(
    val digit: Color,
    val symbol: Color,
    val isDark: Boolean
)

val LocalSyntaxColors = staticCompositionLocalOf {
    KeyForgeSyntaxColors(
        digit = SyntaxDigitDark,
        symbol = SyntaxSymbolDark,
        isDark = true
    )
}

@Composable
fun KeyForgeTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> KeyForgeDarkColors
        else -> KeyForgeLightColors
    }

    val syntaxColors = if (useDark) {
        KeyForgeSyntaxColors(digit = SyntaxDigitDark, symbol = SyntaxSymbolDark, isDark = true)
    } else {
        KeyForgeSyntaxColors(digit = SyntaxDigitLight, symbol = SyntaxSymbolLight, isDark = false)
    }

    CompositionLocalProvider(LocalSyntaxColors provides syntaxColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KeyForgeTypography,
            content = content
        )
    }
}
