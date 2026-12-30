@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.hamondev.comput.ui.theme

import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.lerp
import androidx.core.view.WindowCompat
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.hamondev.comput.ComputApp
import com.hamondev.comput.Preferences

/** Readers opt into reduced motion (snap animations instead of springs). */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** Seed presets selectable in Settings; [index] maps to [seedPalettes]. */
enum class SeedColors(val index: Int, val argb: Int) {
    Indigo(0, 0xFF3F51B5.toInt()),
    Teal(1, 0xFF00696D.toInt()),
    Orange(2, 0xFF8F5100.toInt()),
    Pink(3, 0xFF9C4167.toInt()),
    Green(4, 0xFF386A20.toInt()),
}

/** Seed presets: [primary, secondary, tertiary] for light, then dark pairs. */
private data class SeedPalette(val light: List<Color>, val dark: List<Color>)

private val seedPalettes = listOf(
    // 0: Indigo (default)
    SeedPalette(
        listOf(Color(0xFF3F51B5), Color(0xFF52669B), Color(0xFF8C4A62)),
        listOf(Color(0xFFB1B8DF), Color(0xFFB9C7E8), Color(0xFFE2B8C8))
    ),
    // 1: Teal
    SeedPalette(
        listOf(Color(0xFF00696D), Color(0xFF476072), Color(0xFF775265)),
        listOf(Color(0xFF4CD8DA), Color(0xFFAECED2), Color(0xFFEDB2C4))
    ),
    // 2: Orange
    SeedPalette(
        listOf(Color(0xFF8F5100), Color(0xFF75593B), Color(0xFF6E582A)),
        listOf(Color(0xFFFFB877), Color(0xFFE0C198), Color(0xFFD4C48C))
    ),
    // 3: Pink
    SeedPalette(
        listOf(Color(0xFF9C4167), Color(0xFF755665), Color(0xFF6D5D2E)),
        listOf(Color(0xFFFFB0C8), Color(0xFFE2BEDB), Color(0xFFD6C48D))
    ),
    // 4: Green
    SeedPalette(
        listOf(Color(0xFF386A20), Color(0xFF55624B), Color(0xFF3E6366)),
        listOf(Color(0xFF9DD488), Color(0xFFC2C8B1), Color(0xFFA2CDD0))
    ),
)

private fun schemeFrom(seed: SeedPalette, dark: Boolean): ColorScheme {
    val (p, s, t) = if (dark) seed.dark else seed.light
    val base = if (dark) {
        darkColorScheme(primary = p, secondary = s, tertiary = t)
    } else {
        lightColorScheme(primary = p, secondary = s, tertiary = t)
    }
    val ink = if (dark) Color.White else Color.Black
    fun container(accent: Color) = lerp(base.surface, accent, if (dark) 0.22f else 0.16f)
    return base.copy(
        primaryContainer = container(p), onPrimaryContainer = lerp(p, ink, 0.45f),
        secondaryContainer = container(s), onSecondaryContainer = lerp(s, ink, 0.45f),
        tertiaryContainer = container(t), onTertiaryContainer = lerp(t, ink, 0.45f),
        onPrimary = if (dark) Color.Black else Color.White
    )
}

@Composable
fun ComputTheme(content: @Composable () -> Unit) {
    val prefs = ComputApp.prefs
    val context = LocalContext.current
    val dark = when (prefs.themeMode) {
        Preferences.MODE_LIGHT -> false
        Preferences.MODE_DARK, Preferences.MODE_BLACK -> true
        else -> isSystemInDarkTheme()
    }
    val window = LocalActivity.current?.window
    SideEffect {
        if (window != null) {
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
            if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        }
    }
    val base = when {
        prefs.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        else -> schemeFrom(seedPalettes.getOrElse(prefs.seedColor) { seedPalettes[0] }, dark)
    }
    val colorScheme = if (prefs.themeMode == Preferences.MODE_BLACK && dark) {
        base.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceBright = Color(0xFF070707),
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF070707),
            surfaceContainer = Color(0xFF121212),
            surfaceContainerHigh = Color(0xFF202020),
            surfaceContainerHighest = Color(0xFF2B2B2B)
        )
    } else {
        base
    }
    CompositionLocalProvider(LocalReducedMotion provides prefs.reducedMotion) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = if (prefs.reducedMotion) {
                androidx.compose.material3.MotionScheme.standard()
            } else {
                androidx.compose.material3.MotionScheme.expressive()
            },
            content = content
        )
    }
}
