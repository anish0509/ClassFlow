package com.anish18.classflow.core.designsystem.glass.agsl.components

import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassJelly
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private val MenuMinWidth = 220.dp
private val MenuMaxWidth = 280.dp
private val MenuScreenMargin = 16.dp
private const val CaptureMarginDp = 48f
private const val NeckSigmaDp = 20f
private const val FieldCellsPerSigma = 4f
private const val FieldCells = 64f
private const val ScrubSlackDp = 24f
private const val ScrollSlopDp = 10f

internal class MotionSyncState(
    var lastTargetRect: RectF? = null,
    var lastSourceRect: RectF? = null,
    var prevExpanded: Boolean? = null,
)

internal class DrawRecordFlags(
    var rowsRecorded: Boolean = false,
    var triggerRecorded: Boolean = false,
    var rowsDirty: Boolean = true,
)

internal class LiquidMenuPlacement(
    val localSource: RectF,
    val resolvedMenuWidthPx: Float,
    val fullContentH: Float,
    val maxScroll: Float,
    val opensFromRight: Boolean,
    val opensAbove: Boolean,
    val targetRect: RectF,
    val cornerPx: Float,
    val captureBounds: RectF,
    val lockedFieldStep: Float,
)

@Composable
internal fun rememberLiquidMenuPlacement(
    screenW: Float,
    screenH: Float,
    composeDensity: Density,
    layoutDirection: LayoutDirection,
    topInsetPx: Float,
    bottomInsetPx: Float,
    anchorBounds: Rect,
    hostOriginInWindow: Offset,
    width: Dp?,
    cornerRadius: Dp,
    openOutsideAnchor: Boolean,
    outsideAnchorGap: Dp,
    expanded: Boolean,
    contentHeightPx: Int,
    latchedHeightPx: Float,
): LiquidMenuPlacement {
    val marginPx = with(composeDensity) {
        (if (screenW / composeDensity.density < 360f) 10.dp else MenuScreenMargin).toPx()
    }
    val gapPx = with(composeDensity) { outsideAnchorGap.toPx() }
    val availW = (screenW - marginPx * 2f).coerceAtLeast(1f)
    val topLimit = topInsetPx + marginPx * 0.5f
    val bottomLimit = (screenH - bottomInsetPx - marginPx).coerceAtLeast(topLimit + 44f)
    val maxH = (bottomLimit - topLimit).coerceAtLeast(44f)

    val localSource = remember(anchorBounds, hostOriginInWindow) {
        RectF(
            anchorBounds.left - hostOriginInWindow.x,
            anchorBounds.top - hostOriginInWindow.y,
            anchorBounds.right - hostOriginInWindow.x,
            anchorBounds.bottom - hostOriginInWindow.y,
        )
    }

    val resolvedMenuWidthPx = with(composeDensity) {
        (width?.toPx() ?: localSource.width().coerceIn(MenuMinWidth.toPx(), MenuMaxWidth.toPx()))
            .coerceAtMost(availW)
    }

    val fullContentH = if (!expanded && latchedHeightPx > 0f) latchedHeightPx else contentHeightPx.toFloat()
    val menuH = min(fullContentH, maxH).coerceAtLeast(1f)
    val maxScroll = max(fullContentH - menuH, 0f)

    val isLtr = layoutDirection == LayoutDirection.Ltr
    val opensFromRight = if (isLtr) {
        localSource.centerX() >= screenW * 0.35f || localSource.right >= screenW * 0.68f
    } else {
        localSource.centerX() >= screenW * 0.65f || localSource.left >= screenW * 0.32f
    }
    val targetLeft = (if (opensFromRight) localSource.right - resolvedMenuWidthPx else localSource.left)
        .coerceIn(marginPx, max(screenW - resolvedMenuWidthPx - marginPx, marginPx))

    val roomBelow = bottomLimit - localSource.top
    val roomAbove = localSource.bottom - topLimit
    val opensAbove = if (openOutsideAnchor) {
        (localSource.bottom + gapPx + menuH > bottomLimit) && (localSource.top - gapPx - menuH >= topLimit)
    } else {
        roomBelow < menuH && roomAbove > roomBelow
    }

    val targetTop = if (openOutsideAnchor) {
        val belowY = localSource.bottom + gapPx
        val aboveY = localSource.top - gapPx - menuH
        when {
            !opensAbove -> belowY.coerceIn(topLimit, max(bottomLimit - menuH, topLimit))
            else -> aboveY.coerceIn(topLimit, max(bottomLimit - menuH, topLimit))
        }
    } else {
        (if (opensAbove) localSource.bottom - menuH else localSource.top)
            .coerceIn(topLimit, max(bottomLimit - menuH, topLimit))
    }

    val targetRect = RectF(
        targetLeft,
        targetTop,
        targetLeft + resolvedMenuWidthPx,
        targetTop + menuH,
    )
    val cornerPx = min(with(composeDensity) { cornerRadius.toPx() }, menuH * 0.27f)
    val captureBounds = remember(
        localSource.left,
        localSource.top,
        localSource.right,
        localSource.bottom,
        targetRect.left,
        targetRect.top,
        targetRect.right,
        targetRect.bottom,
    ) {
        RectF(localSource).apply {
            union(targetRect)
            inset(-CaptureMarginDp * composeDensity.density, -CaptureMarginDp * composeDensity.density)
        }
    }
    val lockedFieldStep = remember(captureBounds.width(), captureBounds.height(), composeDensity.density) {
        max(
            NeckSigmaDp * composeDensity.density / FieldCellsPerSigma,
            max(captureBounds.width(), captureBounds.height()) / FieldCells,
        )
    }

    return LiquidMenuPlacement(
        localSource = localSource,
        resolvedMenuWidthPx = resolvedMenuWidthPx,
        fullContentH = fullContentH,
        maxScroll = maxScroll,
        opensFromRight = opensFromRight,
        opensAbove = opensAbove,
        targetRect = targetRect,
        cornerPx = cornerPx,
        captureBounds = captureBounds,
        lockedFieldStep = lockedFieldStep,
    )
}

