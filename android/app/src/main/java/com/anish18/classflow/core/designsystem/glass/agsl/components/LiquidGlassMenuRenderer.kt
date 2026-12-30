package com.anish18.classflow.core.designsystem.glass.agsl.components

import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.Rect as AndroidRect
import android.graphics.RectF
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RenderNode
import android.graphics.Shader as AndroidShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassJelly
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassMotion
import com.anish18.classflow.core.designsystem.glass.menu.motion.GlassSpring
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassMenuConfig
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassRenderer
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassSurfaceState
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassTriggerConfig
import kotlin.math.max
import kotlin.math.min

private const val MinimumRowsScale = 0.25f
private const val PlateInsetDp = 8f
private const val MenuLightRadiusDp = 80f
private const val MenuLift = 0.018f
private const val MenuPool = 0.03f
private const val MenuRimLift = 0.12f
private const val TriggerLightRadiusDp = 38f
private const val TriggerLightLift = 0.055f
private const val TriggerLightPool = 0.07f
private const val TriggerLightRimLift = 0.3f

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class RenderNodesHolder {
    val backdropNode = RenderNode("ClassFlowGlassMenu.backdrop")
    val rowsNode = RenderNode("ClassFlowGlassMenu.rows")
    val triggerNode = RenderNode("ClassFlowGlassMenu.trigger")
    val plateNode = RenderNode("ClassFlowGlassMenu.plate")

    fun release() {
        backdropNode.discardDisplayList()
        rowsNode.discardDisplayList()
        triggerNode.discardDisplayList()
        plateNode.discardDisplayList()
    }
}

internal class MenuRenderBuffers {
    val surfaceState = GlassSurfaceState()
    val shownBounds = RectF()
    val windowLimits = AndroidRect()
    val plateRect = RectF()
    val orbClipPath = AndroidPath()
    val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
}

