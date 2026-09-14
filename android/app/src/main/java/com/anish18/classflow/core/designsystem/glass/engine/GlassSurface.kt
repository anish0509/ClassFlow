package com.anish18.classflow.core.designsystem.glass.engine

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.layout.layout
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.LayerBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.effects.merge
import com.anish18.classflow.core.designsystem.glass.engine.effects.mergeTint
import com.anish18.classflow.core.designsystem.glass.engine.group.LocalGroupDefaults
import com.anish18.classflow.core.designsystem.glass.engine.highlight.Highlight
import com.anish18.classflow.core.designsystem.glass.engine.highlight.HighlightElement
import com.anish18.classflow.core.designsystem.glass.engine.interaction.InteractiveHighlight
import com.anish18.classflow.core.designsystem.glass.engine.interaction.rememberInteractiveHighlight
import com.anish18.classflow.core.designsystem.glass.engine.internal.GlassNodeState
import com.anish18.classflow.core.designsystem.glass.engine.internal.ShapeProvider
import com.anish18.classflow.core.designsystem.glass.engine.material.GlassMaterial
import com.anish18.classflow.core.designsystem.glass.engine.material.LocalGlassMaterial
import com.anish18.classflow.core.designsystem.glass.engine.material.material
import com.anish18.classflow.core.designsystem.glass.engine.shadow.InnerShadow
import com.anish18.classflow.core.designsystem.glass.engine.shadow.InnerShadowElement
import com.anish18.classflow.core.designsystem.glass.engine.shadow.Shadow
import com.anish18.classflow.core.designsystem.glass.engine.shadow.ShadowElement
import kotlin.math.roundToInt

private val DefaultHighlight: () -> Highlight? = { Highlight.Default }
private val DefaultShadow: () -> Shadow? = { Shadow.Default }
private val DefaultOnDrawBackdrop: DrawScope.(DrawScope.() -> Unit) -> Unit = { it() }

@Composable
public fun Modifier.glassSurface(
    shape: Shape,
    material: GlassMaterial = LocalGlassMaterial.current,
    backdrop: Backdrop? = null,
    tint: Color = Color.Unspecified,
    gradientBlur: Boolean = false,
    highlight: Highlight? = Highlight.Default,
    shadow: Shadow? = Shadow.Default,
    innerShadow: InnerShadow? = null,
    interaction: InteractiveHighlight? = null,
    dragging: Boolean = interaction != null,
    stretching: Boolean = false,
    interactiveHighlight: Boolean = interaction != null,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    onDrawSurface: (DrawScope.() -> Unit)? = null
): Modifier {
    // Typed explicitly: Shape is a single-abstract-method interface, so an untyped lambda would be
    // SAM-convertible to it and the overloads would be ambiguous.
    val shapeProvider: () -> Shape = remember(shape) { { shape } }
    return glassSurface(
        shape = shapeProvider,
        material = material,
        backdrop = backdrop,
        tint = tint,
        gradientBlur = gradientBlur,
        highlight = highlight,
        shadow = shadow,
        innerShadow = innerShadow,
        interaction = interaction,
        dragging = dragging,
        stretching = stretching,
        interactiveHighlight = interactiveHighlight,
        layerBlock = layerBlock,
        onDrawSurface = onDrawSurface
    )
}

@Composable
public fun Modifier.liquidGlassSurface(
    shape: Shape,
    material: GlassMaterial = LocalGlassMaterial.current,
    backdrop: Backdrop? = null,
    tint: Color = Color.Unspecified,
    gradientBlur: Boolean = false,
    highlight: Highlight? = Highlight.Default,
    shadow: Shadow? = Shadow.Default,
    innerShadow: InnerShadow? = null,
    interaction: InteractiveHighlight? = null,
    dragging: Boolean = interaction != null,
    stretching: Boolean = false,
    interactiveHighlight: Boolean = interaction != null,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    onDrawSurface: (DrawScope.() -> Unit)? = null
): Modifier = glassSurface(
    shape = shape,
    material = material,
    backdrop = backdrop,
    tint = tint,
    gradientBlur = gradientBlur,
    highlight = highlight,
    shadow = shadow,
    innerShadow = innerShadow,
    interaction = interaction,
    dragging = dragging,
    stretching = stretching,
    interactiveHighlight = interactiveHighlight,
    layerBlock = layerBlock,
    onDrawSurface = onDrawSurface
)

