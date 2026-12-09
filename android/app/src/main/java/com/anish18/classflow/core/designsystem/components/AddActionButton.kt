package com.anish18.classflow.core.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import com.anish18.classflow.R
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop

/**
 * Authentic Apple iOS Liquid Glass Fluid Action Menu & Add Button.
 * Matches iOS AddDropletMenuOverlay: "Quick Add" + 6 colored actions with Holiday/Semester divider.
 */
@Composable
fun MorphingAddActionMenu(
    isOpen: Boolean,
    onToggleOpen: () -> Unit,
    onDismiss: () -> Unit,
    onAddClass: () -> Unit,
    onAddCourse: () -> Unit,
    onAddExam: () -> Unit,
    onAddTask: () -> Unit,
    onAddHoliday: () -> Unit,
    onAddSemester: () -> Unit = {},
    modifier: Modifier = Modifier,
    onButtonPositioned: ((Rect) -> Unit)? = null,
    backdrop: Backdrop = LocalBackdrop.current,
    liquidBackdrop: LiquidGlassBackdrop = LocalLiquidGlassBackdrop.current ?: remember(backdrop) { backdrop.toLiquidGlassBackdrop() }
) {
    val classIcon = ImageVector.vectorResource(R.drawable.ic_class)
    val courseIcon = ImageVector.vectorResource(R.drawable.ic_course)
    val examIcon = ImageVector.vectorResource(R.drawable.ic_exam)
    val taskIcon = ImageVector.vectorResource(R.drawable.ic_task)
    val holidayIcon = ImageVector.vectorResource(R.drawable.ic_holiday)
    val semesterIcon = ImageVector.vectorResource(R.drawable.ic_calendar)

    val items = remember(
        onAddClass, onAddCourse, onAddExam, onAddTask, onAddHoliday, onAddSemester,
        classIcon, courseIcon, examIcon, taskIcon, holidayIcon, semesterIcon
    ) {
        listOf(
            LiquidAddMenuItem(
                id = "class",
                label = "Add Class Session",
                icon = classIcon,
                tint = Color(0xFF008CFF),
                onClick = onAddClass
            ),
            LiquidAddMenuItem(
                id = "course",
                label = "Add Course",
                icon = courseIcon,
                tint = Color(0xFF9E59F2),
                onClick = onAddCourse
            ),
            LiquidAddMenuItem(
                id = "task",
                label = "Add Task / Assignment",
                icon = taskIcon,
                tint = Color(0xFFFF9400),
                onClick = onAddTask
            ),
            LiquidAddMenuItem(
                id = "exam",
                label = "Add Exam / Test",
                icon = examIcon,
                tint = Color(0xFFFF385E),
                onClick = onAddExam
            ),
            LiquidAddMenuItem(
                id = "holiday",
                label = "Add Holiday",
                icon = holidayIcon,
                tint = Color(0xFF33C759),
                showDividerBefore = true,
                onClick = onAddHoliday
            ),
            LiquidAddMenuItem(
                id = "semester",
                label = "Add Semester",
                icon = semesterIcon,
                tint = Color(0xFF2ECCCA),
                onClick = onAddSemester
            )
        )
    }

    LiquidAddMenu(
        isOpen = isOpen,
        onToggleOpen = onToggleOpen,
        onDismiss = onDismiss,
        items = items,
        onButtonPositioned = onButtonPositioned,
        backdrop = backdrop,
        liquidBackdrop = liquidBackdrop,
        buttonSize = 60.dp,
        panelWidth = 248.dp,
        panelHeight = 310.dp,
        panelGap = 10.dp,
        modifier = modifier
    )
}
