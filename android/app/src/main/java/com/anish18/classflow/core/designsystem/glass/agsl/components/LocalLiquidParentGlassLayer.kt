package com.anish18.classflow.core.designsystem.glass.agsl.components

import androidx.compose.runtime.staticCompositionLocalOf
import com.anish18.classflow.core.designsystem.glass.agsl.sources.LiquidGlassLayer

/**
 * Glass layer exported by an ancestor surface (via [com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass]
 * `nestedGlassSource`).
 *
 * Nested controls inside a glass container sample this instead of
 * a screen-level backdrop so their thumbs refract the parent glass panel they sit on.
 */
val LocalParentGlassLayer = staticCompositionLocalOf<LiquidGlassLayer?> { null }
