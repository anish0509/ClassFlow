package com.anish18.classflow.core.designsystem.glass.menu.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RecordingCanvas
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import com.anish18.classflow.core.designsystem.glass.menu.field.GlassFieldTexture
import com.anish18.classflow.core.designsystem.glass.menu.field.GlassGaussianField
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class GlassRenderer(private val density: Float, private val minimumFieldStep: Float) {
    private val material = compileShader(GlassMaterialShader, "GlassMaterialShader")
    private val shadow = compileShader(GlassShadowShader, "GlassShadowShader")
    private val shadowPaint = Paint().apply { shader = shadow }
    private val platePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowRect = RectF()
    private val foregroundRect = Rect()
    private val warmPaint = Paint().apply { color = Color.WHITE }
    private val windowLimits = Rect()
    private val portal = compileShader(GlassPortalShader, "GlassPortalShader")
    private val glassNode = RenderNode("ClassFlowGlassMenu.glass")
    private val foregroundNode = RenderNode("ClassFlowGlassMenu.foreground")
    private val field = GlassGaussianField(minimumFieldStep)
    private val texture = GlassFieldTexture()
    private val nodeRect = Rect()
    private val union = RectF()
    private var pipelinesSeeded = false
    private var warmBlurCursor = 0
    private var released = false

    private var cachedPlateGradient: RadialGradient? = null
    private var cachedPlateLightX = Float.NaN
    private var cachedPlateCenterY = Float.NaN
    private var cachedPlateRadius = Float.NaN
    private var cachedPlateCenterColor = 0
    private var cachedPlateEdgeColor = 0

    init {
        warmField()
    }

    private fun compileShader(source: String, label: String): RuntimeShader? {
        return try {
            RuntimeShader(source)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Failed to compile $label", e)
            null
        } catch (e: RuntimeException) {
            Log.w(TAG, "Unexpected error creating $label", e)
            null
        }
    }

    private fun warmField() {
        val step = minimumFieldStep
        val unit = density
        if (!fieldWarmScheduled.compareAndSet(false, true)) return
        warmExecutor.execute {
            val warm = GlassGaussianField(step)
            val menu = RectF(0f, 0f, 250f * unit, 335f * unit)
            val trigger = RectF(100f * unit, 0f, 250f * unit, 44f * unit)
            repeat(WarmRounds) { round ->
                warm.update(menu, 80f * unit, 80f * unit, trigger, 22f * unit, (2f + round % 18) * unit)
            }
        }
    }

    fun warmPipelines(canvas: Canvas): Boolean {
        if (released) return false
        val mat = material
        val shd = shadow
        val prt = portal
        if (!pipelinesSeeded) {
            pipelinesSeeded = true
            texture.preallocate()
            mat?.let { texture.bindPrepared(it) }
            prt?.let { texture.bindPrepared(it) }
            shd?.let { texture.bindPrepared(it) }
            mat?.setFloatUniform("surfaceOpacity", 0f)
            shd?.setFloatUniform("surfaceOpacity", 0f)
            if (shd != null) {
                canvas.drawRect(0f, 0f, WarmSize.toFloat(), WarmSize.toFloat(), shadowPaint)
            }
            val clamp = RenderEffect.createBlurEffect(WarmSample, WarmSample, Shader.TileMode.CLAMP)
            val decal = RenderEffect.createBlurEffect(WarmSample, WarmSample, Shader.TileMode.DECAL)
            mat?.let { warm(canvas, RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(it, "content"), clamp)) }
            prt?.let { warm(canvas, RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(it, "content"), decal)) }
            return true
        }
        if (warmBlurCursor >= WarmBlurRadii.size) return false
        val end = min(warmBlurCursor + WarmBatchSize, WarmBlurRadii.size)
        for (i in warmBlurCursor until end) {
            val radius = WarmBlurRadii[i]
            warm(canvas, RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
            warm(canvas, RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.DECAL))
        }
        warmBlurCursor = end
        return true
    }

    private fun warm(canvas: Canvas, effect: RenderEffect) {
        val node = RenderNode("ClassFlowGlassMenu.warm")
        node.setPosition(0, 0, WarmSize, WarmSize)
        node.setAlpha(WarmAlpha)
        node.setRenderEffect(effect)
        val recording = node.beginRecording(WarmSize, WarmSize)
        recording.drawRect(0f, 0f, WarmSize.toFloat(), WarmSize.toFloat(), warmPaint)
        node.endRecording()
        canvas.drawRenderNode(node)
        node.discardDisplayList()
    }

    fun prepare(state: GlassSurfaceState) {
        if (released) return
        val active = field.update(
            state.incoming,
            state.radiusX,
            state.radiusY,
            if (state.hasSource) state.source else null,
            state.sourceRadius,
            state.smoothing,
            state.lockedFieldStep,
        )
        texture.update(if (active) field else null)
        material?.let { bindField(it, state) }
        portal?.let { bindField(it, state) }
        shadow?.let { bindField(it, state) }
    }

    private fun bindField(shader: RuntimeShader, state: GlassSurfaceState) {
        val a = state.incoming
        shader.setFloatUniform("center", a.centerX(), a.centerY())
        shader.setFloatUniform("halfSize", a.width() / 2f, a.height() / 2f)
        shader.setFloatUniform("cornerRadii", state.radiusX, state.radiusY)
        val b = if (state.hasSource) state.source else a
        shader.setFloatUniform("secondaryEnabled", if (state.hasSource) 1f else 0f)
        shader.setFloatUniform("secondaryCenter", b.centerX(), b.centerY())
        shader.setFloatUniform("secondaryHalfSize", b.width() / 2f, b.height() / 2f)
        shader.setFloatUniform("secondaryRadii", state.sourceRadius, state.sourceRadius)
        shader.setFloatUniform("smoothing", state.smoothing)
        texture.bind(shader)
    }

    fun drawGlass(canvas: Canvas, backdrop: RenderNode, state: GlassSurfaceState, limits: Rect) {
        if (released) return
        val mat = material ?: return
        union.set(state.incoming)
        if (state.hasSource) union.union(state.source)
        val t = state.materialProgress.coerceIn(0f, 1f)
        val config = state.config
        val trigger = state.trigger
        val clearing = min(t * 6f, 1f)
        val base = trigger.blur + (MorphBlur - trigger.blur) * clearing
        val blurRadius = max(base + (config.blur - base) * t * t * t, 0.01f) * density

        val shadowRadius = (4f + 20f * t) * density
        val shadowGuard = shadowRadius * 2f + 9f * density + state.smoothing
        shadowRect.set(union.left - shadowGuard, union.top - shadowGuard, union.right + shadowGuard, union.bottom + shadowGuard)
        shadow?.let {
            it.setFloatUniform("shadowParams", shadowRadius, 0.04f + 0.56f * t, 8f * density, 0.3f)
            it.setFloatUniform("surfaceOpacity", state.surfaceOpacity)
            canvas.drawRect(shadowRect, shadowPaint)
        }

        val guard = max(2f * density, max(config.blur, trigger.blur) * density * BlurReach) + 2f
        windowLimits.set(limits)
        clampedRect(nodeRect, state.captureBounds, guard, limits)
        if (nodeRect.isEmpty) return
        val width = nodeRect.width()
        val height = nodeRect.height()

        val control = if (state.dark) GlassRecipe.ControlDark else GlassRecipe.ControlLight
        val menu = if (state.dark) GlassRecipe.MenuDark else GlassRecipe.MenuLight
        fun mix(a: Float, b: Float) = a + (b - a) * t
        mat.setFloatUniform("nodeOrigin", nodeRect.left.toFloat(), nodeRect.top.toFloat())
        mat.setFloatUniform("sampleExtent", width.toFloat(), height.toFloat())
        mat.setFloatUniform("density", density)
        val saturation = mix(control.saturation * trigger.saturation, menu.saturation * config.saturation)
        mat.setFloatUniform(
            "face",
            saturation,
            mix(control.black, menu.black),
            mix(control.white, menu.white),
            mix(control.rollOff, menu.rollOff),
        )
        mat.setFloatUniform("faceFill", 1f, 1f, 1f, mix(control.fillAlpha, menu.fillAlpha))
        val tintProgress = min(t * 3f, 1f)
        val menuTint = config.tintColor
        val triggerTint = trigger.tintColor
        fun channel(menuValue: Float?, triggerValue: Float?): Float {
            val from = triggerValue ?: menuValue ?: menu.tint
            val to = menuValue ?: menu.tint
            return from + (to - from) * tintProgress
        }
        val triggerAlpha = trigger.tintOpacity ?: control.tintAlpha
        val menuAlpha = config.tintOpacity ?: menu.tintAlpha
        mat.setFloatUniform(
            "tint",
            channel(menuTint?.red(), triggerTint?.red()),
            channel(menuTint?.green(), triggerTint?.green()),
            channel(menuTint?.blue(), triggerTint?.blue()),
            triggerAlpha + (menuAlpha - triggerAlpha) * tintProgress,
        )
        val refraction = mix(trigger.refraction, config.refraction)
        val extent = min(union.width(), union.height()) / density
        val innerHeight = min(extent * 0.25f, 20f) * density
        val innerAmount = min(extent * 0.5f, 60f) * density
        val outerHeight = max(16f, extent * 0.2f) * density
        val outerAmount = max(16f, extent * 0.25f) * density
        val lensHeight = max(state.lensHeight, innerHeight)
        mat.setFloatUniform("lensHeight", lensHeight)
        mat.setFloatUniform("lensAmount", min(state.lensAmount, -innerAmount) * refraction)
        mat.setFloatUniform("outerHeight", outerHeight)
        mat.setFloatUniform("outerAmount", -outerAmount * refraction)
        mat.setFloatUniform("keyThreshold", if (state.dark) 0.2588f else -0.2756f)
        mat.setFloatUniform("highlightAlpha", 1f)
        mat.setFloatUniform("rimAlpha", ((if (state.dark) RimAlphaDark else RimAlphaLight) * mix(trigger.rim, config.rim)).coerceIn(0f, 1f))
        mat.setFloatUniform("surfaceOpacity", state.surfaceOpacity)
        mat.setFloatUniform("press", state.pressX, state.pressY, state.pressRadius, state.poolGain)
        mat.setFloatUniform("pressLift", state.pressLift)
        mat.setFloatUniform("rimLift", state.rimLift)

        val blur = RenderEffect.createBlurEffect(blurRadius, blurRadius, Shader.TileMode.CLAMP)
        glassNode.setRenderEffect(
            RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(mat, "content"), blur),
        )
        glassNode.setPosition(nodeRect)
        val recording = glassNode.beginRecording(width, height)
        recording.translate(-nodeRect.left.toFloat(), -nodeRect.top.toFloat())
        recording.drawRenderNode(backdrop)
        glassNode.endRecording()
        canvas.drawRenderNode(glassNode)
    }

    fun drawForeground(
        canvas: Canvas,
        state: GlassSurfaceState,
        warp: Boolean,
        portalBlur: Float,
        record: (RecordingCanvas) -> Unit,
    ) {
        if (released) return
        clampedRect(foregroundRect, state.captureBounds, PortalReach * density + 2f, windowLimits)
        if (foregroundRect.isEmpty) return
        foregroundNode.setPosition(foregroundRect)
        val prt = portal
        if (warp && prt != null) {
            prt.setFloatUniform("nodeOrigin", foregroundRect.left.toFloat(), foregroundRect.top.toFloat())
            val portalFade = state.surfaceOpacity.coerceIn(0f, 1f)
            val portalHeight = min(state.lensHeight, 24f * density)
            val portalAmount = (state.lensAmount * 0.28f * state.config.refraction * portalFade)
                .coerceIn(-14f * density, 14f * density)
            prt.setFloatUniform("height", portalHeight)
            prt.setFloatUniform("amount", portalAmount)
            val bend = RenderEffect.createRuntimeShaderEffect(prt, "content")
            foregroundNode.setRenderEffect(
                if (portalBlur > 0.01f) {
                    RenderEffect.createChainEffect(bend, RenderEffect.createBlurEffect(portalBlur, portalBlur, Shader.TileMode.DECAL))
                } else {
                    bend
                },
            )
        } else {
            foregroundNode.setRenderEffect(null)
        }
        val recording = foregroundNode.beginRecording(foregroundRect.width(), foregroundRect.height())
        recording.translate(-foregroundRect.left.toFloat(), -foregroundRect.top.toFloat())
        record(recording)
        foregroundNode.endRecording()
        canvas.drawRenderNode(foregroundNode)
    }

    fun drawHighlightPlate(
        canvas: Canvas,
        plate: RectF,
        alpha: Float,
        lightX: Float,
        dark: Boolean,
        strength: Float,
        shine: Float,
    ) {
        if (released || alpha <= 0.001f || plate.isEmpty) return
        val base = if (dark) PlateDark else PlateLight
        val edge = (base * alpha * strength).coerceIn(0f, 1f)
        val center = ((base + (if (dark) PlateShine else 0f) * shine) * alpha * strength).coerceIn(0f, 1f)
        val tone = if (dark) 235 else 60
        fun shade(opacity: Float) = Color.argb((opacity * 255f).toInt(), tone, tone, if (dark) 245 else 67)
        val radius = plate.height() / 2f
        val gradX = lightX.coerceIn(plate.left, plate.right)
        val gradY = plate.centerY()
        val gradRadius = (plate.width() * 0.62f).coerceAtLeast(1f)
        val centerColor = shade(center)
        val edgeColor = shade(edge)
        val gradient = if (
            cachedPlateGradient != null &&
            cachedPlateLightX == gradX &&
            cachedPlateCenterY == gradY &&
            cachedPlateRadius == gradRadius &&
            cachedPlateCenterColor == centerColor &&
            cachedPlateEdgeColor == edgeColor
        ) {
            cachedPlateGradient
        } else {
            RadialGradient(gradX, gradY, gradRadius, centerColor, edgeColor, Shader.TileMode.CLAMP).also {
                cachedPlateGradient = it
                cachedPlateLightX = gradX
                cachedPlateCenterY = gradY
                cachedPlateRadius = gradRadius
                cachedPlateCenterColor = centerColor
                cachedPlateEdgeColor = edgeColor
            }
        }
        platePaint.color = Color.BLACK
        platePaint.shader = gradient
        canvas.drawRoundRect(plate, radius, radius, platePaint)
        platePaint.shader = null
    }

    private fun clampedRect(out: Rect, bounds: RectF, guard: Float, limits: Rect) {
        out.set(
            max(floor(bounds.left - guard).toInt(), limits.left),
            max(floor(bounds.top - guard).toInt(), limits.top),
            min(ceil(bounds.right + guard).toInt(), limits.right),
            min(ceil(bounds.bottom + guard).toInt(), limits.bottom),
        )
    }

    fun release() {
        if (released) return
        released = true
        glassNode.discardDisplayList()
        foregroundNode.discardDisplayList()
        cachedPlateGradient = null
        texture.release()
    }

    private companion object {
        const val TAG = "GlassRenderer"
        val fieldWarmScheduled = AtomicBoolean(false)
        val warmExecutor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "ClassFlowGlassMenu.warm").apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY
            }
        }
        const val WarmBatchSize = 2
        const val MorphBlur = 1.2f
        const val BlurReach = 2f
        const val PortalReach = 28f
        const val WarmRounds = 40
        const val WarmSize = 32
        const val WarmAlpha = 0.004f
        const val WarmSample = 4f
        val WarmBlurRadii = floatArrayOf(
            1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f, 10f, 11f, 12f, 13f, 14f, 15f, 16f,
            20f, 24f, 28f, 32f, 36f, 40f, 48f, 56f, 64f,
        )
        const val RimAlphaDark = 1f
        const val RimAlphaLight = 0.55f
        const val PlateDark = 0.155f
        const val PlateShine = 0.03f
        const val PlateLight = 0.09f
    }
}
