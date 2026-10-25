package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.designsystem.theme.TextMuted
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import com.anish18.classflow.core.designsystem.theme.WaterBlue

/**
 * AppTextField — Capsule-shaped Liquid Glass Input Field.
 *
 * - Height: 50dp for single-line inputs
 * - Shape: Capsule (fully rounded pill)
 * - Dynamic theme text on translucent glass background
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
    shape: Shape = RoundedCornerShape(50.dp),
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    readOnly: Boolean = false,
    enabled: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    focusedBorderColor: Color = WaterBlue,
    fontSize: androidx.compose.ui.unit.TextUnit = 13.5.sp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isDark = ThemeState.isDark

    val primaryTextColor = TextPrimary
    val secondaryTextColor = TextSecondary
    val mutedTextColor = TextMuted

    val focusedBorder = if (isDark) Color.White.copy(alpha = 0.60f) else Color.Black.copy(alpha = 0.35f)
    val unfocusedBorder = if (isDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.12f)
    val focusedContainer = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.05f)
    val unfocusedContainer = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.03f)
    val disabledBorder = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
    val disabledContainer = if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.02f)

    val compactPlaceholder: (@Composable () -> Unit)? = placeholder?.let { ph ->
        {
            CompositionLocalProvider(LocalTextStyle provides TextStyle(fontSize = 12.5.sp, color = secondaryTextColor.copy(alpha = 0.70f), fontWeight = FontWeight.Normal)) {
                ph()
            }
        }
    }

    val finalHeight = if (singleLine) 40.dp else androidx.compose.ui.unit.Dp.Unspecified
    val verticalPadding = if (singleLine) 0.dp else 10.dp

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = if (singleLine) modifier.height(finalHeight) else modifier,
        textStyle = TextStyle(
            fontSize = fontSize,
            fontWeight = FontWeight.Medium,
            color = if (enabled) primaryTextColor else mutedTextColor
        ),
        keyboardOptions = keyboardOptions,
        readOnly = readOnly,
        enabled = enabled,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(primaryTextColor),
        decorationBox = @Composable { innerTextField ->
            OutlinedTextFieldDefaults.DecorationBox(
                value = value,
                innerTextField = innerTextField,
                enabled = enabled,
                singleLine = singleLine,
                visualTransformation = VisualTransformation.None,
                interactionSource = interactionSource,
                placeholder = compactPlaceholder,
                leadingIcon = leadingIcon,
                trailingIcon = trailingIcon,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = primaryTextColor,
                    unfocusedTextColor = primaryTextColor,
                    focusedBorderColor = focusedBorder,
                    unfocusedBorderColor = unfocusedBorder,
                    focusedContainerColor = focusedContainer,
                    unfocusedContainerColor = unfocusedContainer,
                    disabledTextColor = mutedTextColor,
                    disabledBorderColor = disabledBorder,
                    disabledContainerColor = disabledContainer,
                ),
                contentPadding = PaddingValues(
                    horizontal = 14.dp,
                    vertical = verticalPadding
                ),
                container = {
                    OutlinedTextFieldDefaults.ContainerBox(
                        enabled = enabled,
                        isError = false,
                        interactionSource = interactionSource,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = focusedBorder,
                            unfocusedBorderColor = unfocusedBorder,
                            focusedContainerColor = focusedContainer,
                            unfocusedContainerColor = unfocusedContainer,
                        ),
                        shape = shape
                    )
                }
            )
        }
    )
}

