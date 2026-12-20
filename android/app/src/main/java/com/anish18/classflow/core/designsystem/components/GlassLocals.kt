package com.anish18.classflow.core.designsystem.components

import androidx.compose.runtime.compositionLocalOf
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.Backdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.emptyBackdrop

val LocalBackdrop = compositionLocalOf<Backdrop> { emptyBackdrop() }
val LocalLiquidGlassBackdrop = compositionLocalOf<LiquidGlassBackdrop?> { null }
