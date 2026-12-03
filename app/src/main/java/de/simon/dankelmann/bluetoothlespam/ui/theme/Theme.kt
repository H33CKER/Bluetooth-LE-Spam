package de.simon.dankelmann.bluetoothlespam.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.materialkolor.dynamicColorScheme
import de.simon.dankelmann.bluetoothlespam.Helpers.ThemeManager
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.core.glasmioColorScheme

/**
 * SpecterTheme now wraps GlasmioTheme to provide iOS-style liquid glass visuals
 * while preserving the existing API used across the app.
 */
@Composable
fun SpecterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    seedColorArgb: Int = ThemeManager.THEME_SEED_COLOR_DEVICE,
    amoled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val useDynamic = dynamicColor &&
        seedColorArgb == ThemeManager.THEME_SEED_COLOR_DEVICE &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val colorScheme = remember(darkTheme, useDynamic, seedColorArgb, amoled) {
        val base = if (seedColorArgb != ThemeManager.THEME_SEED_COLOR_DEVICE) {
            dynamicColorScheme(seedColor = Color(seedColorArgb), isDark = darkTheme)
        } else if (useDynamic) {
            try {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } catch (_: Exception) {
                if (darkTheme) DarkColors else LightColors
            }
        } else {
            if (darkTheme) DarkColors else LightColors
        }

        if (amoled && darkTheme) {
            base.copy(
                background = Color.Black,
                surface = Color.Black,
                surfaceDim = Color.Black,
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color.Black,
                surfaceContainer = Color.Black,
                surfaceContainerHigh = Color.Black,
                surfaceContainerHighest = Color.Black,
            )
        } else {
            base
        }
    }

    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val glassColors = remember(darkTheme, colorScheme) {
        defaultGlassColors(darkTheme, colorScheme.primary).let { base ->
            if (amoled && darkTheme) {
                base.copy(
                    groupedBackground = Color.Black,
                    elevatedBackground = Color(0xFF1C1C1E),
                )
            } else base
        }
    }
    val glasmioScheme = remember(darkTheme, colorScheme) {
        glasmioColorScheme(isDark = darkTheme, accent = colorScheme.primary)
    }

    CompositionLocalProvider(LocalExtendedColors provides extendedColors) {
        GlasmioTheme(
            isDark = darkTheme,
            colorScheme = glasmioScheme,
            colors = glassColors,
            content = content,
        )
    }
}
