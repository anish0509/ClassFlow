package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.anish18.classflow.core.designsystem.theme.ThemeState

/**
 * Authentic Apple iOS 27 Human Interface Guidelines (HIG) Liquid Glass design tokens,
 * 
 */
object CupertinoGlassDefaults {
    val blurRadius = 16.dp
    val refractionHeight = 4.dp
    val refractionAmount = 8.dp

    val navBarHeight = 62.dp
    val navBarBlurRadius = 24.dp
    val navBarSelectionBlurRadius = 16.dp
    val navBarRefractionHeight = 12.dp
    val navBarRefractionAmount = 22.dp

    /**
     * Subtle material tint for liquid surfaces.
     */
    val tint: Color
        @Composable
        @ReadOnlyComposable
        get() = if (ThemeState.isDark) {
            Color(0xFF6C7076).copy(alpha = 0.36f)
        } else {
            Color.White.copy(alpha = 0.38f)
        }

    /**
     * Panel tint for larger liquid surfaces and menus.
     */
    val panelTint: Color
        @Composable
        @ReadOnlyComposable
        get() = if (ThemeState.isDark) {
            Color(0xFF3A3D43).copy(alpha = 0.86f)
        } else {
            Color(0xFFF7F7F9).copy(alpha = 0.82f)
        }

    /**
     * Navigation bar container surface tint.
     */
    val navBarContainer: Color
        @Composable
        @ReadOnlyComposable
        get() = if (ThemeState.isDark) {
            Color(0xFF24272D).copy(alpha = 0.62f)
        } else {
            Color(0xFFF6F7FA).copy(alpha = 0.72f)
        }

    /**
     * Subtle edge border color for liquid glass materials.
     */
    val border: Color
        @Composable
        @ReadOnlyComposable
        get() = if (ThemeState.isDark) {
            Color.White.copy(alpha = 0.28f)
        } else {
            Color.Black.copy(alpha = 0.16f)
        }

    /**
     * Selection pill tint for active tabs.
     */
    val selection: Color
        @Composable
        @ReadOnlyComposable
        get() = if (ThemeState.isDark) {
            Color.White.copy(alpha = 0.15f)
        } else {
            Color.Black.copy(alpha = 0.08f)
        }
}

/**
 * Signature Apple HIG specular hairline edge highlight.
 * Draws an ultra-thin (1 / density).dp vertical gradient that catches light at the top rim.
 */
@Composable
fun Modifier.glassEdge(shape: Shape, softShadow: Boolean = false): Modifier {
    val density = LocalDensity.current
    val isDark = ThemeState.isDark
    val edge = if (isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.16f)
    val highlight = Color.White.copy(alpha = if (isDark) 0.42f else 0.90f)
    return this.border(
        width = (1f / density.density).dp,
        brush = Brush.verticalGradient(listOf(highlight, edge, edge)),
        shape = shape
    )
}
