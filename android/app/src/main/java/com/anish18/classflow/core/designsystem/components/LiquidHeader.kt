package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.drawPlainBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.blur
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.runtimeShaderEffect
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.lens
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.vibrancy
import dev.chrisbanes.haze.HazeState

/**
 * iOS-Style Edge-to-Edge Navigation Header with runtime shader AlphaMask Progressive Blur,
 * vibrancy, and optical lens refraction matching iOS 27 Liquid Glass specifications.
 */
@Composable
fun LiquidHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
    showTitleChevron: Boolean = false,
    navigationIcon: (@Composable () -> Unit)? = null,
    centerTitle: Boolean = false,
    titleFontSize: TextUnit? = null,
    hazeState: HazeState? = null,
    backdrop: Backdrop = LocalBackdrop.current,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val isLightTheme = !ThemeState.isDark
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val contentColor = if (isLightTheme) Color.Black else Color.White
    val subtitleColor = Color(0xFF8E8E93)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .iosProgressiveTopBarBackdrop(
                backdrop = backdrop,
                scrollEdgeProgress = 1f,
                isDark = !isLightTheme,
                tintAlphaMultiplier = 0.65f,
                fadeStartFraction = 0.22f,
                blurRadiusDp = 24f
            )
            .padding(top = statusBarTop)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        if (centerTitle) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 42.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (navigationIcon != null) {
                        navigationIcon()
                    } else if (onBack != null) {
                        LiquidBackCircleButton(
                            onClick = onBack,
                            backdrop = backdrop
                        )
                    }
                }
                Column(
                    modifier = Modifier.padding(horizontal = 52.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            fontSize = 11.5.sp,
                            color = subtitleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    content = actions
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (navigationIcon != null) {
                        navigationIcon()
                    } else if (onBack != null) {
                        LiquidBackCircleButton(
                            onClick = onBack,
                            backdrop = backdrop
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .then(
                                if (onTitleClick != null) Modifier.iosClickable(onClick = onTitleClick)
                                else Modifier
                            ),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = title,
                                fontSize = titleFontSize ?: if (onBack != null) 20.sp else 29.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = if (onBack != null) (-0.3).sp else (-0.6).sp,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (showTitleChevron && onTitleClick != null) {
                                androidx.compose.material3.Icon(
                                    imageVector = com.anish18.classflow.core.designsystem.icons.AppIcons.CaretDown,
                                    contentDescription = "Choose Date",
                                    tint = contentColor.copy(alpha = 0.55f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                color = subtitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    content = actions
                )
            }
        }
    }
}
