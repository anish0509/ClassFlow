package com.anish18.classflow.features.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import com.anish18.classflow.core.designsystem.icons.AppIcons

sealed class Screen(
    val route: String,
    val title: String,
    val inactiveIcon: ImageVector,
    val activeIcon: ImageVector = inactiveIcon
) {
    val icon: ImageVector get() = inactiveIcon

    object Home : Screen("home", "today", AppIcons.Navigation.Home, AppIcons.Navigation.HomeActive)
    object WeekView : Screen("weekview", "week view", AppIcons.Navigation.WeekView, AppIcons.Navigation.WeekViewActive)
    object Classes : Screen("classes", "classes", AppIcons.Navigation.Classes, AppIcons.Navigation.ClassesActive)
    object Settings : Screen("settings", "settings", AppIcons.Navigation.Settings, AppIcons.Navigation.SettingsActive)
    object Tasks : Screen("tasks", "tasks", AppIcons.Navigation.Tasks, AppIcons.Navigation.TasksActive)
    object CourseDetails : Screen("coursedetails/{courseId}", "course details", AppIcons.Navigation.Classes, AppIcons.Navigation.ClassesActive)
    object Help : Screen("help", "Help & Guide", AppIcons.Help, AppIcons.HelpFilled)
    object About : Screen("about", "About", AppIcons.Info, AppIcons.InfoFilled)
}

