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
import com.anish18.classflow.core.designsystem.glass.engine.Backdrop
import com.anish18.classflow.core.designsystem.glass.engine.drawPlainBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.effects.blur
import com.anish18.classflow.core.designsystem.glass.engine.effects.lens
import com.anish18.classflow.core.designsystem.glass.engine.effects.runtimeShaderEffect
import com.anish18.classflow.core.designsystem.glass.engine.effects.vibrancy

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
    includeStatusBarPadding: Boolean = true,
    isModalSurface: Boolean = !includeStatusBarPadding,
    navigationIcon: (@Composable () -> Unit)? = null,
    backdrop: Backdrop = LocalBackdrop.current,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val statusBarHeight = if (includeStatusBarPadding) {
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    } else {
        0.dp
    }
    val isDark = ThemeState.isDark

    val navBarHeight = 50.dp
    val fadeSkirt = 46.dp
    Box(
        modifier = modifier.fillMaxWidth()
    ) {
        // Progressive Scroll Edge Blur & Scrim extending softly below header (no hard cut or border line)
        if (scrollEdgeProgress > 0.001f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(statusBarHeight + navBarHeight + fadeSkirt)
                    .iosProgressiveTopBarBackdrop(
                        backdrop = backdrop,
                        scrollEdgeProgress = scrollEdgeProgress,
                        isDark = isDark,
                        isModalSurface = isModalSurface
                    )
            )
        }

        // Inner Top App Bar (Status bar padded, 50.dp height)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = statusBarHeight)
                .height(navBarHeight)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            // Floating navigation action on Left (custom Close pill or circular Liquid Glass Back Button)
            if (navigationIcon != null) {
                Box(modifier = Modifier.align(Alignment.CenterStart)) {
                    navigationIcon()
                }
            } else if (onBack != null) {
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
                modifier = Modifier.padding(horizontal = if (onBack != null || navigationIcon != null) 88.dp else 16.dp)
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
                            color = if (isDark) Color(0xFF98989D) else Color(0xFF636366),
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
    }
}

@androidx.compose.runtime.Immutable
data class InlineLargeTitleScrollState(
    val scrollEdgeProgress: Float,
    val largeTitleAlpha: Float,
    val navTitleVisible: Boolean
)

/**
 * Computes iOS `.inlineLarge` navigation collapse state from a scrollable [androidx.compose.foundation.lazy.LazyListState].
 * Fades the large title out before it enters the status bar and transitions smoothly into the centered inline title.
 */
@Composable
fun rememberInlineLargeTitleState(
    listState: androidx.compose.foundation.lazy.LazyListState
): InlineLargeTitleScrollState {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val fadeSpanPx = with(density) { 16.dp.toPx() }
    val inlineThresholdPx = with(density) { 12.dp.toPx() }
    val edgeSpanPx = with(density) { 20.dp.toPx() }

    val scrollOffset = androidx.compose.runtime.remember(listState, density) {
        androidx.compose.runtime.derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset.toFloat()
            } else {
                with(density) { 64.dp.toPx() }
            }
        }
    }

    val largeTitleAlpha = androidx.compose.runtime.remember(scrollOffset, fadeSpanPx) {
        androidx.compose.runtime.derivedStateOf {
            (1f - (scrollOffset.value / fadeSpanPx)).coerceIn(0f, 1f)
        }
    }

    val navTitleVisible = androidx.compose.runtime.remember(listState, inlineThresholdPx) {
        androidx.compose.runtime.derivedStateOf {
            listState.firstVisibleItemIndex == 0 &&
                listState.firstVisibleItemScrollOffset < inlineThresholdPx
        }
    }

    val scrollEdgeProgress = androidx.compose.animation.core.animateFloatAsState(
        targetValue = (scrollOffset.value / edgeSpanPx).coerceIn(0f, 1f),
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 750f),
        label = "TopScrollEdge"
    )

    return InlineLargeTitleScrollState(
        scrollEdgeProgress = scrollEdgeProgress.value,
        largeTitleAlpha = largeTitleAlpha.value,
        navTitleVisible = navTitleVisible.value
    )
}

/**
 * Shared scroll-edge blur progress tracker for `.inline` pushed subpages.
 */
@Composable
fun rememberScrollEdgeProgress(
    listState: androidx.compose.foundation.lazy.LazyListState
): Float {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val edgeSpanPx = with(density) { 24.dp.toPx() }
    val targetProgress = androidx.compose.runtime.remember(listState, edgeSpanPx) {
        androidx.compose.runtime.derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset.toFloat() / edgeSpanPx).coerceIn(0f, 1f)
        }
    }
    return androidx.compose.animation.core.animateFloatAsState(
        targetValue = targetProgress.value,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 750f),
        label = "InlineScrollEdge"
    ).value
}

