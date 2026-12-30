package com.anish18.classflow.features.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.R
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary

@Composable
internal fun SettingsSearchResultsSection(
    searchQuery: String,
    q: String,
    viewModel: SettingsViewModel,
    onSearchResultSelected: () -> Unit,
    onNavigateToPage: (SettingsPage) -> Unit,
    onNavigateToHelp: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onOpenSemesterSelect: () -> Unit,
    onOpenAddSemester: () -> Unit,
    onOpenHolidayManager: () -> Unit,
    onOpenGeminiDialog: () -> Unit,
    onOpenShareDialog: () -> Unit,
    onOpenImportDialog: () -> Unit,
    onOpenAutoBackupDialog: () -> Unit,
    onOpenClearDataDialog: () -> Unit
) {
    val context = LocalContext.current
    val IosRed = SettingsIosColors.Red
    val IosOrange = SettingsIosColors.Orange
    val IosGreen = SettingsIosColors.Green
    val IosBlue = SettingsIosColors.Blue
    val IosTeal = SettingsIosColors.Teal
    val IosIndigo = SettingsIosColors.Indigo
    val IosGray = SettingsIosColors.Gray
    SettingSectionHeader("Search Results")
    val matches = remember(q) {
        val matchTerms = listOf(
            listOf("manage semesters", "semester", "term", "active", "switch") to "semester",
            listOf("add semester", "new semester", "term") to "add_semester",
            listOf("academic holidays", "holiday", "holidays", "vacation", "break") to "holidays",
            listOf("flow ai", "gemini", "assistant", "api key", "ai") to "flow_ai",
            listOf("gemini api key", "configure gemini", "model") to "gemini_key",
            listOf("class notifications", "notifications", "alerts", "buffer") to "notifications",
            listOf("task reminders", "task deadlines", "exam reminders", "exams", "tasks") to "task_reminders",
            listOf("appearance", "dark mode", "light mode", "theme", "color") to "appearance",
            listOf("widgets", "home screen", "classes widget", "tasks widget") to "widgets",
            listOf("share timetable", "qr code", "json", "backup") to "share",
            listOf("import timetable", "restore", "cf1", "scan") to "import",
            listOf("auto-backup", "auto backup", "mirror folder", "folder backup") to "auto_backup",
            listOf("export calendar", "ics", "calendar") to "ics",
            listOf("clear all data", "delete", "wipe") to "clear",
            listOf("help", "user guide", "faq", "guide") to "help",
            listOf("open source licenses", "licenses") to "licenses",
            listOf("privacy policy", "privacy", "security") to "privacy",
            listOf("about classflow", "about", "version", "developer", "stats") to "about"
        )
        matchTerms.filter { (keys, _) ->
            keys.any { k -> k.contains(q) || q.contains(k) }
        }.map { it.second }
    }

    if (matches.isEmpty()) {
        LiquidSettingSectionCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = "No settings match \"$searchQuery\"",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Try searching for notifications, widgets, appearance, holidays, or export.",
                    color = TextSecondary,
                    fontSize = 12.5.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    } else {
        LiquidSettingSectionCard {
            matches.forEachIndexed { idx, id ->
                if (idx > 0) IosSettingDivider()
                when (id) {
                    "semester" -> SettingItem(
                        iconRes = R.drawable.ic_course,
                        iconBgColor = IosBlue,
                        title = "Manage Semesters",
                        statusValue = "Academic",
                        onClick = {
                            onSearchResultSelected()
                            onOpenSemesterSelect()
                        }
                    )
                    "add_semester" -> SettingItem(
                        iconRes = R.drawable.ic_settings_add,
                        iconBgColor = IosTeal,
                        title = "Add Semester",
                        statusValue = "Academic",
                        onClick = {
                            onSearchResultSelected()
                            onOpenAddSemester()
                        }
                    )
                    "holidays" -> SettingItem(
                        iconRes = R.drawable.ic_holiday,
                        iconBgColor = IosGreen,
                        title = "Academic Holidays",
                        statusValue = "Academic",
                        onClick = {
                            onSearchResultSelected()
                            onOpenHolidayManager()
                        }
                    )
                    "flow_ai" -> SettingItem(
                        iconRes = R.drawable.ic_settings_sparkles,
                        iconBgColor = Color(0xFF9E59F2),
                        title = "Flow AI & Gemini",
                        statusValue = "Intelligence",
                        onClick = {
                            onSearchResultSelected()
                            onOpenGeminiDialog()
                        }
                    )
                    "gemini_key" -> SettingItem(
                        iconRes = R.drawable.ic_settings_sparkles,
                        iconBgColor = Color(0xFF8B5CF6),
                        title = "Gemini API Key & Model",
                        statusValue = "Intelligence",
                        onClick = {
                            onSearchResultSelected()
                            onOpenGeminiDialog()
                        }
                    )
                    "notifications" -> SettingItem(
                        iconRes = R.drawable.ic_settings_bell,
                        iconBgColor = IosRed,
                        title = "Class Notifications",
                        statusValue = "Notifications",
                        onClick = {
                            onSearchResultSelected()
                            onNavigateToPage(SettingsPage.NOTIFICATIONS)
                        }
                    )
                    "task_reminders" -> SettingItem(
                        iconRes = R.drawable.ic_task,
                        iconBgColor = IosOrange,
                        title = "Task & Exam Reminders",
                        statusValue = "Notifications",
                        onClick = {
                            onSearchResultSelected()
                            onNavigateToPage(SettingsPage.NOTIFICATIONS)
                        }
                    )
                    "appearance" -> SettingItem(
                        iconRes = R.drawable.ic_settings_moon,
                        iconBgColor = IosIndigo,
                        title = "Dark Mode & Appearance",
                        statusValue = "Appearance",
                        onClick = {
                            onSearchResultSelected()
                            onNavigateToPage(SettingsPage.APPEARANCE)
                        }
                    )
                    "widgets" -> SettingItem(
                        iconRes = R.drawable.ic_settings_widgets,
                        iconBgColor = IosOrange,
                        title = "Home & Lock Screen Widgets",
                        statusValue = "Widgets",
                        onClick = {
                            onSearchResultSelected()
                            onNavigateToPage(SettingsPage.WIDGETS)
                        }
                    )
                    "share" -> SettingItem(
                        iconRes = R.drawable.ic_settings_share,
                        iconBgColor = IosBlue,
                        title = "Share Timetable",
                        statusValue = "Data & Backup",
                        onClick = {
                            onSearchResultSelected()
                            onOpenShareDialog()
                        }
                    )
                    "import" -> SettingItem(
                        iconRes = R.drawable.ic_settings_import,
                        iconBgColor = IosGreen,
                        title = "Import Timetable",
                        statusValue = "Data & Backup",
                        onClick = {
                            onSearchResultSelected()
                            onOpenImportDialog()
                        }
                    )
                    "auto_backup" -> SettingItem(
                        icon = Icons.Default.CloudDone,
                        iconBgColor = IosTeal,
                        title = "Auto-Backup (.cf1)",
                        statusValue = "Data & Backup",
                        onClick = {
                            onSearchResultSelected()
                            onOpenAutoBackupDialog()
                        }
                    )
                    "ics" -> SettingItem(
                        iconRes = R.drawable.ic_calendar,
                        iconBgColor = IosOrange,
                        title = "Export Calendar (.ics)",
                        statusValue = "Data & Backup",
                        onClick = {
                            onSearchResultSelected()
                            viewModel.exportIcsCalendar { icsText ->
                                shareFileHelper(context, "classflow_calendar.ics", icsText, "text/calendar")
                            }
                        }
                    )
                    "clear" -> SettingItem(
                        iconRes = R.drawable.ic_settings_trash,
                        iconBgColor = IosRed,
                        title = "Clear All Data",
                        statusValue = "Data & Backup",
                        isDestructive = true,
                        onClick = {
                            onSearchResultSelected()
                            onOpenClearDataDialog()
                        }
                    )
                    "help" -> SettingItem(
                        iconRes = R.drawable.ic_settings_help,
                        iconBgColor = IosOrange,
                        title = "Help & User Guide",
                        statusValue = "Support",
                        onClick = {
                            onSearchResultSelected()
                            onNavigateToHelp()
                        }
                    )
                    "licenses" -> SettingItem(
                        iconRes = R.drawable.ic_settings_licenses,
                        iconBgColor = IosBlue,
                        title = "Open Source Licenses",
                        statusValue = "About",
                        onClick = {
                            onSearchResultSelected()
                            onNavigateToPage(SettingsPage.LICENSES)
                        }
                    )
                    "privacy" -> SettingItem(
                        iconRes = R.drawable.ic_settings_shield,
                        iconBgColor = IosGreen,
                        title = "Privacy Policy",
                        statusValue = "About",
                        onClick = {
                            onSearchResultSelected()
                            onNavigateToPage(SettingsPage.PRIVACY)
                        }
                    )
                    "about" -> SettingItem(
                        iconRes = R.drawable.ic_settings_about,
                        iconBgColor = IosIndigo,
                        title = "About ClassFlow",
                        statusValue = "v1.0.0",
                        onClick = {
                            onSearchResultSelected()
                            onNavigateToAbout()
                        }
                    )
                }
            }
        }
    }
}
