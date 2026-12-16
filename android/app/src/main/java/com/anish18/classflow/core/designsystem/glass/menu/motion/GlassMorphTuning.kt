package com.anish18.classflow.core.designsystem.glass.menu.motion

import com.anish18.classflow.core.designsystem.glass.menu.render.GlassAbsorbConfig
import com.anish18.classflow.core.designsystem.glass.menu.render.GlassShrinkConfig
import kotlin.math.max

internal class GlassMorphTuning(shrink: GlassShrinkConfig? = null, absorb: GlassAbsorbConfig? = null) {
    private val shrinkDuration = max(shrink?.duration ?: DefaultShrinkDuration, MinimumDuration)
    private val shrinkDamping = shrink?.damping?.coerceIn(MinimumDamping, 1f)

    val shrinkScale = (shrink?.scale ?: DefaultShrinkScale).coerceIn(0.05f, 1f)
    val collapse = GlassSpringSpec(shrinkDamping ?: 1f, shrinkDuration)
    val eject = GlassSpringSpec(shrinkDamping ?: DefaultEjectDamping, shrinkDuration * EjectRatio)
    val absorb = GlassSpringSpec(
        absorb?.damping?.coerceIn(MinimumDamping, 1f) ?: DefaultAbsorbDamping,
        max(absorb?.duration ?: DefaultAbsorbDuration, MinimumDuration),
    )
    val neckHold = max(shrinkDuration / DefaultShrinkDuration, 1f)

    private companion object {
        const val DefaultShrinkDuration = 0.21f
        const val DefaultShrinkScale = 0.25f
        const val DefaultEjectDamping = 0.75f
        const val DefaultAbsorbDuration = 0.35f
        const val DefaultAbsorbDamping = 0.8f
        const val EjectRatio = 0.32f / 0.21f
        const val MinimumDuration = 0.02f
        const val MinimumDamping = 0.1f
    }
}