@Composable
internal fun Modifier.liquidMenuScrubInput(
    expanded: Boolean,
    targetRect: RectF,
    maxScroll: Float,
    fullContentH: Float,
    composeDensity: Density,
    jelly: GlassJelly,
    scrubRegistry: LiquidMenuScrubRegistry,
    getScrollPx: () -> Float,
    onScrollChanged: (Float) -> Unit,
    getActiveRow: () -> MenuRowEntry?,
    onHighlightRow: (MenuRowEntry?, Boolean) -> Unit,
    onDismiss: () -> Unit,
): Modifier {
    val latestDismiss by rememberUpdatedState(onDismiss)
    val latestFullContentH by rememberUpdatedState(fullContentH)
    val latestGetScrollPx by rememberUpdatedState(getScrollPx)
    val latestOnScrollChanged by rememberUpdatedState(onScrollChanged)
    val latestGetActiveRow by rememberUpdatedState(getActiveRow)
    val latestOnHighlightRow by rememberUpdatedState(onHighlightRow)

    return this.pointerInput(
        expanded,
        targetRect.left,
        targetRect.top,
        targetRect.right,
        targetRect.bottom,
        maxScroll,
    ) {
        if (!expanded) return@pointerInput
        awaitPointerEventScope {
            var touchInside = false
            var dismissOnUp = false
            var startY = 0f
            var startScroll = 0f
            var scrolling = false
            val slopPx = with(composeDensity) { ScrollSlopDp.dp.toPx() }
            val slackPx = with(composeDensity) { ScrubSlackDp.dp.toPx() }

            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull() ?: continue
                val x = change.position.x
                val y = change.position.y

                when (event.type) {
                    PointerEventType.Press -> {
                        touchInside = targetRect.contains(x, y)
                        dismissOnUp = !touchInside
                        startY = y
                        val currentScroll = latestGetScrollPx()
                        startScroll = currentScroll
                        scrolling = false
                        if (touchInside) {
                            jelly.down(x, y)
                            val hit = scrubRegistry.nearestRow(
                                x - targetRect.left,
                                y - targetRect.top + currentScroll,
                                targetRect.width(),
                                latestFullContentH,
                                slackPx,
                            )
                            latestOnHighlightRow(hit, true)
                        }
                        event.changes.forEach { it.consume() }
                    }
                    PointerEventType.Move -> {
                        if (!touchInside) {
                            event.changes.forEach { it.consume() }
                            continue
                        }
                        val dy = y - startY
                        if (maxScroll > 0f && (scrolling || abs(dy) > slopPx)) {
                            if (!scrolling) {
                                latestOnHighlightRow(null, false)
                                jelly.releaseDrag()
                            }
                            scrolling = true
                            latestOnScrollChanged((startScroll - dy).coerceIn(0f, maxScroll))
                            event.changes.forEach { it.consume() }
                            continue
                        }
                        jelly.move(x, y)
                        val hit = scrubRegistry.nearestRow(
                            x - targetRect.left,
                            y - targetRect.top + latestGetScrollPx(),
                            targetRect.width(),
                            latestFullContentH,
                            slackPx,
                        )
                        latestOnHighlightRow(hit, false)
                        event.changes.forEach { it.consume() }
                    }
                    PointerEventType.Release -> {
                        jelly.release()
                        val directRow = scrubRegistry.rowAt(
                            x - targetRect.left,
                            y - targetRect.top + latestGetScrollPx(),
                            targetRect.width(),
                        )
                        val chosen = directRow ?: latestGetActiveRow()
                        when {
                            dismissOnUp -> latestDismiss()
                            chosen != null && !scrolling -> {
                                chosen.onClick()
                            }
                            else -> latestOnHighlightRow(null, false)
                        }
                        touchInside = false
                        dismissOnUp = false
                        scrolling = false
                        event.changes.forEach { it.consume() }
                    }
                    else -> {
                        if (event.type == PointerEventType.Exit || !change.pressed) {
                            jelly.release()
                            latestOnHighlightRow(null, false)
                        }
                    }
                }
            }
        }
    }
}
