package com.anish18.classflow.features.help

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.designsystem.components.CupertinoTopAppBar
import com.anish18.classflow.core.designsystem.components.rememberScrollEdgeProgress
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.components.LiquidIconButton
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalHazeState
import com.anish18.classflow.core.designsystem.theme.*
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.drawBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.blur
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.lens
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.vibrancy
import com.anish18.classflow.core.designsystem.glass.backdrop.highlight.Highlight
import com.anish18.classflow.core.designsystem.glass.backdrop.highlight.HighlightStyle
import com.anish18.classflow.core.designsystem.glass.shapes.Capsule
import com.anish18.classflow.core.designsystem.glass.shapes.RoundedRectangle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze

// ─── Data Models ────────────────────────────────────────────────────────────

data class HelpSection(
    val icon: ImageVector,
    val iconTint: Color,
    val title: String,
    val subtitle: String,
    val items: List<HelpItem>
)

data class HelpItem(
    val question: String,
    val answer: String
)

// ─── Comprehensive Help & Guide Content ──────────────────────────────────────

private val helpSections = listOf(
    HelpSection(
        icon = Icons.Default.AutoAwesome,
        iconTint = Color(0xFF30B0C7),
        title = "Getting Started & Quick Add",
        subtitle = "Semesters, courses & Liquid Glass add menu",
        items = listOf(
            HelpItem(
                "How do I add a class, course, task, exam, holiday, or semester?",
                "Tap the floating + button on the right of the bottom bar—or hold and drag across the Liquid Glass Quick Add menu—to create a Class Session, Course, Task / Assignment, Exam / Test, Holiday, or Semester."
            ),
            HelpItem(
                "How does multi-semester switching work?",
                "Open Settings → Current Semester to switch active semesters, create a new semester, or manage/edit semesters. Only your active semester is displayed on Today, Week, My Courses, and Home Screen widgets."
            ),
            HelpItem(
                "Is my data stored privately on my device?",
                "Yes. All courses, schedules, attendance logs, tasks, exams, holidays, and file attachments are saved 100% locally in SQLite with no account, tracking, or required cloud sync."
            )
        )
    ),
    HelpSection(
        icon = Icons.Default.Today,
        iconTint = Color(0xFF34C759),
        title = "Today Screen & Split-Time Cards",
        subtitle = "Day swiping, attendance marking & class shifting",
        items = listOf(
            HelpItem(
                "How do I move between days on the Today screen?",
                "Tap any day pill in the 7-day strip or swipe left/right on the schedule to browse past and upcoming dates. Tap the top-right Today button anytime to jump back to today."
            ),
            HelpItem(
                "How do Split-Time cards and the [Mark] pill work?",
                "Each card places start time, end time, and duration (or LIVE / DUE / EXAM) on the left of the glowing stripe, with course details and status badge on the right. Tap any class or its [Mark ⌄] pill to mark Present, Absent, Shift, Cancel, or Clear Mark. Cancelled classes never count against your attendance."
            ),
            HelpItem(
                "What does Shift Class do?",
                "If a single lecture moves to another date, time, or room, pick [Mark ⌄] → Shift Class to reschedule just that occurrence without modifying your recurring weekly routine. You can restore the original slot anytime."
            )
        )
    ),
    HelpSection(
        icon = Icons.Default.Checklist,
        iconTint = Color(0xFFFF9500),
        title = "Tasks & Exams on Today and Week",
        subtitle = "Inline deadlines, overdue alerts & delete confirmations",
        items = listOf(
            HelpItem(
                "Where do Tasks and Exams appear?",
                "Timed tasks and exams appear chronologically inside Today and 24-hour Week / Month grids. Overdue pending tasks and anytime deadlines appear in dedicated sections on Today."
            ),
            HelpItem(
                "How do I complete, edit, or safely delete a Task or Exam?",
                "Tap the circular checkbox beside a task title to toggle completion immediately, or use its [Mark ⌄] / [Done ⌄] menu pill (or tap the block in Week / Month) to Mark Completed, Edit, Open Course, or Delete (always protected by a confirmation alert)."
            )
        )
    ),
    HelpSection(
        icon = Icons.Default.CalendarMonth,
        iconTint = Color(0xFFBF5AF2),
        title = "Week, 3-Day, 1-Day & Month Views",
        subtitle = "24-hour timetable grid, view switcher & tap actions",
        items = listOf(
            HelpItem(
                "How do I switch between 1 Day, 3 Days, Week, and Month?",
                "Tap the top-right View Mode pill on the Week tab to switch between 1 Day, 3 Days, Week, and Month grids. Swipe left or right across pages, or tap any day column header or month cell to drill into 1-Day view."
            ),
            HelpItem(
                "How do I interact with blocks on the 24-hour grid?",
                "Timed classes, exams, and tasks scale smoothly across all 24 hours with automatic side-by-side lanes for overlaps, plus a top TASKS strip for untimed deadlines. Tap any block to mark attendance, edit, complete, or inspect course details."
            )
        )
    ),
    HelpSection(
        icon = Icons.AutoMirrored.Filled.MenuBook,
        iconTint = Color(0xFF00C7BE),
        title = "My Courses, Goal Slider & Safe Bunk",
        subtitle = "Animated rings, per-course slider, schedule & files",
        items = listOf(
            HelpItem(
                "How do Safe +N, On Target, and Attend N badges work?",
                "Each course card renders an animated Liquid Glass ring and forecast pill against that course's target: 'Safe +N' shows upcoming classes you can skip safely, 'On Target' means skipping the next drops you below target, and 'Attend N' calculates consecutive lectures needed to recover."
            ),
            HelpItem(
                "How do I adjust a course's attendance goal?",
                "Open any course card from My Courses and drag the Target Goal slider (50%–95%)—or tap 75%, 80%, or 85% presets—inside Attendance Status to see the bunk forecast and percentage ring update live."
            ),
            HelpItem(
                "What else can I manage inside Course Details?",
                "Add, edit, or delete recurring Weekly Schedule sessions, manage course Assignments & Tasks and Upcoming Exams, attach/share/open PDFs or images, call or email the professor, or edit/delete the course with confirmation alerts."
            )
        )
    ),
    HelpSection(
        icon = Icons.Default.NotificationsActive,
        iconTint = Color(0xFF0A84FF),
        title = "Flow AI, Notifications & Widgets",
        subtitle = "On-device AI, Gemini setup, alerts, widgets & backups",
        items = listOf(
            HelpItem(
                "What can Flow AI do offline vs. with a Gemini key?",
                "Offline with no setup, Flow AI answers questions about classes, next lectures, free breaks, bunk math, tasks, and exams—and can create courses, tasks, holidays, or mark attendance. Adding your own Google Gemini API key enables multi-turn reasoning with Gemini 2.5 Flash, Pro, or Flash-Lite."
            ),
            HelpItem(
                "How do reminders, academic holidays, and widgets work?",
                "Configure Class Notifications, Task Deadlines, and Exam Reminders in Settings → Notifications, add breaks in Academic Holidays, preview & pin iOS-style Liquid Glass Classes and Tasks Widgets in Settings → Widgets, and back up anytime via QR (CF1), JSON, or .ics."
            )
        )
    )
)

