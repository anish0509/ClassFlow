package com.anish18.classflow.core.designsystem.components

import androidx.compose.runtime.compositionLocalOf
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.emptyBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import dev.chrisbanes.haze.HazeState

val LocalHazeState = compositionLocalOf { HazeState() }
val LocalScreenHazeState = compositionLocalOf { HazeState() }
val LocalBackdrop = compositionLocalOf<Backdrop> { emptyBackdrop() }
val LocalLiquidGlassBackdrop = compositionLocalOf<LiquidGlassBackdrop?> { null }
