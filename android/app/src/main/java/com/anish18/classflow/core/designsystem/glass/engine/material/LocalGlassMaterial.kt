package com.anish18.classflow.core.designsystem.glass.engine.material

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import com.anish18.classflow.core.designsystem.glass.engine.BackdropEffectScope

public val LocalGlassMaterial: ProvidableCompositionLocal<GlassMaterial> =
    compositionLocalOf { GlassMaterial.Regular }

@Composable
public fun ProvideGlassMaterial(material: GlassMaterial, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalGlassMaterial provides material, content = content)
}

@Composable
public fun rememberGlassEffects(
    material: GlassMaterial = LocalGlassMaterial.current
): BackdropEffectScope.() -> Unit =
    remember(material) {
        val resolved = material
        { material(resolved) }
    }
