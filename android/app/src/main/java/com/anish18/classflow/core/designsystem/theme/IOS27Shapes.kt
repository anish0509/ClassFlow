package com.anish18.classflow.core.designsystem.theme

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anish18.classflow.core.designsystem.glass.shapes.Capsule
import com.anish18.classflow.core.designsystem.glass.shapes.RoundedRectangle

/**
 * Apple iOS/iPadOS 27 Continuous Squircle Shapes.
 *
 * Utilizes continuous curvature corner models matching Apple's iOS geometry:
 * - Capsule (Pills, badges, primary action triggers)
 * - Large (28dp for sheets, modals, hero cards)
 * - Medium (20dp for grouped cards, menus, dialogs)
 * - Small (14dp for buttons, fields, controls)
 * - Extra Small (8dp for chips, tags, thumbs)
 */
@Immutable
data class IOS27Shapes(
    val capsule: Shape = Capsule(),
    val large: Shape = RoundedRectangle(28.dp),
    val medium: Shape = RoundedRectangle(20.dp),
    val small: Shape = RoundedRectangle(14.dp),
    val extraSmall: Shape = RoundedRectangle(8.dp),

    // Semantic Component Shapes
    val button: Shape = RoundedRectangle(14.dp),
    val buttonCompact: Shape = RoundedRectangle(10.dp),
    val card: Shape = RoundedRectangle(20.dp),
    val segmentedControl: Shape = RoundedRectangle(10.dp),
    val segmentedThumb: Shape = RoundedRectangle(8.dp),
    val sheet: Shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    val dialog: Shape = RoundedRectangle(24.dp),
    val menu: Shape = RoundedRectangle(18.dp)
) {
    companion object {
        fun continuous(radius: Dp): Shape = RoundedRectangle(radius)
    }
}

val defaultIOS27Shapes = IOS27Shapes()
val LocalIOS27Shapes = staticCompositionLocalOf { defaultIOS27Shapes }
