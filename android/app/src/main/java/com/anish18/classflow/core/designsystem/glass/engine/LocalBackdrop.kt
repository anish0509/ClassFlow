package com.anish18.classflow.core.designsystem.glass.engine

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf

public val LocalBackdrop: ProvidableCompositionLocal<Backdrop?> = compositionLocalOf { null }

@Composable
public fun ProvideBackdrop(backdrop: Backdrop, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalBackdrop provides backdrop, content = content)
}
