package com.anish18.classflow.core.designsystem.glass.engine.internal

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import com.anish18.classflow.core.designsystem.glass.shared.clipGlassOutline

/**
 * Clips [outline] into the canvas. [path] is a scratch path reused across frames and is only
 * required for [Outline.Rounded]; pass `null` otherwise.
 */
internal fun Canvas.clipOutline(outline: Outline, path: Path?) =
    clipGlassOutline(outline, path)
