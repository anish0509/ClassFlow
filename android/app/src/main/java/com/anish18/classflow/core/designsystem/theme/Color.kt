package com.anish18.classflow.core.designsystem.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

object ThemeState {
    var isDark by mutableStateOf(false)
    private var openDialogCount by mutableIntStateOf(0)
    var isDialogOpen by mutableStateOf(false)
    private val sheetProgressByToken = mutableStateMapOf<Any, Pair<Int, Float>>()

    fun registerDialog() {
        openDialogCount++
        isDialogOpen = true
    }

    fun unregisterDialog() {
        if (openDialogCount > 0) openDialogCount--
        isDialogOpen = openDialogCount > 0
    }

    fun updateSheetProgress(token: Any, depth: Int, progress: Float) {
        val clamped = progress.coerceIn(0f, 1f)
        if (clamped <= 0.001f) {
            if (sheetProgressByToken.containsKey(token)) {
                sheetProgressByToken.remove(token)
            }
        } else {
            val existing = sheetProgressByToken[token]
            if (existing == null || existing.first != depth || kotlin.math.abs(existing.second - clamped) > 0.0005f) {
                sheetProgressByToken[token] = depth to clamped
            }
        }
    }

    fun recessProgressAbove(depth: Int): Float {
        var maxProgress = 0f
        for (entry in sheetProgressByToken.values) {
            if (entry.first == depth + 1 && entry.second > maxProgress) {
                maxProgress = entry.second
            }
        }
        return maxProgress
    }

    fun resetDialogs() {
        openDialogCount = 0
        isDialogOpen = false
        sheetProgressByToken.clear()
    }

    var wallpaperType by mutableStateOf("default") // "default", "solid", "gradient", "custom_image"
    var wallpaperColorHex by mutableStateOf("#000000")
    var wallpaperGradientId by mutableStateOf("aurora")
    var wallpaperImageUri by mutableStateOf<String?>(null)
    var wallpaperDimLevel by mutableFloatStateOf(0.35f)
}

val DarkBackground: Color
    get() = if (ThemeState.isDark) Color(0xFF000000) else Color(0xFFF2F2F7)

val CardBackground: Color
    get() = if (ThemeState.isDark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)

val FrostedGlass: Color
    get() = if (ThemeState.isDark) Color(0x33FFFFFF) else Color(0x99FFFFFF)

val FrostedGlassBorder: Color
    get() = if (ThemeState.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.12f)

val GroupedBackground: Color
    get() = if (ThemeState.isDark) Color(0xFF000000) else Color(0xFFF2F2F7)

val PillBackground: Color
    get() = if (ThemeState.isDark) Color(0x15FFFFFF) else Color(0x0A000000)

val PillBorder: Color
    get() = if (ThemeState.isDark) Color(0x26FFFFFF) else Color(0x0F000000)

// Vibrant iOS System Accent Palette
val NeonGreen: Color
    get() = if (ThemeState.isDark) Color(0xFF30D158) else Color(0xFF34C759)

val NeonBlue: Color
    get() = if (ThemeState.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)

val NeonPurple: Color
    get() = if (ThemeState.isDark) Color(0xFFBF5AF2) else Color(0xFFAF52DE)

val NeonPink: Color
    get() = if (ThemeState.isDark) Color(0xFFFF375F) else Color(0xFFFF2D55)

val NeonOrange: Color
    get() = if (ThemeState.isDark) Color(0xFFFF9F0A) else Color(0xFFFF9500)

val NeonYellow: Color
    get() = if (ThemeState.isDark) Color(0xFFFFD60A) else Color(0xFFFFCC00)

val NeonRed: Color
    get() = if (ThemeState.isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)

// Primary Apple Blue Signature Accent
val WaterBlue: Color
    get() = if (ThemeState.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)

val WaterDim: Color
    get() = if (ThemeState.isDark) Color(0xFF409CFF) else Color(0xFF0062CC)

val WaterBright: Color
    get() = if (ThemeState.isDark) Color(0xFFE6F9FD) else Color(0xFFE5F1FF)

val WarnSalmon: Color
    get() = if (ThemeState.isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)

// iOS Label Hierarchy Colors
val TextPrimary: Color
    get() = if (ThemeState.isDark) Color(0xFFFFFFFF) else Color(0xFF000000)

val TextSecondary: Color
    get() = if (ThemeState.isDark) Color(0x99FFFFFF) else Color(0x99000000)

val TextMuted: Color
    get() = if (ThemeState.isDark) Color(0xFF98989D) else Color(0xFF636366)
