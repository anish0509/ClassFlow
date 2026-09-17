package com.anish18.classflow.core.designsystem.glass.engine.effects

import androidx.annotation.FloatRange
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.Dp
import com.anish18.classflow.core.designsystem.glass.engine.BackdropEffectScope
import com.anish18.classflow.core.designsystem.glass.engine.BaseBackdropEffectScope

public fun BackdropEffectScope.merge(
    @FloatRange(from = 0.0) amount: Float = 1f
) {
    if (amount <= 0f) return
    if (!size.isSpecified) return
    val shortSide = size.minDimension
    if (shortSide <= 0f || shortSide.isNaN()) return
    (this as BaseBackdropEffectScope).mergeRadius = amount * shortSide * 0.5f
}

public fun BackdropEffectScope.mergeTint(color: Color) {
    if (!color.isSpecified || color.alpha <= 0f) return
    (this as BaseBackdropEffectScope).mergeTintColor = color
}
