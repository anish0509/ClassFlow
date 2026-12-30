package com.anish18.classflow.core.designsystem.layout

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Width breakpoints matching Material 3 window size classes plus a [Small] tier
 * for compact phones (320–359dp) and narrow split-screen panes.
 */
enum class WindowWidthTier {
    Small,     // < 360dp
    Compact,   // 360dp ..< 600dp
    Medium,    // 600dp ..< 840dp (foldables, portrait tablets)
    Expanded   // >= 840dp (landscape tablets, large screens, desktop windows)
}

@Immutable
data class ClassFlowLayoutSpec(
    val widthTier: WindowWidthTier = WindowWidthTier.Compact,
    val screenWidthDp: Dp = 412.dp,
    val screenHeightDp: Dp = 915.dp,
    val isCompactHeight: Boolean = false,
    val horizontalPadding: Dp = 16.dp,
    val titleFontSize: TextUnit = 29.sp,
    val largeTitleFontSize: TextUnit = 32.sp,
    val contentMaxWidth: Dp = Dp.Unspecified,
    val wideContentMaxWidth: Dp = Dp.Unspecified,
    val dialogMaxWidth: Dp = Dp.Unspecified,
    val bottomBarMaxWidth: Dp = Dp.Unspecified,
    val bottomBarSpacing: Dp = 10.dp,
    val bottomBarBottomPadding: Dp = 14.dp,
    val actionOrbSize: Dp = 62.dp,
    val bottomNavIconSize: Dp = 25.dp,
    val bottomNavLabelSize: TextUnit = 10.5.sp,
    val bottomScrollPadding: Dp = 130.dp,
    val courseGridColumns: Int = 1,
    val alertHorizontalMargin: Dp = 36.dp,
    val alertMaxWidth: Dp = 292.dp,
    val sheetCornerRadius: Dp = 32.dp,
    val minSheetAvailableHeight: Dp = 280.dp,
    val timeAxisWidth: Dp = 44.dp
) {
    val isSmallWidth: Boolean get() = widthTier == WindowWidthTier.Small
    val isTabletOrFoldable: Boolean get() = widthTier == WindowWidthTier.Medium || widthTier == WindowWidthTier.Expanded
}

val LocalClassFlowLayoutSpec = compositionLocalOf { ClassFlowLayoutSpec() }

