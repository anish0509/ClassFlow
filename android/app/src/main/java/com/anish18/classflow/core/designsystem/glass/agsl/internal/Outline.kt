package com.anish18.classflow.core.designsystem.glass.agsl.internal

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path

internal fun Canvas.clipOutline(outline: Outline, path: Path?) {
    when (outline) {
        is Outline.Rectangle -> clipRect(outline.rect)
        is Outline.Rounded -> {
            val targetPath = path ?: Path()
            targetPath.rewind()
            targetPath.addRoundRect(outline.roundRect)
            clipPath(targetPath)
        }

        is Outline.Generic -> clipPath(outline.path)
    }
}
