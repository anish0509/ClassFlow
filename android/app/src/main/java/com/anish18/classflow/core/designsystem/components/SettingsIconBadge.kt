package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anish18.classflow.core.designsystem.theme.ThemeState

/**
 * SettingsIconBadge — Premium iOS-style Black & White fill icon badge.
 *
 * In Dark Mode: Crisp solid white filled icon inside a subtle translucent frosted white container.
 * In Light Mode: Crisp solid black filled icon inside a subtle translucent frosted black container.
 *
 * Provides the refined, minimalist Apple iOS aesthetic requested across settings and popup dialogs.
 */
@Composable
fun SettingsIconBadge(
    icon: ImageVector? = null,
    iconRes: Int? = null,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    iconSize: Dp = 18.dp,
    shape: Shape = RoundedCornerShape(9.dp),
    contentDescription: String? = null,
    backgroundColor: Color? = null,
    iconTint: Color? = null
) {
    val isDark = ThemeState.isDark
    val iconColor = iconTint ?: if (backgroundColor != null) Color.White else if (isDark) Color.White else Color.Black
    val bg = backgroundColor ?: if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)
    val border = if (backgroundColor != null) Color.Transparent else if (isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.10f)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bg)
            .then(if (border != Color.Transparent) Modifier.border(1.dp, border, shape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = contentDescription,
                tint = iconColor,
                modifier = Modifier.size(iconSize)
            )
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