@Composable
public fun Modifier.glassSurface(
    shape: () -> Shape,
    material: GlassMaterial = LocalGlassMaterial.current,
    backdrop: Backdrop? = null,
    tint: Color = Color.Unspecified,
    gradientBlur: Boolean = false,
    highlight: Highlight? = Highlight.Default,
    shadow: Shadow? = Shadow.Default,
    innerShadow: InnerShadow? = null,
    interaction: InteractiveHighlight? = null,
    dragging: Boolean = interaction != null,
    stretching: Boolean = false,
    interactiveHighlight: Boolean = interaction != null,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    onDrawSurface: (DrawScope.() -> Unit)? = null
): Modifier {
    val group = LocalGroupDefaults.current

    // A member of a merged surface hands its rim and shadow to the group, which draws one of each
    // for the combined outline. Drawing them here as well would trace the very seam that merging
    // exists to dissolve.
    val isMember = group != null && group.mergeAmount > 0f

    val effects: BackdropEffectScope.() -> Unit = remember(group, material, tint, gradientBlur) {
        if (group != null) {
            val groupEffects = group.effects
            val mergeAmount = group.mergeAmount
            // A member's *material* is the group's — every pane of one surface is the same glass.
            // Its **colour** is not: it is handed to the merge pass, which blends the members'
            // tints with the very same weights it blends their distance fields with, so two
            // differently coloured panes mix through the bridge instead of meeting at a seam.
            // An explicit `tint` wins over the material's, exactly as it does outside a group.
            val memberTint = if (tint.isSpecified) tint else material.tint
            val block: BackdropEffectScope.() -> Unit = {
                groupEffects()
                if (mergeAmount > 0f) merge(mergeAmount)
                mergeTint(memberTint)
            }
            block
        } else {
            var resolved = material
            if (tint.isSpecified) resolved = resolved.copy(tint = tint)
            if (gradientBlur) resolved = resolved.copy(gradientBlur = true)
            val block: BackdropEffectScope.() -> Unit = { material(resolved) }
            block
        }
    }

    // Hoisted out of the conditionals below so joining or leaving a group does not change how many
    // remember slots this call occupies.
    val highlightProvider: (() -> Highlight?)? = remember(highlight) { highlight?.let { { it } } }
    val shadowProvider: (() -> Shadow?)? = remember(shadow) { shadow?.let { { it } } }
    val innerShadowProvider: (() -> InnerShadow?)? =
        remember(innerShadow) { innerShadow?.let { { it } } }

    // Resolved here rather than in the effects overload, because a merged member needs the object
    // to drive its own layout-based drag.
    val touch: InteractiveHighlight? = interaction
        ?: if (dragging || interactiveHighlight) rememberInteractiveHighlight() else null

    // Stretching rides on dragging: an element that does not follow the finger has nothing to
    // stretch towards, so the two switches are an AND rather than two independent ones.
    val stretches = dragging && stretching

    val memberDrag = if (isMember && dragging && touch != null) {
        // The effects overload is told dragging = false below, so it will not claim the gesture.
        touch.consumesDrag = true
        // Translation goes through layout so the group hears about it; the swell is a plain layer
        // scale, because the group applies the very same factors to its distance field and the two
        // therefore agree without layout having to run at all.
        Modifier
            .memberDragOffset(touch)
            .graphicsLayer {
                if (stretches && size.width > 0f && size.height > 0f) {
                    val scale = touch.dragScale(size, this)
                    scaleX = scale.x
                    scaleY = scale.y
                }
            }
    } else {
        Modifier
    }

    val modifier = this
        .then(memberDrag)
        .glassSurface(
            shape = shape,
            effects = effects,
            backdrop = backdrop,
            highlight = if (isMember) null else highlightProvider,
            shadow = if (isMember) null else shadowProvider,
            innerShadow = innerShadowProvider,
            layerBlock = layerBlock,
            onDrawSurface = onDrawSurface,
            interaction = touch,
            // A member's drag is done above, in layout. Doing it here as well would move the
            // element twice.
            dragging = dragging && !isMember,
            stretching = stretches,
            // Drawn by the element itself even inside a group, so it stays clipped to that
            // element's own outline instead of running across the merged body onto its neighbours.
            interactiveHighlight = interactiveHighlight
        )

    // The nested call resolved the flag against the `dragging` *it* was handed, which is false for
    // a member — a member's drag runs through layout up above instead. The group reads this flag to
    // decide whether to swell the member's box, so it has to carry what this call site asked for,
    // not what the inner one was told. Identical value for a non-member.
    if (touch != null) {
        touch.stretches = stretches
    }

    return modifier
}

