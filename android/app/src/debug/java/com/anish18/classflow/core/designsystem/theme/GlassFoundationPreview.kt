package com.anish18.classflow.core.designsystem.theme

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * Preview showcase for the iOS 27 Foundation Design System.
 * Demonstrates: Colors, Typography, Shapes, Dimensions, and Tactile Spring Motion.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlassFoundationContent() {
    val colors = ClassFlowGlassTheme.colors
    val typo = ClassFlowGlassTheme.typography
    val dims = ClassFlowGlassTheme.dimensions
    val shapes = ClassFlowGlassTheme.shapes

    var interactivePressCount by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.systemGroupedBackground)
            .verticalScroll(rememberScrollState())
            .padding(dims.screenHorizontalPaddingPhone)
    ) {
        // Header
        Text(
            text = "iOS 27 Foundation",
            style = typo.largeTitleEmphasized,
            color = colors.label
        )
        Text(
            text = "Human Interface Guidelines • Liquid Spatial Design System",
            style = typo.subheadline,
            color = colors.secondaryLabel
        )

        Spacer(modifier = Modifier.height(dims.space24))

        // SECTION 1: TYPOGRAPHY HIERARCHY
        Text(
            text = "TYPOGRAPHY SCALE",
            style = typo.footnoteEmphasized,
            color = colors.secondaryLabel,
            modifier = Modifier.padding(bottom = dims.space8)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.card)
                .background(colors.secondarySystemGroupedBackground)
                .padding(dims.cardContentPadding),
            verticalArrangement = Arrangement.spacedBy(dims.space8)
        ) {
            Text(text = "Large Title 34sp Bold", style = typo.largeTitleEmphasized, color = colors.label)
            Text(text = "Title 1 28sp Bold", style = typo.title1Emphasized, color = colors.label)
            Text(text = "Title 2 22sp Bold", style = typo.title2Emphasized, color = colors.label)
            Text(text = "Title 3 20sp Semibold", style = typo.title3Emphasized, color = colors.label)
            Text(text = "Headline 17sp Semibold", style = typo.headline, color = colors.label)
            Text(text = "Body 17sp Regular & Emphasized", style = typo.body, color = colors.label)
            Text(text = "Callout 16sp Regular", style = typo.callout, color = colors.label)
            Text(text = "Subheadline 15sp Regular", style = typo.subheadline, color = colors.secondaryLabel)
            Text(text = "Footnote 13sp Regular", style = typo.footnote, color = colors.tertiaryLabel)
            Text(text = "Caption 1 12sp & Caption 2 11sp", style = typo.caption1, color = colors.quaternaryLabel)
        }

        Spacer(modifier = Modifier.height(dims.space24))

        // SECTION 2: SYSTEM ACCENT COLORS
        Text(
            text = "SYSTEM ACCENTS",
            style = typo.footnoteEmphasized,
            color = colors.secondaryLabel,
            modifier = Modifier.padding(bottom = dims.space8)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.card)
                .background(colors.secondarySystemGroupedBackground)
                .padding(dims.cardContentPadding)
        ) {
            val accents = listOf(
                "Blue" to colors.systemBlue,
                "Purple" to colors.systemPurple,
                "Pink" to colors.systemPink,
                "Red" to colors.systemRed,
                "Orange" to colors.systemOrange,
                "Yellow" to colors.systemYellow,
                "Green" to colors.systemGreen,
                "Mint" to colors.systemMint,
                "Teal" to colors.systemTeal,
                "Cyan" to colors.systemCyan,
                "Indigo" to colors.systemIndigo,
                "Brown" to colors.systemBrown
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(dims.space12),
                verticalArrangement = Arrangement.spacedBy(dims.space12)
            ) {
                accents.forEach { (name, color) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(dims.space6)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                        Text(
                            text = name,
                            style = typo.caption1Emphasized,
                            color = colors.label
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(dims.space24))

        // SECTION 3: SYSTEM GRAYS & LABELS
        Text(
            text = "SYSTEM GRAYS & LABELS",
            style = typo.footnoteEmphasized,
            color = colors.secondaryLabel,
            modifier = Modifier.padding(bottom = dims.space8)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.card)
                .background(colors.secondarySystemGroupedBackground)
                .padding(dims.cardContentPadding),
            verticalArrangement = Arrangement.spacedBy(dims.space8)
        ) {
            Text(text = "Primary Label (100%)", style = typo.bodyEmphasized, color = colors.label)
            Text(text = "Secondary Label (60%)", style = typo.body, color = colors.secondaryLabel)
            Text(text = "Tertiary Label (30%)", style = typo.body, color = colors.tertiaryLabel)
            Text(text = "Quaternary Label (18%)", style = typo.body, color = colors.quaternaryLabel)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.separator)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf(
                    colors.systemGray,
                    colors.systemGray2,
                    colors.systemGray3,
                    colors.systemGray4,
                    colors.systemGray5,
                    colors.systemGray6
                ).forEachIndexed { index, color ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(shapes.extraSmall)
                                .background(color)
                                .border(1.dp, colors.separator, shapes.extraSmall)
                        )
                        Text(
                            text = "G${index + 1}",
                            style = typo.caption2,
                            color = colors.secondaryLabel
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(dims.space24))

        // SECTION 4: TACTILE SPRING MOTION INTERACTION
        Text(
            text = "TACTILE SPRING MOTION (TOUCH TEST)",
            style = typo.footnoteEmphasized,
            color = colors.secondaryLabel,
            modifier = Modifier.padding(bottom = dims.space8)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.card)
                .background(colors.secondarySystemGroupedBackground)
                .padding(dims.cardContentPadding),
            verticalArrangement = Arrangement.spacedBy(dims.space12)
        ) {
            Text(
                text = "Tap cards below to test physical spring compression and release bounce:",
                style = typo.subheadline,
                color = colors.secondaryLabel
            )

            // Tactile Button Simulation
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dims.buttonHeightRegular)
                    .iosPressEffect(targetScale = GlassMotionSpecs.ButtonPressScale)
                    .clip(shapes.button)
                    .background(colors.systemBlue)
                    .clickable { interactivePressCount++ },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Spring Press Button (Tapped: $interactivePressCount)",
                    style = typo.headline,
                    color = Color.White
                )
            }

            // Tactile Glass-like Cell Simulation
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dims.controlHeight)
                    .iosPressEffect(targetScale = GlassMotionSpecs.CardPressScale)
                    .clip(shapes.small)
                    .background(colors.tertiarySystemFill)
                    .border(dims.glassBorderWidth, colors.separator, shapes.small)
                    .clickable { interactivePressCount++ }
                    .padding(horizontal = dims.space16),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tactile Spring Cell (0.98x compression)",
                        style = typo.body,
                        color = colors.label
                    )
                    Text(
                        text = "›",
                        style = typo.title2,
                        color = colors.tertiaryLabel
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(dims.space32))
    }
}

@Preview(name = "Light Mode - Phone", showBackground = true)
@Composable
fun GlassFoundationPreviewLight() {
    ClassFlowGlassTheme(isDark = false) {
        GlassFoundationContent()
    }
}

@Preview(name = "Dark Mode - Phone", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun GlassFoundationPreviewDark() {
    ClassFlowGlassTheme(isDark = true) {
        GlassFoundationContent()
    }
}

@Preview(name = "Tablet - iPad Layout", device = Devices.PIXEL_TABLET, showBackground = true)
@Composable
fun GlassFoundationPreviewTablet() {
    ClassFlowGlassTheme(isDark = false) {
        GlassFoundationContent()
    }
}

@Preview(name = "Reduced Motion Enabled", showBackground = true)
@Composable
fun GlassFoundationPreviewReducedMotion() {
    ClassFlowGlassTheme(isDark = false, reducedMotion = true) {
        GlassFoundationContent()
    }
}