fun computeClassFlowLayoutSpec(
    widthDp: Dp,
    heightDp: Dp
): ClassFlowLayoutSpec {
    val tier = when {
        widthDp < 360.dp -> WindowWidthTier.Small
        widthDp < 600.dp -> WindowWidthTier.Compact
        widthDp < 840.dp -> WindowWidthTier.Medium
        else -> WindowWidthTier.Expanded
    }
    val compactHeight = heightDp < 620.dp
    return when (tier) {
        WindowWidthTier.Small -> ClassFlowLayoutSpec(
            widthTier = tier,
            screenWidthDp = widthDp,
            screenHeightDp = heightDp,
            isCompactHeight = compactHeight,
            horizontalPadding = 12.dp,
            titleFontSize = 24.sp,
            largeTitleFontSize = 27.sp,
            contentMaxWidth = Dp.Unspecified,
            wideContentMaxWidth = Dp.Unspecified,
            dialogMaxWidth = Dp.Unspecified,
            bottomBarMaxWidth = Dp.Unspecified,
            bottomBarSpacing = 8.dp,
            bottomBarBottomPadding = if (compactHeight) 8.dp else 12.dp,
            actionOrbSize = 54.dp,
            bottomNavIconSize = 22.dp,
            bottomNavLabelSize = 9.5.sp,
            bottomScrollPadding = 114.dp,
            courseGridColumns = 1,
            alertHorizontalMargin = 20.dp,
            alertMaxWidth = 280.dp,
            sheetCornerRadius = 28.dp,
            minSheetAvailableHeight = 180.dp,
            timeAxisWidth = 42.dp
        )
        WindowWidthTier.Compact -> ClassFlowLayoutSpec(
            widthTier = tier,
            screenWidthDp = widthDp,
            screenHeightDp = heightDp,
            isCompactHeight = compactHeight,
            horizontalPadding = 16.dp,
            titleFontSize = 29.sp,
            largeTitleFontSize = 32.sp,
            contentMaxWidth = Dp.Unspecified,
            wideContentMaxWidth = Dp.Unspecified,
            dialogMaxWidth = Dp.Unspecified,
            bottomBarMaxWidth = Dp.Unspecified,
            bottomBarSpacing = 10.dp,
            bottomBarBottomPadding = if (compactHeight) 8.dp else 14.dp,
            actionOrbSize = 62.dp,
            bottomNavIconSize = 25.dp,
            bottomNavLabelSize = 10.5.sp,
            bottomScrollPadding = 130.dp,
            courseGridColumns = 1,
            alertHorizontalMargin = 36.dp,
            alertMaxWidth = 292.dp,
            sheetCornerRadius = 32.dp,
            minSheetAvailableHeight = if (compactHeight) 180.dp else 280.dp,
            timeAxisWidth = 44.dp
        )
        WindowWidthTier.Medium -> ClassFlowLayoutSpec(
            widthTier = tier,
            screenWidthDp = widthDp,
            screenHeightDp = heightDp,
            isCompactHeight = compactHeight,
            horizontalPadding = 24.dp,
            titleFontSize = 30.sp,
            largeTitleFontSize = 34.sp,
            contentMaxWidth = 720.dp,
            wideContentMaxWidth = 780.dp,
            dialogMaxWidth = 580.dp,
            bottomBarMaxWidth = 500.dp,
            bottomBarSpacing = 12.dp,
            bottomBarBottomPadding = 16.dp,
            actionOrbSize = 62.dp,
            bottomNavIconSize = 25.dp,
            bottomNavLabelSize = 11.sp,
            bottomScrollPadding = 136.dp,
            courseGridColumns = 2,
            alertHorizontalMargin = 48.dp,
            alertMaxWidth = 320.dp,
            sheetCornerRadius = 34.dp,
            minSheetAvailableHeight = if (compactHeight) 180.dp else 280.dp,
            timeAxisWidth = 50.dp
        )
        WindowWidthTier.Expanded -> ClassFlowLayoutSpec(
            widthTier = tier,
            screenWidthDp = widthDp,
            screenHeightDp = heightDp,
            isCompactHeight = compactHeight,
            horizontalPadding = 32.dp,
            titleFontSize = 32.sp,
            largeTitleFontSize = 36.sp,
            contentMaxWidth = 840.dp,
            wideContentMaxWidth = 1120.dp,
            dialogMaxWidth = 620.dp,
            bottomBarMaxWidth = 520.dp,
            bottomBarSpacing = 14.dp,
            bottomBarBottomPadding = 18.dp,
            actionOrbSize = 64.dp,
            bottomNavIconSize = 25.dp,
            bottomNavLabelSize = 11.sp,
            bottomScrollPadding = 140.dp,
            courseGridColumns = if (widthDp >= 1080.dp) 3 else 2,
            alertHorizontalMargin = 64.dp,
            alertMaxWidth = 328.dp,
            sheetCornerRadius = 34.dp,
            minSheetAvailableHeight = if (compactHeight) 180.dp else 280.dp,
            timeAxisWidth = 54.dp
        )
    }
}

@Composable
fun rememberClassFlowLayoutSpec(
    widthDp: Dp? = null,
    heightDp: Dp? = null
): ClassFlowLayoutSpec {
    val config = LocalConfiguration.current
    val resolvedWidth = widthDp ?: config.screenWidthDp.dp
    val resolvedHeight = heightDp ?: config.screenHeightDp.dp
    return remember(resolvedWidth, resolvedHeight) {
        computeClassFlowLayoutSpec(resolvedWidth, resolvedHeight)
    }
}

/**
 * Constrains width to [maxWidth] on tablets/foldables while staying edge-to-edge on phones.
 */
fun Modifier.responsiveMaxWidth(maxWidth: Dp): Modifier =
    if (maxWidth != Dp.Unspecified) {
        this.widthIn(max = maxWidth).fillMaxWidth()
    } else {
        this.fillMaxWidth()
    }
