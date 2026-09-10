package com.anish18.classflow.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Apple iOS/iPadOS 27 Semantic Color Palette.
 *
 * Provides exact native iOS dynamic color tokens across:
 * - System Accents (Blue, Green, Indigo, Orange, Pink, Purple, Red, Teal, Yellow, Mint, Cyan, Brown)
 * - System Grays (Gray 1 through 6)
 * - Hierarchy Labels (Label, Secondary, Tertiary, Quaternary)
 * - Backgrounds (System, Secondary, Tertiary)
 * - Grouped Backgrounds (System, Secondary, Tertiary)
 * - Control Fills (System, Secondary, Tertiary, Quaternary)
 * - Separators & Dividers (Standard and Opaque)
 * - Liquid Glass Surface Materials (Specular rims, borders, surface tints, soft shadows)
 */
@Immutable
data class IOS27ColorScheme(
    val isDark: Boolean,

    // Hierarchy Labels
    val label: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val quaternaryLabel: Color,

    // Backgrounds
    val systemBackground: Color,
    val secondarySystemBackground: Color,
    val tertiarySystemBackground: Color,

    // Grouped Backgrounds
    val systemGroupedBackground: Color,
    val secondarySystemGroupedBackground: Color,
    val tertiarySystemGroupedBackground: Color,

    // Control Fills
    val systemFill: Color,
    val secondarySystemFill: Color,
    val tertiarySystemFill: Color,
    val quaternarySystemFill: Color,

    // Separators
    val separator: Color,
    val opaqueSeparator: Color,

    // System Accents
    val systemBlue: Color,
    val systemGreen: Color,
    val systemIndigo: Color,
    val systemOrange: Color,
    val systemPink: Color,
    val systemPurple: Color,
    val systemRed: Color,
    val systemTeal: Color,
    val systemYellow: Color,
    val systemMint: Color,
    val systemCyan: Color,
    val systemBrown: Color,

    // System Grays
    val systemGray: Color,
    val systemGray2: Color,
    val systemGray3: Color,
    val systemGray4: Color,
    val systemGray5: Color,
    val systemGray6: Color,

    // Liquid Glass Specific Tokens
    val glassSurface: Color,
    val glassSurfaceProminent: Color,
    val glassBorder: Color,
    val glassSpecularRim: Color,
    val glassInnerShadow: Color,
    val glassFloatingShadow: Color
)

fun lightIOS27ColorScheme(): IOS27ColorScheme = IOS27ColorScheme(
    isDark = false,

    label = Color(0xFF000000),
    secondaryLabel = Color(0x993C3C43),    // 60%
    tertiaryLabel = Color(0x4D3C3C43),     // 30%
    quaternaryLabel = Color(0x2E3C3C43),   // 18%

    systemBackground = Color(0xFFFFFFFF),
    secondarySystemBackground = Color(0xFFF2F2F7),
    tertiarySystemBackground = Color(0xFFFFFFFF),

    systemGroupedBackground = Color(0xFFF2F2F7),
    secondarySystemGroupedBackground = Color(0xFFFFFFFF),
    tertiarySystemGroupedBackground = Color(0xFFF2F2F7),

    systemFill = Color(0x33787880),          // 20%
    secondarySystemFill = Color(0x29787880), // 16%
    tertiarySystemFill = Color(0x1F787880),  // 12%
    quaternarySystemFill = Color(0x14787880),// 8%

    separator = Color(0x4A3C3C43),           // 29%
    opaqueSeparator = Color(0xFFC6C6C8),

    systemBlue = Color(0xFF007AFF),
    systemGreen = Color(0xFF34C759),
    systemIndigo = Color(0xFF5856D6),
    systemOrange = Color(0xFFFF9500),
    systemPink = Color(0xFFFF2D55),
    systemPurple = Color(0xFFAF52DE),
    systemRed = Color(0xFFFF3B30),
    systemTeal = Color(0xFF30B0C7),
    systemYellow = Color(0xFFFFCC00),
    systemMint = Color(0xFF00C7BE),
    systemCyan = Color(0xFF32ADE6),
    systemBrown = Color(0xFFA2845E),

    systemGray = Color(0xFF8E8E93),
    systemGray2 = Color(0xFFAEAEB2),
    systemGray3 = Color(0xFFC7C7CC),
    systemGray4 = Color(0xFFD1D1D6),
    systemGray5 = Color(0xFFE5E5EA),
    systemGray6 = Color(0xFFF2F2F7),

    glassSurface = Color(0xD9F9F9FB),
    glassSurfaceProminent = Color(0xF2FFFFFF),
    glassBorder = Color(0x24000000),
    glassSpecularRim = Color(0x80FFFFFF),
    glassInnerShadow = Color(0x0F000000),
    glassFloatingShadow = Color(0x1F000000)
)

fun darkIOS27ColorScheme(): IOS27ColorScheme = IOS27ColorScheme(
    isDark = true,

    label = Color(0xFFFFFFFF),
    secondaryLabel = Color(0x99EBEBF5),    // 60%
    tertiaryLabel = Color(0x4DEBEBF5),     // 30%
    quaternaryLabel = Color(0x2EEBEBF5),   // 18%

    systemBackground = Color(0xFF000000),
    secondarySystemBackground = Color(0xFF1C1C1E),
    tertiarySystemBackground = Color(0xFF2C2C2E),

    systemGroupedBackground = Color(0xFF000000),
    secondarySystemGroupedBackground = Color(0xFF1C1C1E),
    tertiarySystemGroupedBackground = Color(0xFF2C2C2E),

    systemFill = Color(0x5C787880),          // 36%
    secondarySystemFill = Color(0x52787880), // 32%
    tertiarySystemFill = Color(0x3D787880),  // 24%
    quaternarySystemFill = Color(0x2E787880),// 18%

    separator = Color(0xA6545458),           // 65%
    opaqueSeparator = Color(0xFF38383A),

    systemBlue = Color(0xFF0A84FF),
    systemGreen = Color(0xFF30D158),
    systemIndigo = Color(0xFF5E5CE6),
    systemOrange = Color(0xFFFF9F0A),
    systemPink = Color(0xFFFF375F),
    systemPurple = Color(0xFFBF5AF2),
    systemRed = Color(0xFFFF453A),
    systemTeal = Color(0xFF40CBE0),
    systemYellow = Color(0xFFFFD60A),
    systemMint = Color(0xFF63E6E2),
    systemCyan = Color(0xFF64D2FF),
    systemBrown = Color(0xFFAC8E68),

    systemGray = Color(0xFF8E8E93),
    systemGray2 = Color(0xFF636366),
    systemGray3 = Color(0xFF48484A),
    systemGray4 = Color(0xFF3A3A3C),
    systemGray5 = Color(0xFF2C2C2E),
    systemGray6 = Color(0xFF1C1C1E),

    glassSurface = Color(0x8C16161A),
    glassSurfaceProminent = Color(0xB31C1C22),
    glassBorder = Color(0x24FFFFFF),
    glassSpecularRim = Color(0x40FFFFFF),
    glassInnerShadow = Color(0x40000000),
    glassFloatingShadow = Color(0x66000000)
)

val LocalIOS27Colors = staticCompositionLocalOf { lightIOS27ColorScheme() }
