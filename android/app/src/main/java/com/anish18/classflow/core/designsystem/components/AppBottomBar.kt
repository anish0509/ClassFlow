package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.R
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassBottomTab
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassBottomTabs
import com.anish18.classflow.core.designsystem.glass.agsl.components.LocalLiquidBottomTabHighlightedIndex
import com.anish18.classflow.core.designsystem.glass.agsl.sources.emptyLiquidGlassSource
import com.anish18.classflow.core.designsystem.glass.agsl.specular.LiquidSpecular
import com.anish18.classflow.core.designsystem.glass.engine.Backdrop
import com.anish18.classflow.core.designsystem.layout.LocalClassFlowLayoutSpec
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.ThemeState

private data class TabItemData(
    val iconRes: Int,
    val label: String
)

private val NavigationTabs = listOf(
    TabItemData(R.drawable.ic_home, "Home"),
    TabItemData(R.drawable.ic_calendar, "Schedule"),
    TabItemData(R.drawable.ic_tab_classes, "Courses"),
    TabItemData(R.drawable.ic_play, "Settings")
)

/**
 * Authentic Liquid AGSL Liquid Glass Navigation Bar directly using
 * LiquidGlassBottomTabs and the original XML vector drawables:
 * - ic_home: Home
 * - ic_calendar: Schedule
 * - ic_tab_classes: Courses
 * - ic_play: Settings (vector asset is a gear glyph)
 */
@Composable
fun AppBottomBar(
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current,
    liquidBackdrop: LiquidGlassBackdrop? = null,
    onPressProgressChanged: ((Float) -> Unit)? = null,
    onActiveTabFractionChanged: ((Float) -> Unit)? = null,
    hideBaseChromeForUnion: (() -> Float)? = null,
    unionBackgroundSource: LiquidGlassBackdrop? = null,
) {
    var selected by remember { mutableIntStateOf(selectedIndex.coerceIn(0, NavigationTabs.size - 1)) }

    LaunchedEffect(selectedIndex) {
        val valid = selectedIndex.coerceIn(0, NavigationTabs.size - 1)
        if (selected != valid) {
            selected = valid
        }
    }

    val isDark = ThemeState.isDark
    val systemBlue = if (isDark) Color(0xFF069BFF) else Color(0xFF008DF5)

    val localLiquidBackdrop = LocalLiquidGlassBackdrop.current
    val effectiveBackdrop = liquidBackdrop
        ?: localLiquidBackdrop
        ?: remember(backdrop) { backdrop.toLiquidGlassBackdrop() }

    LiquidGlassBottomTabs(
        selectedTabIndex = { selected },
        onTabSelected = { index ->
            selected = index
            onItemSelected(index)
        },
        backdrop = effectiveBackdrop,
        tabsCount = NavigationTabs.size,
        specular = { LiquidSpecular.Default },
        dropletContentTint = systemBlue,
        isLightTheme = !isDark,
        onPressProgressChanged = onPressProgressChanged,
        onActiveTabFractionChanged = onActiveTabFractionChanged,
        hideBaseChromeForUnion = hideBaseChromeForUnion,
        unionBackgroundSource = unionBackgroundSource,
        modifier = modifier
    ) {
        NavigationTabs.forEachIndexed { index, tab ->
            IosTabItem(
                index = index,
                icon = ImageVector.vectorResource(tab.iconRes),
                label = tab.label,
                onClick = {
                    selected = index
                    onItemSelected(index)
                }
            )
        }
    }
}

@Composable
private fun RowScope.IosTabItem(
    index: Int,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val isDark = ThemeState.isDark
    val layoutSpec = LocalClassFlowLayoutSpec.current
    val highlightedIndex = LocalLiquidBottomTabHighlightedIndex.current()
    val selected = highlightedIndex == index
    val tabContentColor = if (isDark) Color(0xFFFFFFFF) else Color(0xFF000000)

    LiquidGlassBottomTab(onClick = onClick) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(
                when (index) {
                    2 -> layoutSpec.bottomNavIconSize + 1.5.dp
                    1 -> layoutSpec.bottomNavIconSize + 1.dp
                    else -> layoutSpec.bottomNavIconSize
                }
            ),
            tint = tabContentColor
        )
        Text(
            text = label,
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontSize = layoutSpec.bottomNavLabelSize,
                lineHeight = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                letterSpacing = (-0.1).sp
            ),
            color = tabContentColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
