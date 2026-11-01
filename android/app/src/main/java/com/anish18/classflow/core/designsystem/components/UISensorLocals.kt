package com.anish18.classflow.core.designsystem.components

import androidx.compose.runtime.compositionLocalOf
import com.anish18.classflow.core.designsystem.glass.backdrop.interaction.UISensor

/**
 * Global CompositionLocal providing the physical accelerometer-driven UISensor.
 * Tracks device tilt (gravity angle & vector) to power dynamic accelerometer border lighting.
 */
val LocalUISensor = compositionLocalOf<UISensor?> { null }