@Composable
public fun Modifier.glassSurface(
    shape: () -> Shape,
    effects: BackdropEffectScope.() -> Unit,
    backdrop: Backdrop? = null,
    highlight: (() -> Highlight?)? = DefaultHighlight,
    shadow: (() -> Shadow?)? = DefaultShadow,
    innerShadow: (() -> InnerShadow?)? = null,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    exportedBackdrop: LayerBackdrop? = null,
    onDrawBehind: (DrawScope.() -> Unit)? = null,
    onDrawBackdrop: DrawScope.(drawBackdrop: DrawScope.() -> Unit) -> Unit = DefaultOnDrawBackdrop,
    onDrawSurface: (DrawScope.() -> Unit)? = null,
    onDrawFront: (DrawScope.() -> Unit)? = null,
    interaction: InteractiveHighlight? = null,
    dragging: Boolean = interaction != null,
    stretching: Boolean = false,
    interactiveHighlight: Boolean = interaction != null
): Modifier {
    val group = LocalGroupDefaults.current
    val inherited = LocalBackdrop.current
    val resolvedBackdrop = backdrop ?: group?.backdrop ?: inherited ?: noBackdrop()

    // Creating the state here is what lets a call site opt in with a single boolean instead of
    // hoisting an object it has no other use for.
    val touch: InteractiveHighlight? = interaction
        ?: if (dragging || interactiveHighlight) rememberInteractiveHighlight() else null

    if (touch != null) {
        // Claim movement only when the element actually follows the finger, so a glow-only element
        // inside a list still lets the list scroll.
        touch.consumesDrag = dragging
        touch.stretches = dragging && stretching
    }

    val shapeProvider = ShapeProvider(shape)
    val nodeState = GlassNodeState()
    val effectiveLayerBlock: (GraphicsLayerScope.() -> Unit)? =
        if (touch != null && dragging) {
            {
                with(touch) { applyDragTransform() }
                layerBlock?.invoke(this)
            }
        } else {
            layerBlock
        }
    return this
        .then(if (effectiveLayerBlock != null) Modifier.graphicsLayer(effectiveLayerBlock) else Modifier)
        .then(
            if (innerShadow != null) {
                InnerShadowElement(shapeProvider, innerShadow, nodeState)
            } else {
                Modifier
            }
        )
        .then(if (shadow != null) ShadowElement(shapeProvider, shadow, nodeState) else Modifier)
        .then(
            if (highlight != null) HighlightElement(shapeProvider, highlight, nodeState) else Modifier
        )
        .then(
            GlassSurfaceElement(
                backdrop = resolvedBackdrop,
                shapeProvider = shapeProvider,
                effects = effects,
                nodeState = nodeState,
                layerBlock = effectiveLayerBlock,
                exportedBackdrop = exportedBackdrop,
                onDrawBehind = onDrawBehind,
                onDrawBackdrop = onDrawBackdrop,
                onDrawSurface = onDrawSurface,
                onDrawFront = onDrawFront,
                interaction = touch
            )
        )
        // After the backdrop node, so the glow lands on the glass and inside its clip.
        .then(
            if (touch != null && interactiveHighlight) touch.modifier else Modifier
        )
        // Input is attached whenever there is an interaction at all: a merged member drives its
        // drag from layout and its glow from the group, so both flags are off here yet it still
        // needs the gesture.
        .then(touch?.gestureModifier ?: Modifier)
}

@Composable
public fun Modifier.glassSurface(
    shape: Shape,
    effects: BackdropEffectScope.() -> Unit,
    backdrop: Backdrop? = null,
    highlight: (() -> Highlight?)? = DefaultHighlight,
    shadow: (() -> Shadow?)? = DefaultShadow,
    innerShadow: (() -> InnerShadow?)? = null,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    exportedBackdrop: LayerBackdrop? = null,
    onDrawBehind: (DrawScope.() -> Unit)? = null,
    onDrawBackdrop: DrawScope.(drawBackdrop: DrawScope.() -> Unit) -> Unit = DefaultOnDrawBackdrop,
    onDrawSurface: (DrawScope.() -> Unit)? = null,
    onDrawFront: (DrawScope.() -> Unit)? = null,
    interaction: InteractiveHighlight? = null,
    dragging: Boolean = interaction != null,
    stretching: Boolean = false,
    interactiveHighlight: Boolean = interaction != null
): Modifier {
    val shapeProvider: () -> Shape = remember(shape) { { shape } }
    return glassSurface(
        shape = shapeProvider,
        effects = effects,
        backdrop = backdrop,
        highlight = highlight,
        shadow = shadow,
        innerShadow = innerShadow,
        layerBlock = layerBlock,
        exportedBackdrop = exportedBackdrop,
        onDrawBehind = onDrawBehind,
        onDrawBackdrop = onDrawBackdrop,
        onDrawSurface = onDrawSurface,
        onDrawFront = onDrawFront,
        interaction = interaction,
        dragging = dragging,
        stretching = stretching,
        interactiveHighlight = interactiveHighlight
    )
}

/**
 * Applies the drag as a *layout* offset instead of a layer transform.
 *
 * This is the whole reason merged members can be dragged at all. A graphics-layer transform does
 * not re-run placement, so `onGloballyPositioned` never fires and the group keeps rebuilding its
 * merged surface from stale bounds — the content slides while the glass stays put. Reading the
 * drag state inside the placement lambda invalidates *placement*, so the group is told about every
 * frame of the movement and the surface stays locked to the element.
 */
private fun Modifier.memberDragOffset(interaction: InteractiveHighlight): Modifier =
    this.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            val translation = interaction.dragTranslation(
                Size(placeable.width.toFloat(), placeable.height.toFloat())
            )
            placeable.place(translation.x.roundToInt(), translation.y.roundToInt())
        }
    }

private fun noBackdrop(): Nothing =
    error(
        "glassSurface() has no backdrop. Pass one explicitly, or wrap the subtree in " +
            "ProvideBackdrop { } or LiquidGlassGroup { }."
    )
