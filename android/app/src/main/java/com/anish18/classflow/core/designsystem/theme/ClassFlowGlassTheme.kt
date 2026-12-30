package com.anish18.classflow.core.designsystem.theme

import android.app.Activity
import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Global accessor for Apple iOS/iPadOS 27 Design System tokens.
 */
object ClassFlowGlassTheme {
    val colors: GlassColorScheme
        @Composable
        @ReadOnlyComposable
        get() = LocalGlassColors.current

    val typography: GlassTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalGlassTypography.current

    val dimensions: GlassDimensions
        @Composable
        @ReadOnlyComposable
        get() = LocalGlassDimensions.current

    val shapes: GlassShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalGlassShapes.current

    val motion: GlassMotionSpecs
        @Composable
        @ReadOnlyComposable
        get() = LocalGlassMotion.current

    val isReducedMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalReducedMotion.current
}

/**
 * Primary Design System Provider for ClassFlow glass Visual Language.
 *
 * Configures:
 * - Dynamic Light and Dark Mode Color Schemes
 * - Apple Human Interface Guidelines Typography Scale
 * - Centralized Spatial Dimensions & Touch Targets
 * - Continuous Squircle Shapes
 * - Fluid Spring Physics & Interaction Motion
 * - OS-level Reduced Motion Accessibility Hook
 * - Edge-to-Edge System Bar Insets & Contrast Controllers
 * - Seamless backward compatibility with Material 3 and legacy UniTimetableTheme
 */
@Composable
fun ClassFlowGlassTheme(
    isDark: Boolean = ThemeState.isDark,
    reducedMotion: Boolean? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current

    // Detect system-level animation reduction if not explicitly overridden
    val isReducedMotion = reducedMotion ?: remember(context) {
        try {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            )
            scale == 0f
        } catch (e: Exception) {
            false
        }
    }

    val colors = remember(isDark) {
        if (isDark) darkGlassColorScheme() else lightGlassColorScheme()
    }
    val typography = remember { defaultGlassTypography() }
    val dimensions = remember { defaultGlassDimensions }
    val shapes = remember { defaultGlassShapes }
    val motion = remember { defaultGlassMotion }

    // Edge-to-edge transparent system bars with dynamic icon contrast
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    // Material 3 bridge colors mapped to glass system values
    val materialColorScheme = if (isDark) {
        darkColorScheme(
            primary = colors.systemBlue,
            secondary = colors.systemGreen,
            background = colors.systemBackground,
            surface = colors.secondarySystemBackground,
            onPrimary = androidx.compose.ui.graphics.Color.White,
            onSecondary = androidx.compose.ui.graphics.Color.White,
            onBackground = colors.label,
            onSurface = colors.label,
            outline = colors.separator
        )
    } else {
        lightColorScheme(
            primary = colors.systemBlue,
            secondary = colors.systemGreen,
            background = colors.systemBackground,
            surface = colors.secondarySystemBackground,
            onPrimary = androidx.compose.ui.graphics.Color.White,
            onSecondary = androidx.compose.ui.graphics.Color.White,
            onBackground = colors.label,
            onSurface = colors.label,
            outline = colors.separator
        )
    }

    CompositionLocalProvider(
        LocalGlassColors provides colors,
        LocalGlassTypography provides typography,
        LocalGlassDimensions provides dimensions,
        LocalGlassShapes provides shapes,
        LocalGlassMotion provides motion,
        LocalReducedMotion provides isReducedMotion
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
