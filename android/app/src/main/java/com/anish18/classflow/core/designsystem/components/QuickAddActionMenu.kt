package com.anish18.classflow.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.anish18.classflow.R
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyFloatingChromeGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.floatingChromeDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.effects.glassFallbackSpecular
import com.anish18.classflow.core.designsystem.glass.agsl.effects.glassFallbackSurfaceColor
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.glass.agsl.sources.LiquidEmptySource
import com.anish18.classflow.core.designsystem.glass.engine.Backdrop
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.ThemeState
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun lerpOffset(start: Offset, end: Offset, fraction: Float): Offset =
    Offset(lerp(start.x, end.x, fraction), lerp(start.y, end.y, fraction))

/**
 * Shared glass Liquid Glass floating chrome capsule orb used for Add / Search bottom actions.
 */
@Composable
fun LiquidFloatingActionOrb(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 62.dp,
    originHidden: Boolean = false,
    backdrop: Backdrop = LocalBackdrop.current,
    liquidBackdrop: LiquidGlassBackdrop = LocalLiquidGlassBackdrop.current ?: remember(backdrop) { backdrop.toLiquidGlassBackdrop() },
    onButtonPositioned: ((Rect) -> Unit)? = null,
    pulseKey: Any? = null,
    chromeAlpha: (() -> Float)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val isDark = ThemeState.isDark
    val localLiquidBackdrop = LocalLiquidGlassBackdrop.current
    val effectiveLiquidGlassBackdrop: LiquidGlassBackdrop = when {
        liquidBackdrop !is LiquidEmptySource -> liquidBackdrop
        localLiquidBackdrop != null && localLiquidBackdrop !is LiquidEmptySource -> localLiquidBackdrop
        else -> remember(backdrop) { backdrop.toLiquidGlassBackdrop() }
    }
    effectiveLiquidGlassBackdrop.readSamplingState()

    val buttonMotion = rememberLiquidGlassButtonMotion(
        pressLift = 5.dp,
        maxTravel = 16.dp,
        dragResponse = 0.30f,
        stretchAmount = 0.095f,
        glowIntensity = 0.24f,
    )
    val pulseScale = remember { Animatable(1f) }
    var didInitPulse by remember { mutableStateOf(false) }
    LaunchedEffect(pulseKey) {
        if (!didInitPulse) {
            didInitPulse = true
            return@LaunchedEffect
        }
        if (pulseKey != null) {
            pulseScale.snapTo(0.955f)
            pulseScale.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = 420f))
        }
    }

    Box(
        modifier = modifier
            .size(buttonSize)
            .onGloballyPositioned { coordinates ->
                if (coordinates.isAttached && !originHidden) {
                    onButtonPositioned?.invoke(coordinates.boundsInWindow())
                }
            }
            .graphicsLayer {
                alpha = if (originHidden) 0f else 1f
            }
            .liquidGlassButtonInput(
                motion = buttonMotion,
                enabled = !originHidden,
                consumesDrag = true,
                contentDescription = contentDescription,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    alpha = (chromeAlpha?.invoke() ?: 1f).coerceIn(0f, 1f)
                }
                .drawLiquidGlass(
                    backdrop = effectiveLiquidGlassBackdrop,
                    shape = { LiquidCapsule() },
                    specular = if (LiquidGlass.supportsRefraction) null else {
                        { glassFallbackSpecular(!isDark) }
                    },
                    depthShadow = { floatingChromeDepthShadow(!isDark) },
                    layerBlock = {
                        with(buttonMotion) { applyTransform(extraScale = pulseScale.value) }
                    },
                    effects = {
                        applyFloatingChromeGlass(
                            density = density,
                            isLightTheme = !isDark,
                        )
                    },
                    onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                        { drawRect(glassFallbackSurfaceColor(!isDark)) }
                    }
                )
                .then(
                    if (originHidden) Modifier else Modifier.liquidGlassButtonHighlight(buttonMotion) { CircleShape }
                )
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    with(buttonMotion) { applyTransform(extraScale = pulseScale.value) }
                },
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