internal fun DrawScope.drawLiquidGlassMenuFrame(
    buffers: MenuRenderBuffers,
    currentHostCoords: LayoutCoordinates,
    placement: LiquidMenuPlacement,
    motion: GlassMotion,
    jelly: GlassJelly,
    plateTop: GlassSpring,
    plateHeight: GlassSpring,
    plateAlpha: GlassSpring,
    popoverMode: Boolean,
    animating: Boolean,
    isDark: Boolean,
    composeDensity: Density,
    layoutDirection: LayoutDirection,
    backdrop: LiquidGlassBackdrop,
    effectiveConfig: GlassMenuConfig,
    triggerConfig: GlassTriggerConfig,
    hasAnchorContent: Boolean,
    recordFlags: DrawRecordFlags,
    scrollPx: Float,
    lastDrawnScroll: Float,
    onRowsDrawn: (Float) -> Unit,
    rowsLayer: GraphicsLayer,
    triggerLayer: GraphicsLayer,
    backdropDrawScope: CanvasDrawScope,
    rowsDrawScope: CanvasDrawScope,
    triggerDrawScope: CanvasDrawScope,
    renderer: GlassRenderer?,
    nodes: RenderNodesHolder?,
) {
    val surfaceState = buffers.surfaceState
    val shownBounds = buffers.shownBounds
    val windowLimits = buffers.windowLimits
    val plateRect = buffers.plateRect
    val orbClipPath = buffers.orbClipPath
    val fallbackPaint = buffers.fallbackPaint

    val localSource = placement.localSource
    val targetRect = placement.targetRect
    val captureBounds = placement.captureBounds
    val lockedFieldStep = placement.lockedFieldStep

    val frame = motion.frame
    shownBounds.set(frame.bounds)
    val awayX = if (placement.opensFromRight) -1f else 1f
    val awayY = if (placement.opensAbove) -1f else 1f
    if (!popoverMode || frame.rowsOpacity > 0.45f) {
        jelly.deformMenu(shownBounds, awayX, awayY, composeDensity.density, effectiveConfig.jelly)
    }

    val nativeCanvas = drawContext.canvas.nativeCanvas
    val w = size.width.toInt().coerceAtLeast(1)
    val h = size.height.toInt().coerceAtLeast(1)
    windowLimits.set(0, 0, w, h)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        nativeCanvas.isHardwareAccelerated &&
        renderer != null &&
        nodes != null
    ) {
        val bNode = nodes.backdropNode
        bNode.setPosition(0, 0, w, h)
        val bRec = bNode.beginRecording(w, h)
        bRec.drawColor(if (isDark) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        backdropDrawScope.draw(
            density = composeDensity,
            layoutDirection = layoutDirection,
            canvas = Canvas(bRec),
            size = Size(w.toFloat(), h.toFloat()),
        ) {
            with(backdrop) { drawLiquidGlass(composeDensity, currentHostCoords, null) }
        }
        bNode.endRecording()

        val hasTrigger = hasAnchorContent && recordFlags.triggerRecorded
        surfaceState.incoming.set(shownBounds)
        surfaceState.captureBounds.set(captureBounds)
        surfaceState.lockedFieldStep = lockedFieldStep
        surfaceState.radiusX = frame.radiusX
        surfaceState.radiusY = frame.radiusY
        surfaceState.hasSource = hasTrigger || frame.smoothing > 0.01f
        surfaceState.source.set(frame.sourceLobe)
        if (!popoverMode) {
            val swell = jelly.swell(localSource.height(), composeDensity.density, triggerConfig.jelly) - 1f
            surfaceState.source.inset(-surfaceState.source.width() * swell / 2f, -surfaceState.source.height() * swell / 2f)
        }
        surfaceState.sourceRadius = min(surfaceState.source.width(), surfaceState.source.height()) / 2f
        surfaceState.smoothing = frame.smoothing
        surfaceState.lensHeight = frame.lensHeight
        surfaceState.lensAmount = frame.lensAmount
        val progress = frame.contentProgress
        val glassFadeT = (progress / 0.18f).coerceIn(0f, 1f)
        val glassFade = glassFadeT * glassFadeT * (3f - 2f * glassFadeT)
        surfaceState.materialProgress = progress
        surfaceState.surfaceOpacity = if (popoverMode) frame.surfaceOpacity else if (hasTrigger) glassFade else progress
        surfaceState.dark = isDark
        surfaceState.config = effectiveConfig
        surfaceState.trigger = triggerConfig

        val glow = jelly.glowValue * effectiveConfig.shine * progress
        if (glow > 0.001f) {
            surfaceState.pressX = jelly.lightPositionX
            surfaceState.pressY = jelly.lightPositionY
            surfaceState.pressRadius = MenuLightRadiusDp * composeDensity.density
            surfaceState.poolGain = MenuPool * glow
            surfaceState.pressLift = MenuLift * glow
            surfaceState.rimLift = MenuRimLift * glow
        } else {
            val tGlow = if (popoverMode) (1f - frame.rowsOpacity) * 0.55f * triggerConfig.shine else (1f - progress) * glassFade * triggerConfig.shine
            surfaceState.pressX = if (popoverMode) shownBounds.centerX() else localSource.centerX()
            surfaceState.pressY = if (popoverMode) shownBounds.centerY() else localSource.centerY()
            surfaceState.pressRadius = TriggerLightRadiusDp * composeDensity.density
            surfaceState.poolGain = TriggerLightPool * tGlow
            surfaceState.pressLift = TriggerLightLift * tGlow
            surfaceState.rimLift = TriggerLightRimLift * tGlow
        }

        val clipBehindOrb = popoverMode && (RectF.intersects(shownBounds, localSource) || frame.smoothing > 0.01f)
        if (clipBehindOrb) {
            orbClipPath.reset()
            orbClipPath.addOval(localSource, AndroidPath.Direction.CW)
            nativeCanvas.save()
            nativeCanvas.clipOutPath(orbClipPath)
        }

        renderer.warmPipelines(nativeCanvas)
        renderer.prepare(surfaceState)
        renderer.drawGlass(nativeCanvas, bNode, surfaceState, windowLimits)

        val targetWInt = targetRect.width().toInt().coerceAtLeast(1)
        val targetHInt = targetRect.height().toInt().coerceAtLeast(1)
        val rNode = nodes.rowsNode
        if (recordFlags.rowsDirty || lastDrawnScroll != scrollPx || !rNode.hasDisplayList()) {
            onRowsDrawn(scrollPx)
            rNode.setPosition(0, 0, targetWInt, targetHInt)
            val rRec = rNode.beginRecording(targetWInt, targetHInt)
            rowsDrawScope.draw(
                density = composeDensity,
                layoutDirection = layoutDirection,
                canvas = Canvas(rRec),
                size = Size(targetWInt.toFloat(), targetHInt.toFloat()),
            ) {
                translate(top = -scrollPx) {
                    drawLayer(rowsLayer)
                }
            }
            rNode.endRecording()
        }

        val zoom = frame.contentZoom
        rNode.setPivotX(0f)
        rNode.setPivotY(0f)
        rNode.setScaleX(shownBounds.width() / targetRect.width() * zoom)
        rNode.setScaleY(shownBounds.height() / targetRect.height() * zoom)
        rNode.setTranslationX(shownBounds.left + shownBounds.width() * 0.5f * (1f - zoom))
        rNode.setTranslationY(shownBounds.top + shownBounds.height() * 0.5f * (1f - zoom))
        rNode.setAlpha(frame.rowsOpacity)
        val rowBlurRadius = frame.contentBlur * effectiveConfig.morphBlur /
            max(min(rNode.scaleX, rNode.scaleY), MinimumRowsScale)
        rNode.setRenderEffect(
            if (rowBlurRadius > 0.01f) {
                AndroidRenderEffect.createBlurEffect(rowBlurRadius, rowBlurRadius, AndroidShader.TileMode.DECAL)
            } else {
                null
            },
        )

        val tNode = nodes.triggerNode
        if (hasTrigger && frame.sourceOpacity > 0.001f) {
            val lobe = surfaceState.source
            val tw = max(localSource.width().toInt(), 1)
            val th = max(localSource.height().toInt(), 1)
            tNode.setPosition(0, 0, tw, th)
            val tRec = tNode.beginRecording(tw, th)
            triggerDrawScope.draw(
                density = composeDensity,
                layoutDirection = layoutDirection,
                canvas = Canvas(tRec),
                size = Size(tw.toFloat(), th.toFloat()),
            ) {
                drawLayer(triggerLayer)
            }
            tNode.endRecording()

            val sourceZoom = frame.sourceZoom
            tNode.setPivotX(tw / 2f)
            tNode.setPivotY(th / 2f)
            tNode.setScaleX(lobe.width() / tw * sourceZoom)
            tNode.setScaleY(lobe.height() / th * sourceZoom)
            tNode.setTranslationX(lobe.centerX() - tw / 2f)
            tNode.setTranslationY(lobe.centerY() - th / 2f)
            tNode.setAlpha(frame.sourceOpacity)
            tNode.setRenderEffect(
                if (frame.sourceBlur > 0.01f) {
                    AndroidRenderEffect.createBlurEffect(frame.sourceBlur, frame.sourceBlur, AndroidShader.TileMode.DECAL)
                } else {
                    null
                },
            )
        }

        val drawPlate = plateAlpha.value > 0.001f && plateHeight.value > 0f
        val pNode = nodes.plateNode
        if (drawPlate) {
            pNode.setPosition(0, 0, targetWInt, targetHInt)
            val pRec = pNode.beginRecording(targetWInt, targetHInt)
            val pTop = plateTop.value - scrollPx
            plateRect.set(
                PlateInsetDp * composeDensity.density,
                pTop,
                targetRect.width() - PlateInsetDp * composeDensity.density,
                pTop + plateHeight.value,
            )
            renderer.drawHighlightPlate(
                canvas = pRec,
                plate = plateRect,
                alpha = plateAlpha.value,
                lightX = jelly.lightPositionX - targetRect.left,
                dark = isDark,
                strength = effectiveConfig.highlightOpacity,
                shine = effectiveConfig.shine,
            )
            pNode.endRecording()
            pNode.setPivotX(0f)
            pNode.setPivotY(0f)
            pNode.setScaleX(rNode.scaleX)
            pNode.setScaleY(rNode.scaleY)
            pNode.setTranslationX(rNode.translationX)
            pNode.setTranslationY(rNode.translationY)
            pNode.setAlpha(frame.rowsOpacity)
        }

        renderer.drawForeground(
            canvas = nativeCanvas,
            state = surfaceState,
            warp = animating && (!hasTrigger || glassFade > 0.02f),
            portalBlur = frame.portalBlur * effectiveConfig.morphBlur,
        ) { recording ->
            if (hasTrigger && frame.sourceOpacity > 0.001f) recording.drawRenderNode(tNode)
            if (frame.rowsOpacity > 0.001f) {
                if (drawPlate) recording.drawRenderNode(pNode)
                recording.drawRenderNode(rNode)
            }
        }
        if (clipBehindOrb) {
            nativeCanvas.restore()
        }
    } else {
        // Software / API < 33 fallback
        fallbackPaint.color = if (isDark) android.graphics.Color.rgb(30, 30, 32) else android.graphics.Color.rgb(245, 245, 247)
        fallbackPaint.alpha = (255 * frame.contentProgress).toInt()
        val r = min(frame.radiusX, frame.radiusY)
        nativeCanvas.drawRoundRect(shownBounds, r, r, fallbackPaint)
        if (frame.rowsOpacity > 0.01f) {
            drawIntoCanvas { canvas ->
                canvas.save()
                val sx = shownBounds.width() / targetRect.width()
                val sy = shownBounds.height() / targetRect.height()
                canvas.translate(shownBounds.left, shownBounds.top)
                canvas.scale(sx, sy)
                drawLayer(rowsLayer)
                canvas.restore()
            }
        }
    }
}
