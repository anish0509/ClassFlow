package com.anish18.classflow.core.designsystem.glass.agsl.internal

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import com.anish18.classflow.core.designsystem.glass.shared.clipGlassOutline

internal fun Canvas.clipOutline(outline: Outline, path: Path?) =
    clipGlassOutline(outline, path)