/**
 * Geometric vector morphing icon that transforms seamlessly inside a single persistent orb
 * between Plus (`+`), MagnifyingGlass (`🔍`), and Close (`✕`).
 */
@Composable
fun MorphingActionOrbIcon(
    isSearchMode: Boolean,
    isCloseMode: Boolean,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val modeProgress by animateFloatAsState(
        targetValue = if (isSearchMode) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f),
        label = "action_orb_mode_morph"
    )
    val closeProgress by animateFloatAsState(
        targetValue = if (isCloseMode) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 380f),
        label = "action_orb_close_morph"
    )

    val m = modeProgress.coerceIn(0f, 1f)
    val c = closeProgress.coerceIn(0f, 1f)
    val morphActivity = max(sin(m * PI), sin(c * PI)).toFloat().coerceIn(0f, 1f)

    val iconScale = 1f - 0.08f * morphActivity
    val density = LocalDensity.current
    val strokePx = with(density) { 2.3.dp.toPx() }

    Canvas(
        modifier = modifier
            .size(23.dp)
            .graphicsLayer {
                scaleX = iconScale
                scaleY = iconScale
            }
    ) {
        val s = size.minDimension

        // 1. Magnifying glass lens loop (blooms in as Plus -> Search, folds back for Plus or X)
        val ringOpen = smoothstep(0.10f, 1.0f, m)
        val ringClose = 1f - smoothstep(0f, 0.72f, c)
        val ringWeight = ringOpen * ringClose
        val ringAlpha = (smoothstep(0.06f, 0.34f, m) * (1f - smoothstep(0f, 0.52f, c))).coerceIn(0f, 1f)
        if (ringAlpha > 0.01f && ringWeight > 0.01f) {
            val radius = lerp(0.03f * s, 0.255f * s, ringWeight)
            val center = Offset(
                lerp(0.50f * s, 0.43f * s, ringWeight),
                lerp(0.50f * s, 0.43f * s, ringWeight)
            )
            drawArc(
                color = tint.copy(alpha = tint.alpha * ringAlpha),
                startAngle = -135f,
                sweepAngle = 360f * ringWeight,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        // 2. Primary continuous stroke: Plus vertical bar -> Search handle -> X diagonal (\)
        val plusV1 = Offset(0.50f * s, 0.19f * s)
        val plusV2 = Offset(0.50f * s, 0.81f * s)
        val handle1 = Offset(0.61f * s, 0.61f * s)
        val handle2 = Offset(0.825f * s, 0.825f * s)
        val x1Start = Offset(0.24f * s, 0.24f * s)
        val x1End = Offset(0.76f * s, 0.76f * s)

        val modeP1 = lerpOffset(plusV1, handle1, m)
        val modeP2 = lerpOffset(plusV2, handle2, m)
        drawLine(
            color = tint,
            start = lerpOffset(modeP1, x1Start, c),
            end = lerpOffset(modeP2, x1End, c),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )

        // 3. Plus horizontal arm shrinking/rotating cleanly into the expanding loop
        val hWeight = (1f - smoothstep(0f, 0.54f, m)) * (1f - smoothstep(0f, 0.45f, c))
        if (hWeight > 0.01f) {
            val halfArm = 0.31f * s * hWeight
            val pivot = Offset(0.50f * s, 0.50f * s)
            rotate(degrees = 45f * (1f - hWeight), pivot = pivot) {
                drawLine(
                    color = tint.copy(alpha = tint.alpha * hWeight),
                    start = Offset(pivot.x - halfArm, pivot.y),
                    end = Offset(pivot.x + halfArm, pivot.y),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }
        }

        // 4. Close (X) counter-diagonal (/) blooming out when search is active
        val x2Weight = smoothstep(0.14f, 1.0f, c)
        val x2Alpha = smoothstep(0.05f, 0.42f, c)
        if (x2Alpha > 0.01f && x2Weight > 0.01f) {
            val d = 0.26f * s * x2Weight
            val cx = 0.50f * s
            val cy = 0.50f * s
            drawLine(
                color = tint.copy(alpha = tint.alpha * x2Alpha),
                start = Offset(cx + d, cy - d),
                end = Offset(cx - d, cy + d),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Stacked stacked Liquid Glass pill action menu aligned right above the Add orb.
 * Each pill uses the exact same frosted floating chrome glass glass as [LiquidFloatingActionOrb]
 * and animates in a Material 3 Expressive bottom-to-top staggered wave.
 */
@Composable
fun MorphingAddActionMenu(
    isOpen: Boolean,
    onToggleOpen: () -> Unit,
    onDismiss: () -> Unit,
    onAddClass: () -> Unit,
    onAddCourse: () -> Unit,
    onAddExam: () -> Unit,
    onAddTask: () -> Unit,
    onAddHoliday: () -> Unit,
    onAddSemester: () -> Unit = {},
    modifier: Modifier = Modifier,
    buttonSize: Dp = 62.dp,
    showButton: Boolean = true,
    @Suppress("UNUSED_PARAMETER") anchorBounds: Rect? = null,
    @Suppress("UNUSED_PARAMETER") onOriginVisibilityChanged: ((Boolean) -> Unit)? = null,
    onCollapseFinished: (() -> Unit)? = null,
    onButtonPositioned: ((Rect) -> Unit)? = null,
    backdrop: Backdrop = LocalBackdrop.current,
    liquidBackdrop: LiquidGlassBackdrop = LocalLiquidGlassBackdrop.current ?: remember(backdrop) { backdrop.toLiquidGlassBackdrop() }
) {
    val classIcon = ImageVector.vectorResource(R.drawable.ic_class)
    val courseIcon = ImageVector.vectorResource(R.drawable.ic_course)
    val examIcon = ImageVector.vectorResource(R.drawable.ic_exam)
    val taskIcon = ImageVector.vectorResource(R.drawable.ic_task)
    val holidayIcon = ImageVector.vectorResource(R.drawable.ic_holiday)
    val semesterIcon = ImageVector.vectorResource(R.drawable.ic_calendar)

    val items = remember(
        onAddClass, onAddCourse, onAddExam, onAddTask, onAddHoliday, onAddSemester,
        classIcon, courseIcon, examIcon, taskIcon, holidayIcon, semesterIcon
    ) {
        listOf(
            LiquidAddMenuItem(
                id = "class",
                label = "Add Class Session",
                icon = classIcon,
                tint = Color(0xFF008CFF),
                onClick = onAddClass
            ),
            LiquidAddMenuItem(
                id = "course",
                label = "Add Course",
                icon = courseIcon,
                tint = Color(0xFF9E59F2),
                onClick = onAddCourse
            ),
            LiquidAddMenuItem(
                id = "task",
                label = "Add Task / Assignment",
                icon = taskIcon,
                tint = Color(0xFFFF9400),
                onClick = onAddTask
            ),
            LiquidAddMenuItem(
                id = "exam",
                label = "Add Exam / Test",
                icon = examIcon,
                tint = Color(0xFFFF385E),
                onClick = onAddExam
            ),
            LiquidAddMenuItem(
                id = "holiday",
                label = "Add Holiday",
                icon = holidayIcon,
                tint = Color(0xFF33C759),
                onClick = onAddHoliday
            ),
            LiquidAddMenuItem(
                id = "semester",
                label = "Add Semester",
                icon = semesterIcon,
                tint = Color(0xFF2ECCCA),
                onClick = onAddSemester
            )
        )
    }

    val isDark = ThemeState.isDark
    val haptic = LocalHapticFeedback.current
    val localLiquidBackdrop = LocalLiquidGlassBackdrop.current
    val effectiveLiquidBackdrop: LiquidGlassBackdrop = when {
        liquidBackdrop !is LiquidEmptySource -> liquidBackdrop
        localLiquidBackdrop != null && localLiquidBackdrop !is LiquidEmptySource -> localLiquidBackdrop
        else -> remember(backdrop) { backdrop.toLiquidGlassBackdrop() }
    }
    effectiveLiquidBackdrop.readSamplingState()

    val menuItemStyle = remember {
        TextStyle(
            fontSize = 15.5.sp,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium
        )
    }

    var keepMenuMounted by remember { mutableStateOf(isOpen) }
    LaunchedEffect(isOpen) {
        if (isOpen) {
            keepMenuMounted = true
        } else if (keepMenuMounted) {
            delay(280L)
            keepMenuMounted = false
            onCollapseFinished?.invoke()
        }
    }

    if (!showButton && !keepMenuMounted) return

    Box(
        modifier = modifier.wrapContentHeight(),
        contentAlignment = Alignment.BottomEnd
    ) {
        if (keepMenuMounted) {
            Column(
                modifier = Modifier
                    .padding(end = 16.dp, bottom = 14.dp + buttonSize + 16.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items.forEachIndexed { index, item ->
                    val indexFromBottom = items.lastIndex - index
                    LiquidAddMenuPillButton(
                        item = item,
                        indexFromBottom = indexFromBottom,
                        indexFromTop = index,
                        isOpen = isOpen,
                        isDark = isDark,
                        backdrop = effectiveLiquidBackdrop,
                        textStyle = menuItemStyle,
                        haptic = haptic,
                        onDismiss = onDismiss,
                    )
                }
            }
        }

        if (showButton) {
            LiquidFloatingActionOrb(
                onClick = onToggleOpen,
                contentDescription = if (isOpen) "Close menu" else "Add item",
                buttonSize = buttonSize,
                backdrop = backdrop,
                liquidBackdrop = effectiveLiquidBackdrop,
                onButtonPositioned = onButtonPositioned,
                pulseKey = isOpen,
                modifier = Modifier.padding(end = 16.dp, bottom = 14.dp)
            ) {
                MorphingActionOrbIcon(
                    isSearchMode = false,
                    isCloseMode = isOpen,
                    tint = if (isDark) Color(0xFFFFFFFF) else Color(0xFF000000)
                )
            }
        }
    }
}

private val SidePopMoveOpenSpring = spring<Float>(dampingRatio = 0.56f, stiffness = 270f)
private val SidePopElasticXOpenSpring = spring<Float>(dampingRatio = 0.52f, stiffness = 245f)
private val SidePopElasticYOpenSpring = spring<Float>(dampingRatio = 0.60f, stiffness = 310f)
private val SidePopCloseSpring = spring<Float>(dampingRatio = 0.84f, stiffness = 680f)

@Composable
private fun LiquidAddMenuPillButton(
    item: LiquidAddMenuItem,
    indexFromBottom: Int,
    indexFromTop: Int,
    isOpen: Boolean,
    isDark: Boolean,
    backdrop: LiquidGlassBackdrop,
    textStyle: TextStyle,
    haptic: HapticFeedback,
    onDismiss: () -> Unit,
) {
    val density = LocalDensity.current
    val moveProgress = remember { Animatable(0f) }
    val scaleXProgress = remember { Animatable(0f) }
    val scaleYProgress = remember { Animatable(0f) }
    val alphaProgress = remember { Animatable(0f) }

    LaunchedEffect(isOpen) {
        if (isOpen) {
            if (alphaProgress.value < 0.01f) {
                moveProgress.snapTo(0f)
                scaleXProgress.snapTo(0f)
                scaleYProgress.snapTo(0f)
            }
            val openDelayMs = indexFromBottom * 34L
            launch {
                if (openDelayMs > 0L) delay(openDelayMs)
                moveProgress.animateTo(1f, SidePopMoveOpenSpring)
            }
            launch {
                if (openDelayMs > 0L) delay(openDelayMs)
                scaleXProgress.animateTo(1f, SidePopElasticXOpenSpring)
            }
            launch {
                if (openDelayMs > 0L) delay(openDelayMs)
                scaleYProgress.animateTo(1f, SidePopElasticYOpenSpring)
            }
            launch {
                if (openDelayMs > 0L) delay(openDelayMs)
                alphaProgress.animateTo(1f, tween(durationMillis = 170, easing = FastOutSlowInEasing))
            }
        } else {
            val closeDelayMs = indexFromTop * 16L
            launch {
                if (closeDelayMs > 0L) delay(closeDelayMs)
                // 0.125 maps seamlessly to scale=0.72f and +26dp right drift without snapping on interrupt
                moveProgress.animateTo(0.125f, SidePopCloseSpring)
            }
            launch {
                if (closeDelayMs > 0L) delay(closeDelayMs)
                scaleXProgress.animateTo(0.125f, SidePopCloseSpring)
            }
            launch {
                if (closeDelayMs > 0L) delay(closeDelayMs)
                scaleYProgress.animateTo(0.125f, SidePopCloseSpring)
            }
            launch {
                if (closeDelayMs > 0L) delay(closeDelayMs)
                alphaProgress.animateTo(0f, tween(durationMillis = 140, easing = FastOutLinearInEasing))
            }
        }
    }

    val buttonMotion = rememberLiquidGlassButtonMotion(
        pressLift = 4.dp,
        maxTravel = 14.dp,
        dragResponse = 0.28f,
        stretchAmount = 0.08f,
        glowIntensity = 0.24f,
    )
    val startShiftXPx = with(density) { 32.dp.toPx() }
    val startShiftYPx = with(density) { 12.dp.toPx() }
    val labelColor = if (isDark) Color.White else Color(0xFF0B0F16)
    val iconTint = if (item.tint != Color.Unspecified) {
        item.tint
    } else if (isDark) {
        Color.White
    } else {
        Color(0xFF1C1C1E)
    }

    Row(
        modifier = Modifier
            .height(50.dp)
            .wrapContentWidth()
            .drawLiquidGlass(
                backdrop = backdrop,
                shape = { LiquidCapsule() },
                specular = if (LiquidGlass.supportsRefraction) null else {
                    { glassFallbackSpecular(!isDark) }
                },
                depthShadow = { floatingChromeDepthShadow(!isDark) },
                layerBlock = {
                    with(buttonMotion) { applyTransform() }
                    val pm = moveProgress.value
                    val px = scaleXProgress.value
                    val py = scaleYProgress.value
                    val a = alphaProgress.value.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(1.0f, 0.5f)
                    scaleX *= lerp(0.66f, 1f, px).coerceAtLeast(0.4f)
                    scaleY *= lerp(0.68f, 1f, py).coerceAtLeast(0.4f)
                    translationX += lerp(startShiftXPx, 0f, pm)
                    translationY += lerp(startShiftYPx, 0f, pm)
                    alpha = a
                },
                effects = {
                    applyFloatingChromeGlass(
                        density = density,
                        isLightTheme = !isDark,
                    )
                },
                onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                    { drawRect(glassFallbackSurfaceColor(!isDark)) }
                }
            )
            .liquidGlassButtonHighlight(buttonMotion) { CircleShape }
            .liquidGlassButtonInput(
                motion = buttonMotion,
                enabled = isOpen,
                consumesDrag = true,
                contentDescription = item.label,
                onClick = {
                    if (!isOpen) return@liquidGlassButtonInput
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDismiss()
                    item.onClick()
                }
            )
            .padding(start = 18.dp, end = 22.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (item.icon != null) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(11.dp))
        }
        Text(
            text = item.label,
            style = textStyle,
            color = labelColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
