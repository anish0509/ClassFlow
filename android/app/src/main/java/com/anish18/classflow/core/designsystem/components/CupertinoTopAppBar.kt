package com.anish18.classflow.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.drawPlainBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.blur
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.lens
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.runtimeShaderEffect
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.vibrancy

private val TopAppBarBlurRadius = 24.dp

/**
 * Authentic Apple HIG Cupertino Top App Bar with live backdrop blur, AGSL MaterialTint,
 * vibrancy, and optical lens refraction matching iOS 27 Liquid Glass specifications.
 */
@Composable
fun CupertinoTopAppBar(
    title: String,
    scrollEdgeProgress: Float,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") backLabel: String? = null,
    navTitleVisible: Boolean = false,
    backdrop: Backdrop = LocalBackdrop.current,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val isDark = ThemeState.isDark

    val backgroundOpacity = 0.65f * scrollEdgeProgress
    val backgroundTint = if (isDark) {
        Color(0xFF28282C).copy(alpha = 0.65f)
    } else {
        Color(0xFFF8F8F8).copy(alpha = 0.70f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(statusBarHeight + 48.dp)
    ) {
        // Blur, Lens Refraction & Material Tint Backdrop
        if (scrollEdgeProgress > 0.001f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawPlainBackdrop(
                        backdrop = backdrop,
                        shape = { AbsoluteRoundedCornerShape(0.dp) },
                        effects = {
                            vibrancy()
                            blur(TopAppBarBlurRadius.toPx() * scrollEdgeProgress)
                            lens(
                                (8f.dp.toPx() * scrollEdgeProgress),
                                (14f.dp.toPx() * scrollEdgeProgress),
                                depthEffect = true
                            )
                            runtimeShaderEffect(
                                "MaterialTint",
                                """
    uniform shader content;

    layout(color) uniform half4 tint;
    uniform float tintIntensity;

    half4 main(float2 coord) {
        return mix(content.eval(coord), tint, tintIntensity);
    }""",
                                "content"
                            ) {
                                setColorUniform("tint", backgroundTint.copy(alpha = 1f))
                                setFloatUniform("tintIntensity", backgroundOpacity * backgroundTint.alpha)
                            }
                        }
                    )
                    .drawBehind {
                        val dividerAlpha = (if (isDark) 0.14f else 0.08f) * scrollEdgeProgress
                        val dividerColor = if (isDark) Color.White.copy(alpha = dividerAlpha) else Color.Black.copy(alpha = dividerAlpha)
                        drawLine(
                            color = dividerColor,
                            start = Offset(0f, size.height),
                            end = Offset(size.width, size.height),
                            strokeWidth = 0.5.dp.toPx()
                        )
                    }
            )
        }

        // Inner Top App Bar Bar (Status bar padded, 48.dp height)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = statusBarHeight)
                .height(48.dp)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            // Floating circular Liquid Glass Back Button matching iOS 26/27 pushed headers
            if (onBack != null) {
                LiquidBackCircleButton(
                    onClick = onBack,
                    backdrop = backdrop,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 8.dp)
                )
            }

            // Title & Subtitle in Center
            AnimatedVisibility(
                visible = !navTitleVisible,
                enter = fadeIn(tween(400)) + slideInVertically(tween(400)) { it / 2 },
                exit = fadeOut(tween(250)) + slideOutVertically(tween(250)) { it / 2 },
                modifier = Modifier.padding(horizontal = if (onBack != null) 72.dp else 16.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = title,
                        fontSize = if (subtitle != null) 15.sp else 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = InterFontFamily,
                        color = if (isDark) Color.White else Color(0xFF1C1C1E),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            fontSize = 11.5.sp,
                            fontFamily = InterFontFamily,
                            color = if (isDark) Color(0xFF98989D) else Color(0xFF8E8E93),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Actions on Right
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }

        // Hairline bottom border
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(0.5.dp)
                .alpha(scrollEdgeProgress)
                .background(
                    if (isDark) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.12f)
                )
        )
    }
}
