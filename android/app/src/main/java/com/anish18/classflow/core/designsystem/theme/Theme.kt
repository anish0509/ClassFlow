package com.anish18.classflow.core.designsystem.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Composable
fun UniTimetableTheme(
    content: @Composable () -> Unit
) {
    val isDark = ThemeState.isDark

    // Wrap with ClassFlowGlassTheme so all glass design system tokens, motion specs,
    // and typography scales are fully active globally
    ClassFlowGlassTheme(isDark = isDark) {
        val colorScheme = if (isDark) {
            darkColorScheme(
                primary = NeonBlue,
                secondary = NeonGreen,
                background = DarkBackground,
                surface = CardBackground,
                onPrimary = androidx.compose.ui.graphics.Color.White,
                onSecondary = androidx.compose.ui.graphics.Color.White,
                onBackground = TextPrimary,
                onSurface = TextPrimary
            )
        } else {
            lightColorScheme(
                primary = NeonBlue,
                secondary = NeonGreen,
                background = DarkBackground,
                surface = CardBackground,
                onPrimary = androidx.compose.ui.graphics.Color.White,
                onSecondary = androidx.compose.ui.graphics.Color.White,
                onBackground = TextPrimary,
                onSurface = TextPrimary
            )
        }

        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

object PremiumSpec {
    // Tuned bouncy elastic pop-in (Option B: Soft Center Elastic Pop)
    const val EnterDamping = 0.55f 
    const val EnterStiffness = 380f 

    // Snappy, minor-bouncy feel for exits
    const val ExitDamping = 0.85f 
    const val ExitStiffness = 550f 

    // Smooth, non-bouncy feel for sliding screens/sheets
    const val SlideDamping = 1.0f
    const val SlideStiffness = 400f
}
