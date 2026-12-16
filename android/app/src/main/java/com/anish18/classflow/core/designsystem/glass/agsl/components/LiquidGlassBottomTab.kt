package com.anish18.classflow.core.designsystem.glass.agsl.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule

internal val LocalLiquidBottomTabScale = staticCompositionLocalOf { { 1f } }

/** Index of the tab that should appear selected (follows the droplet while dragging). */
val LocalLiquidBottomTabHighlightedIndex = staticCompositionLocalOf { { 0 } }

/**
 * Single tab item for use inside [LiquidGlassBottomTabs].
 *
 * Must be placed in the [androidx.compose.foundation.layout.RowScope] [content] lambda
 * of [LiquidGlassBottomTabs].
 */
@Composable
fun RowScope.LiquidGlassBottomTab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val scale = LocalLiquidBottomTabScale.current
    Column(
        modifier
            .clip(LiquidCapsule())
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                val s = scale()
                scaleX = s
                scaleY = s
            },
        verticalArrangement = Arrangement.spacedBy(1.5.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}
