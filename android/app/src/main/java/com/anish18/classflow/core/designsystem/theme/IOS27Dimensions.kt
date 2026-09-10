package com.anish18.classflow.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Apple iOS/iPadOS 27 Spatial & Dimension Tokens.
 *
 * Centralized dimensions conforming to Apple Human Interface Guidelines:
 * - 44dp minimum interactive touch target
 * - Continuous squircle corner radii hierarchy
 * - Control and component heights
 * - Standardized 4pt/8pt spacing grid
 * - Liquid Glass material optical and physical dimensions
 * - Adaptive layout thresholds for Phone & Tablet / iPad
 */
@Immutable
data class IOS27Dimensions(
    // Spacing Grid
    val space2: Dp = 2.dp,
    val space4: Dp = 4.dp,
    val space6: Dp = 6.dp,
    val space8: Dp = 8.dp,
    val space10: Dp = 10.dp,
    val space12: Dp = 12.dp,
    val space14: Dp = 14.dp,
    val space16: Dp = 16.dp,
    val space20: Dp = 20.dp,
    val space24: Dp = 24.dp,
    val space28: Dp = 28.dp,
    val space32: Dp = 32.dp,
    val space40: Dp = 40.dp,
    val space48: Dp = 48.dp,
    val space64: Dp = 64.dp,

    // Touch Targets
    val minTouchTarget: Dp = 44.dp,

    // Corner Radii
    val radiusPill: Dp = 9999.dp,
    val radiusLarge: Dp = 28.dp,       // Sheets, Hero Cards, Floating Dialogs
    val radiusMedium: Dp = 20.dp,      // Content Cards, Context Menus, Popovers
    val radiusSmall: Dp = 14.dp,       // Buttons, Text Fields, Cell containers
    val radiusExtraSmall: Dp = 8.dp,   // Badges, Tags, Tooltips, Segmented thumb

    // Standard Control Heights
    val buttonHeightProminent: Dp = 54.dp,
    val buttonHeightRegular: Dp = 50.dp,
    val buttonHeightCompact: Dp = 36.dp,
    val controlHeight: Dp = 44.dp,
    val inputHeight: Dp = 44.dp,
    val segmentedControlHeight: Dp = 36.dp,
    val segmentedThumbPadding: Dp = 3.dp,

    // iOS Switch Dimensions
    val switchWidth: Dp = 51.dp,
    val switchHeight: Dp = 31.dp,
    val switchThumbSize: Dp = 27.dp,
    val switchThumbPadding: Dp = 2.dp,

    // Navigation & Toolbars
    val tabBarHeight: Dp = 64.dp,
    val floatingNavBarHeight: Dp = 60.dp,
    val toolbarHeightCompact: Dp = 44.dp,
    val toolbarHeightLarge: Dp = 96.dp,
    val floatingAddButtonSize: Dp = 56.dp,

    // Screen Layout & Margins
    val screenHorizontalPaddingPhone: Dp = 16.dp,
    val screenHorizontalPaddingTablet: Dp = 24.dp,
    val groupedListHorizontalPadding: Dp = 16.dp,
    val groupedSectionSpacing: Dp = 24.dp,
    val cardContentPadding: Dp = 16.dp,

    // Liquid Glass Dimensions
    val glassBorderWidth: Dp = 1.dp,
    val glassSpecularRimWidth: Dp = 0.75.dp,
    val glassBlurSubtle: Dp = 10.dp,
    val glassBlurRegular: Dp = 18.dp,
    val glassBlurProminent: Dp = 28.dp,
    val glassElevationDefault: Dp = 8.dp,
    val glassElevationFloating: Dp = 16.dp,

    // Device form factor breakpoint
    val tabletBreakpoint: Dp = 600.dp
)

val defaultIOS27Dimensions = IOS27Dimensions()
val LocalIOS27Dimensions = staticCompositionLocalOf { defaultIOS27Dimensions }
