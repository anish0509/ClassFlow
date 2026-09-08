package com.anish18.classflow.core.designsystem.icons

import androidx.compose.ui.graphics.vector.ImageVector
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Regular
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.regular.*
import com.adamglin.phosphoricons.bold.*
import com.adamglin.phosphoricons.fill.*

/**
 * Centralized icon mapping for ClassFlow.
 * Uses Phosphor Icons for a clean, consistent modern iOS / SF Symbols-inspired aesthetic.
 *
 * Pattern:
 * - Regular / outlined style for default and inactive states
 * - Fill / bold style for active, selected, or emphasis states
 */
object AppIcons {
    // Navigation Tabs
    object Navigation {
        val Home = PhosphorIcons.Regular.House
        val HomeActive = PhosphorIcons.Fill.House

        val WeekView = PhosphorIcons.Regular.CalendarBlank
        val WeekViewActive = PhosphorIcons.Fill.CalendarBlank

        val Classes = PhosphorIcons.Regular.BookOpen
        val ClassesActive = PhosphorIcons.Fill.BookOpen

        val Tasks = PhosphorIcons.Regular.CheckSquare
        val TasksActive = PhosphorIcons.Fill.CheckSquare

        val Settings = PhosphorIcons.Regular.GearSix
        val SettingsActive = PhosphorIcons.Fill.GearSix

        val FlowAi = PhosphorIcons.Regular.Drop
        val FlowAiActive = PhosphorIcons.Fill.Drop
    }

    // Common Actions
    val Add = PhosphorIcons.Regular.Plus
    val AddBold = PhosphorIcons.Bold.Plus
    val Back = PhosphorIcons.Regular.CaretLeft
    val Forward = PhosphorIcons.Regular.CaretRight
    val CaretDown = PhosphorIcons.Regular.CaretDown
    val Close = PhosphorIcons.Regular.X
    val CloseBold = PhosphorIcons.Bold.X
    val Delete = PhosphorIcons.Regular.Trash
    val DeleteFilled = PhosphorIcons.Fill.Trash
    val Edit = PhosphorIcons.Regular.PencilSimple
    val EditFilled = PhosphorIcons.Fill.PencilSimple
    val Share = PhosphorIcons.Regular.ShareNetwork
    val ShareFilled = PhosphorIcons.Fill.ShareNetwork
    val Search = PhosphorIcons.Regular.MagnifyingGlass
    val Check = PhosphorIcons.Regular.Check
    val CheckBold = PhosphorIcons.Bold.Check
    val Calendar = PhosphorIcons.Regular.Calendar
    val CalendarFilled = PhosphorIcons.Fill.Calendar
    val Clock = PhosphorIcons.Regular.Clock
    val ClockFilled = PhosphorIcons.Fill.Clock
    val Bell = PhosphorIcons.Regular.Bell
    val BellFilled = PhosphorIcons.Fill.Bell
    val BellSlash = PhosphorIcons.Regular.BellSlash
    val Help = PhosphorIcons.Regular.Question
    val HelpFilled = PhosphorIcons.Fill.Question
    val Info = PhosphorIcons.Regular.Info
    val InfoFilled = PhosphorIcons.Fill.Info
    val List = PhosphorIcons.Regular.List
    val ListChecks = PhosphorIcons.Regular.ListChecks
    val Columns = PhosphorIcons.Regular.Columns
    val Rows = PhosphorIcons.Regular.Rows
    val Undo = PhosphorIcons.Regular.ArrowUUpLeft
    val Warning = PhosphorIcons.Regular.Warning
    val WarningFilled = PhosphorIcons.Fill.Warning
    val Star = PhosphorIcons.Regular.Star
    val StarFilled = PhosphorIcons.Fill.Star
    val Sparkle = PhosphorIcons.Regular.Sparkle
    val SparkleFilled = PhosphorIcons.Fill.Sparkle
    val User = PhosphorIcons.Regular.User
    val UserFilled = PhosphorIcons.Fill.User
    val Palette = PhosphorIcons.Regular.Palette
    val PaletteFilled = PhosphorIcons.Fill.Palette
    val MapPin = PhosphorIcons.Regular.MapPin
    val MapPinFilled = PhosphorIcons.Fill.MapPin
}

/**
 * Navigation item representation with paired inactive (regular/outline)
 * and active (fill/bold) icons for smooth state transitions.
 */
data class NavigationItem(
    val route: String,
    val label: String,
    val inactiveIcon: ImageVector,
    val activeIcon: ImageVector
)
