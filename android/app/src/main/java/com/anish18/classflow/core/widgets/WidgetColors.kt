package com.anish18.classflow.core.widgets

import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider

/**
 * Adaptive Day/Night Glance widget color tokens matching `values/colors.xml` and
 * `values-night/colors.xml` without calling library-group-restricted `ColorProvider(@ColorRes)`.
 */
internal object WidgetColors {
    val textPrimary = ColorProvider(day = Color(0xFF0F172A), night = Color(0xFFFFFFFF))
    val textSecondary = ColorProvider(day = Color(0xFF475569), night = Color(0xFFE2E8F0))
    val textMuted = ColorProvider(day = Color(0xFF64748B), night = Color(0xFFA9B9CF))
    val cyanTint = ColorProvider(day = Color(0xFF007AFF), night = Color(0xFF52C8FF))
    val purpleTint = ColorProvider(day = Color(0xFFAF52DE), night = Color(0xFFCA75FF))
    val greenTint = ColorProvider(day = Color(0xFF248A3D), night = Color(0xFF4ADE80))
    val orangeTint = ColorProvider(day = Color(0xFFC93400), night = Color(0xFFFFB340))
    val redTint = ColorProvider(day = Color(0xFFFF3B30), night = Color(0xFFFF6259))
}