/**
 * Shared scroll-edge blur progress tracker for `.inline` vertically scrolled subpages.
 */
@Composable
fun rememberScrollEdgeProgress(
    scrollState: androidx.compose.foundation.ScrollState
): Float {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val edgeSpanPx = with(density) { 24.dp.toPx() }
    val targetProgress = androidx.compose.runtime.remember(scrollState, edgeSpanPx) {
        androidx.compose.runtime.derivedStateOf {
            (scrollState.value.toFloat() / edgeSpanPx).coerceIn(0f, 1f)
        }
    }
    return androidx.compose.animation.core.animateFloatAsState(
        targetValue = targetProgress.value,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 750f),
        label = "ColumnScrollEdge"
    ).value
}

/**
 * Shared iOS 27 progressive scroll-edge blur & fade scrim without hard box boundaries or bottom hairlines.
 */
fun Modifier.iosProgressiveTopBarBackdrop(
    backdrop: Backdrop,
    scrollEdgeProgress: Float,
    isDark: Boolean,
    isModalSurface: Boolean = false,
    tintAlphaMultiplier: Float = 1f,
    fadeStartFraction: Float = 0.56f,
    blurRadiusDp: Float = 38f
): Modifier {
    val progress = scrollEdgeProgress.coerceIn(0f, 1f)
    if (progress <= 0.001f) return this

    val tintColor = when {
        isDark && isModalSurface -> Color(0xFF141416)
        isDark -> Color(0xFF000000)
        else -> Color(0xFFF2F2F7)
    }
    val topTintAlpha = ((if (isDark) 0.86f else 0.88f) * tintAlphaMultiplier).coerceIn(0f, 0.96f)
    val bottomTintAlpha = ((if (isDark) 0.20f else 0.28f) * tintAlphaMultiplier).coerceIn(0f, 0.85f)

    return this.drawPlainBackdrop(
        backdrop = backdrop,
        shape = { AbsoluteRoundedCornerShape(0.dp) },
        effects = {
            // Cascaded dual-pass Gaussian blur (without contrast-boosting vibrancy) turns thin
            // white/dark text into a true iOS soft atmospheric mist while colored icons glow softly.
            val primaryBlurPx = blurRadiusDp.dp.toPx()
            val secondaryBlurPx = (blurRadiusDp * 0.62f).dp.toPx()
            blur(primaryBlurPx)
            blur(secondaryBlurPx)
            // blur() expands the offscreen layer by `padding` pixels around all edges,
            // so composable-local Y=0 starts at `coord.y = padding` inside the shader.
            val layerYPadding = padding
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                runtimeShaderEffect(
                    "ProgressiveTopEdgeFade",
                    """
    uniform shader content;
    uniform float2 size;
    uniform float yOffset;
    layout(color) uniform half4 tint;
    uniform float topTintAlpha;
    uniform float bottomTintAlpha;
    uniform float edgeProgress;
    uniform float fadeStartFraction;

    half4 main(float2 coord) {
        half4 blurred = content.eval(coord);
        float localY = coord.y - yOffset;
        float ny = clamp(localY / max(size.y, 1.0), 0.0, 1.0);
        // Keep 100% blurred coverage across status bar and inline title, then dissolve smoothly below.
        float fadeStart = clamp(fadeStartFraction, 0.0, 0.999);
        float bt = smoothstep(fadeStart, 1.0, ny);
        float bs = bt * bt * (3.0 - 2.0 * bt);
        float mask = (1.0 - bs) * edgeProgress;
        // Fade tint continuously from top status bar through the title so no dark shelf forms.
        float tt = smoothstep(0.18, 1.0, ny);
        float tintStrength = mix(topTintAlpha, bottomTintAlpha, tt);
        return mix(blurred, tint, tintStrength) * mask;
    }""",
                    "content"
                ) {
                    setFloatUniform("size", size.width, size.height)
                    setFloatUniform("yOffset", layerYPadding)
                    setColorUniform("tint", tintColor)
                    setFloatUniform("topTintAlpha", topTintAlpha)
                    setFloatUniform("bottomTintAlpha", bottomTintAlpha)
                    setFloatUniform("edgeProgress", progress)
                    setFloatUniform("fadeStartFraction", fadeStartFraction)
                }
            }
        }
    )
}