// ─── Main HelpScreen ─────────────────────────────────────────────────────────

@Composable
fun HelpScreen(
    onBack: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onStartTutorial: () -> Unit = {}
) {
    val isDark = ThemeState.isDark
    var searchQuery by remember { mutableStateOf("") }
    var expandedIndex by remember { mutableStateOf<Int?>(0) }
    val screenBackdrop = LocalBackdrop.current

    val filteredSections = remember(searchQuery) {
        if (searchQuery.isBlank()) helpSections
        else {
            helpSections.mapNotNull { section ->
                val matchesTitle = section.title.contains(searchQuery, ignoreCase = true) ||
                                    section.subtitle.contains(searchQuery, ignoreCase = true)
                val matchingItems = section.items.filter {
                    it.question.contains(searchQuery, ignoreCase = true) ||
                    it.answer.contains(searchQuery, ignoreCase = true)
                }
                if (matchesTitle || matchingItems.isNotEmpty()) {
                    section.copy(items = if (matchingItems.isNotEmpty()) matchingItems else section.items)
                } else null
            }
        }
    }

    val localHazeState = remember { HazeState() }
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scrollEdgeProgress = rememberScrollEdgeProgress(listState)
    val contentBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = rememberCombinedBackdrop(screenBackdrop, contentBackdrop)

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop)
                .haze(localHazeState),
            contentPadding = PaddingValues(
                top = statusBarHeight + 58.dp,
                bottom = 100.dp,
                start = 16.dp,
                end = 16.dp
            )
        ) {
            // ClassFlow Handbook Banner matching iOS HelpSheetView
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.065f) else Color.White)
                        .border(
                            0.75.dp,
                            if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f),
                            RoundedCornerShape(22.dp)
                        )
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(WaterBlue.copy(alpha = if (isDark) 0.18f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = WaterBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "ClassFlow Handbook",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Every feature, gesture & shortcut explained",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Surface Liquid Glass Search Bar
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .drawBackdrop(
                                backdrop = screenBackdrop,
                                shape = { Capsule() },
                                effects = {
                                    vibrancy()
                                    blur(2f.dp.toPx())
                                    lens(12f.dp.toPx(), 24f.dp.toPx())
                                },
                                highlight = { null },
                                onDrawSurface = {
                                    if (isDark) {
                                        drawRect(Color.White.copy(alpha = 0.04f))
                                    } else {
                                        drawRect(Color.Black.copy(alpha = 0.03f))
                                    }
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                                shape = CircleShape
                            )
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = WaterBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        androidx.compose.foundation.text.BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(WaterBlue),
                            modifier = Modifier.weight(1f),
                            decorationBox = { innerTextField ->
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search guide topics, gestures, features...",
                                        color = TextSecondary.copy(alpha = 0.7f),
                                        fontSize = 14.sp
                                    )
                                }
                                innerTextField()
                            }
                        )
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = TextSecondary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { searchQuery = "" }
                            )
                        }
                    }
                }
            }

            // Quick Topic Counter
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) "${filteredSections.size} GUIDE SECTIONS" else "${filteredSections.sumOf { it.items.size }} RESULTS FOUND",
                        color = TextSecondary.copy(alpha = 0.8f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                    Text(
                        text = "100% Offline & Private",
                        color = NeonGreen.copy(alpha = 0.9f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Sections - Accordion (Only one open at a time unless searching)
            itemsIndexed(filteredSections) { sectionIndex, section ->
                val isExpanded = searchQuery.isNotBlank() || sectionIndex == expandedIndex
                HelpSectionCard(
                    section = section,
                    isExpanded = isExpanded,
                    onToggle = {
                        expandedIndex = if (expandedIndex == sectionIndex) null else sectionIndex
                    },
                    isDark = isDark,
                    backdrop = screenBackdrop
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Footer
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "ClassFlow • Liquid Glass 2.0",
                        color = TextSecondary.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Made with ❤️ for students worldwide",
                        color = TextMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
        }

        // Frosted Glass Header overlay matching iOS HelpView
        CupertinoTopAppBar(
            title = "Help & User Guide",
            scrollEdgeProgress = scrollEdgeProgress,
            onBack = onBack,
            backdrop = combinedBackdrop,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

@Composable
private fun HelpSectionCard(
    section: HelpSection,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    isDark: Boolean,
    backdrop: Backdrop = LocalBackdrop.current
) {
    val haptic = LocalHapticFeedback.current

    val shape = remember { RoundedRectangle(22.dp) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(2f.dp.toPx())
                    lens(12f.dp.toPx(), 24f.dp.toPx())
                },
                highlight = { null },
                onDrawSurface = {
                    if (isDark) {
                        drawRect(Color.White.copy(alpha = 0.065f))
                        drawRect(section.iconTint.copy(alpha = if (isExpanded) 0.07f else 0.02f))
                    } else {
                        drawRect(Color.White)
                        drawRect(section.iconTint.copy(alpha = if (isExpanded) 0.05f else 0.015f))
                    }
                }
            )
            .border(
                width = 0.8.dp,
                color = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f),
                shape = RoundedCornerShape(22.dp)
            )
            .clip(shape)
    ) {
        // Section header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggle()
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon badge
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(section.iconTint.copy(alpha = if (isDark) 0.18f else 0.12f))
                    .border(1.dp, section.iconTint.copy(alpha = if (isDark) 0.35f else 0.22f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = section.icon,
                    contentDescription = null,
                    tint = section.iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = section.title,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = section.subtitle,
                    color = TextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.padding(top = 1.dp)
                )
            }

            // Chevron
            val chevronRotation by animateFloatAsState(
                targetValue = if (isExpanded) 90f else 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "chevron"
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier
                    .size(19.dp)
                    .rotate(chevronRotation)
            )
        }

        // Asymmetric Viscous Accordion Expansion (iOS 27 Fluid Spec)
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = 320f
                ),
                expandFrom = Alignment.Top
            ) + fadeIn(animationSpec = tween(220, easing = LinearOutSlowInEasing)) +
            slideInVertically(
                initialOffsetY = { -it / 3 },
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = 320f
                )
            ) +
            scaleIn(
                initialScale = 0.96f,
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f),
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = 320f
                )
            ),
            exit = shrinkVertically(
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = 360f
                ),
                shrinkTowards = Alignment.Top
            ) + fadeOut(animationSpec = tween(160, easing = FastOutLinearInEasing)) +
            scaleOut(
                targetScale = 0.96f,
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f),
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = 360f
                )
            )
        ) {
            Column {
                HorizontalDivider(
                    color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
                    thickness = 0.5.dp
                )
                section.items.forEachIndexed { index, item ->
                    HelpItemRow(item = item, isDark = isDark)
                    if (index < section.items.size - 1) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f),
                            thickness = 0.5.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HelpItemRow(
    item: HelpItem,
    isDark: Boolean
) {
    var isAnswerVisible by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { isAnswerVisible = !isAnswerVisible }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.question,
                color = TextPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            val arrowRotation by animateFloatAsState(
                targetValue = if (isAnswerVisible) 90f else 0f,
                animationSpec = tween(200),
                label = "item_arrow"
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = if (isAnswerVisible) NeonBlue else TextMuted,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(arrowRotation)
            )
        }

        AnimatedVisibility(
            visible = isAnswerVisible,
            enter = expandVertically(tween(250)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
        ) {
            Text(
                text = item.answer,
                color = TextSecondary,
                fontSize = 12.8.sp,
                lineHeight = 19.sp,
                modifier = Modifier.padding(top = 8.dp, end = 12.dp)
            )
        }
    }
}
