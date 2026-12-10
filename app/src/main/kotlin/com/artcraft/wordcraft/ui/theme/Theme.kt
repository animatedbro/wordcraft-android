package com.artcraft.wordcraft.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.artcraft.wordcraft.data.prefs.ThemeMode

private val LightColors = lightColorScheme(
    primary = BrandPrimary,
    onPrimary = BrandOnPrimary,
    primaryContainer = BrandPrimaryContainer,
    onPrimaryContainer = BrandOnPrimaryContainer,
    secondary = BrandSecondary,
    onSecondary = BrandOnSecondary,
    secondaryContainer = BrandSecondaryContainer,
    onSecondaryContainer = BrandOnSecondaryContainer,
    tertiary = BrandTertiary,
    surface = BrandSurface
)

private val DarkColors = darkColorScheme(
    primary = BrandPrimaryContainer,
    onPrimary = BrandOnPrimaryContainer,
    primaryContainer = BrandPrimary,
    onPrimaryContainer = BrandOnPrimary,
    secondary = BrandSecondaryContainer,
    onSecondary = BrandOnSecondaryContainer,
    surface = BrandSurfaceDark
)

val LocalWordCraftColors = staticCompositionLocalOf { LightWordCraftExtendedColors }

object WordCraftThemeTokens {
    val colors: WordCraftExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalWordCraftColors.current
}

@Composable
fun WordCraftTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colorScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (darkTheme) DarkColors else LightColors
    }
    val extendedColors = if (darkTheme) DarkWordCraftExtendedColors else LightWordCraftExtendedColors

    CompositionLocalProvider(LocalWordCraftColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = WordCraftTypography,
            content = content
        )
    }
}
