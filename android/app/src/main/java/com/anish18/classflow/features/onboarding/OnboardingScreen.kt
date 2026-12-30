package com.anish18.classflow.features.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anish18.classflow.core.data.repository.AppSettings
import com.anish18.classflow.core.designsystem.components.AttendanceProgressRing
import com.anish18.classflow.core.designsystem.components.BackgroundMesh
import com.anish18.classflow.core.designsystem.components.liquidGlassButtonHighlight
import com.anish18.classflow.core.designsystem.components.liquidGlassButtonInput
import com.anish18.classflow.core.designsystem.components.rememberLiquidGlassButtonMotion
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.depth.LiquidDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyRegularGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.glassFallbackSpecular
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidRoundedCornerStyle
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidRoundedRectangle
import com.anish18.classflow.core.designsystem.glass.agsl.sources.liquidGlassLayer
import com.anish18.classflow.core.designsystem.glass.agsl.sources.rememberLiquidGlassLayer
import com.anish18.classflow.core.designsystem.theme.InterFontFamily
import com.anish18.classflow.core.designsystem.theme.TextPrimary
import com.anish18.classflow.core.designsystem.theme.TextSecondary
import com.anish18.classflow.core.designsystem.theme.ThemeState
import kotlinx.coroutines.launch

private data class OnboardingFeatureRow(
    val icon: ImageVector,
    val title: String,
    val detail: String,
    val tint: Color
)

private enum class OnboardingVisualKind {
    FEATURE_LIST,
    SCHEDULE_PREVIEW,
    ATTENDANCE_PREVIEW
}

private data class OnboardingPage(
    val badge: String,
    val title: String,
    val description: String,
    val heroIcon: ImageVector,
    val accent: Color,
    val secondaryGlow: Color,
    val visualKind: OnboardingVisualKind,
    val features: List<OnboardingFeatureRow>
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    appSettings: AppSettings,
    onFinished: () -> Unit
) {
    val isDark = ThemeState.isDark
    val density = LocalDensity.current

    val pages = remember {
        listOf(
            OnboardingPage(
                badge = "LOCAL-FIRST • ZERO ADS",
                title = "Welcome to\nClassFlow",
                description = "Your academic timetable, attendance forecaster, deadlines, and AI study planner — stored privately on your device.",
                heroIcon = Icons.Rounded.School,
                accent = Color(0xFF0A84FF),
                secondaryGlow = Color(0xFF5AC8FA),
                visualKind = OnboardingVisualKind.FEATURE_LIST,
                features = listOf(
                    OnboardingFeatureRow(
                        Icons.Rounded.Lock,
                        "Private by Design",
                        "No accounts, ads, or cloud tracking — Room SQLite stays local",
                        Color(0xFF0A84FF)
                    ),
                    OnboardingFeatureRow(
                        Icons.Rounded.Palette,
                        "Adaptive Glass UI",
                        "Refractive Light & Dark cards, fluid menus, and responsive layout",
                        Color(0xFF5E5CE6)
                    ),
                    OnboardingFeatureRow(
                        Icons.Rounded.QrCode2,
                        "Portable Backups",
                        "QR sharing, .json / .cf1 auto-backups, and .ics calendar export",
                        Color(0xFF30D158)
                    )
                )
            ),
            OnboardingPage(
                badge = "1-DAY • 3-DAY • WEEK • MONTH",
                title = "Every Class,\nOne Schedule",
                description = "Manage semesters with four clean calendar views, academic holiday skipping, extra classes, and instant slot shifting.",
                heroIcon = Icons.Rounded.CalendarMonth,
                accent = Color(0xFF00C7BE),
                secondaryGlow = Color(0xFF0A84FF),
                visualKind = OnboardingVisualKind.SCHEDULE_PREVIEW,
                features = listOf(
                    OnboardingFeatureRow(
                        Icons.Rounded.SwapHoriz,
                        "Shift & Cancel Slots",
                        "Reschedule individual classes without altering your weekly plan",
                        Color(0xFFBF5AF2)
                    ),
                    OnboardingFeatureRow(
                        Icons.Rounded.WbSunny,
                        "Holiday Aware",
                        "Pause classes and reminders automatically on academic breaks",
                        Color(0xFF30D158)
                    )
                )
            ),
            OnboardingPage(
                badge = "SAFE BUNK FORECASTER",
                title = "Track Attendance\nEffortlessly",
                description = "Set target goals from 60% to 100% per course and see right away how many classes you can miss or must attend.",
                heroIcon = Icons.Rounded.VerifiedUser,
                accent = Color(0xFF8E5AF7),
                secondaryGlow = Color(0xFF30D158),
                visualKind = OnboardingVisualKind.ATTENDANCE_PREVIEW,
                features = listOf(
                    OnboardingFeatureRow(
                        Icons.Rounded.NotificationsActive,
                        "One-Tap Notification Actions",
                        "Mark Present, Absent, or Cancelled straight from the lock screen",
                        Color(0xFF0A84FF)
                    ),
                    OnboardingFeatureRow(
                        Icons.Rounded.Schedule,
                        "Live Class Countdown",
                        "Ongoing timer tracks your active lecture until it wraps up",
                        Color(0xFF00C7BE)
                    )
                )
            ),
            OnboardingPage(
                badge = "DEADLINES & HOME WIDGETS",
                title = "Never Miss\na Deadline",
                description = "Keep course-linked assignments, priority flags, overdue alerts, and upcoming exams synced with transparent home widgets.",
                heroIcon = Icons.Rounded.CheckCircle,
                accent = Color(0xFFFF9500),
                secondaryGlow = Color(0xFFFF375F),
                visualKind = OnboardingVisualKind.FEATURE_LIST,
                features = listOf(
                    OnboardingFeatureRow(
                        Icons.Rounded.CheckCircle,
                        "Tasks & Exams Together",
                        "High, Medium, and Low priorities with inline completion toggles",
                        Color(0xFFFF9500)
                    ),
                    OnboardingFeatureRow(
                        Icons.Rounded.NotificationsActive,
                        "Smart Reminders",
                        "Custom class buffers, task alarms, and exam countdown alerts",
                        Color(0xFFFF375F)
                    ),
                    OnboardingFeatureRow(
                        Icons.Rounded.Widgets,
                        "Glance Home Widgets",
                        "See Today's Classes and Pending Tasks right on your launcher",
                        Color(0xFF30D158)
                    )
                )
            ),
            OnboardingPage(
                badge = "OFFLINE + OPTIONAL GEMINI",
                title = "Meet Flow AI\nStudy Planner",
                description = "Ask about your schedule, safe bunks, or free gaps offline — or add your own Gemini key to import timetables from photos and PDFs.",
                heroIcon = Icons.Rounded.AutoAwesome,
                accent = Color(0xFF30D158),
                secondaryGlow = Color(0xFF0A84FF),
                visualKind = OnboardingVisualKind.FEATURE_LIST,
                features = listOf(
                    OnboardingFeatureRow(
                        Icons.Rounded.AutoAwesome,
                        "Works Offline Immediately",
                        "Add courses, classes, tasks, exams, and holidays with no setup",
                        Color(0xFF30D158)
                    ),
                    OnboardingFeatureRow(
                        Icons.Rounded.Lock,
                        "Bring Your Own Gemini Key",
                        "Stored locally with Android Keystore AES-256 encryption",
                        Color(0xFF0A84FF)
                    ),
                    OnboardingFeatureRow(
                        Icons.Rounded.CalendarMonth,
                        "Photo, PDF & Syllabus Tools",
                        "Batch-import timetables safely with confirmation previews",
                        Color(0xFF8E5AF7)
                    )
                )
            )
        )
    }

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val currentPage = pagerState.currentPage
    val activePage = pages[currentPage]

    val animatedAccent by animateColorAsState(
        targetValue = activePage.accent,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "onboarding_accent"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = activePage.secondaryGlow,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "onboarding_secondary"
    )

    val ambientLayer = rememberLiquidGlassLayer()
    val baseColor = if (isDark) Color(0xFF0B0C10) else Color(0xFFF2F4F8)

    fun finishOnboarding() {
        scope.launch {
            appSettings.setHasSeenOnboarding(true)
            onFinished()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Captured ambient color field so every glass card and control refracts live color.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlassLayer(ambientLayer)
                .background(baseColor)
        ) {
            BackgroundMesh()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                animatedAccent.copy(alpha = if (isDark) 0.34f else 0.24f),
                                Color.Transparent
                            ),
                            center = androidx.compose.ui.geometry.Offset(220f, 380f),
                            radius = 960f
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                animatedSecondary.copy(alpha = if (isDark) 0.24f else 0.18f),
                                Color.Transparent
                            ),
                            center = androidx.compose.ui.geometry.Offset(980f, 1650f),
                            radius = 920f
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (isDark) Color.Black.copy(alpha = 0.22f)
                        else Color.White.copy(alpha = 0.28f)
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: brand mark + glass Skip capsule
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(animatedAccent.copy(alpha = if (isDark) 0.24f else 0.16f))
                            .border(
                                0.75.dp,
                                animatedAccent.copy(alpha = 0.42f),
                                RoundedCornerShape(9.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            tint = animatedAccent,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Text(
                        text = "ClassFlow",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        letterSpacing = (-0.25).sp,
                        color = TextPrimary
                    )
                }

                AnimatedVisibility(
                    visible = currentPage < pages.size - 1,
                    enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f),
                    exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.9f)
                ) {
                    val skipMotion = rememberLiquidGlassButtonMotion(
                        pressLift = 3.dp,
                        maxTravel = 10.dp,
                        stretchAmount = 0.06f,
                        glowIntensity = 0.18f,
                    )
                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .drawLiquidGlass(
                                backdrop = ambientLayer,
                                shape = { LiquidCapsule() },
                                specular = if (LiquidGlass.supportsRefraction) null else {
                                    { glassFallbackSpecular(!isDark) }
                                },
                                depthShadow = {
                                    LiquidDepthShadow(
                                        radius = 12.dp,
                                        color = Color.Black.copy(alpha = if (isDark) 0.30f else 0.08f)
                                    )
                                },
                                layerBlock = { with(skipMotion) { applyTransform() } },
                                effects = {
                                    applyRegularGlass(
                                        density = density,
                                        isLightTheme = !isDark,
                                        tint = if (isDark) Color(0xFF1F1F24) else Color.White,
                                        tintAmount = if (isDark) 0.54f else 0.72f,
                                        frostDp = 14.dp,
                                        refractionHeightDp = 8.dp,
                                        refractionAmountDp = 14.dp,
                                        lightIntensity = if (isDark) 0.55f else 0.68f,
                                        rimWrap = 0.24f,
                                    )
                                },
                                onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                                    {
                                        drawRect(
                                            if (isDark) Color(0xFF1F1F24).copy(alpha = 0.78f)
                                            else Color.White.copy(alpha = 0.84f)
                                        )
                                    }
                                }
                            )
                            .liquidGlassButtonHighlight(skipMotion) { CircleShape }
                            .liquidGlassButtonInput(
                                motion = skipMotion,
                                consumesDrag = true,
                                contentDescription = "Skip onboarding",
                                onClick = { finishOnboarding() }
                            )
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Skip",
                            fontFamily = InterFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary.copy(alpha = 0.82f)
                        )
                    }
                }
            }

            // Main swipeable content
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                OnboardingPageContent(
                    page = pages[pageIndex],
                    isActive = pageIndex == currentPage,
                    backdrop = ambientLayer,
                    isDark = isDark
                )
            }

            // Bottom glass indicator dots + Back & primary CTA
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp)
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .drawLiquidGlass(
                            backdrop = ambientLayer,
                            shape = { LiquidCapsule() },
                            specular = if (LiquidGlass.supportsRefraction) null else {
                                { glassFallbackSpecular(!isDark) }
                            },
                            effects = {
                                applyRegularGlass(
                                    density = density,
                                    isLightTheme = !isDark,
                                    tint = if (isDark) Color(0xFF1D1D22) else Color.White,
                                    tintAmount = if (isDark) 0.48f else 0.66f,
                                    frostDp = 14.dp,
                                    refractionHeightDp = 6.dp,
                                    refractionAmountDp = 10.dp,
                                    lightIntensity = 0.56f,
                                    rimWrap = 0.20f,
                                )
                            },
                            onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                                {
                                    drawRect(
                                        if (isDark) Color.White.copy(alpha = 0.08f)
                                        else Color.White.copy(alpha = 0.72f)
                                    )
                                }
                            }
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(pages.size) { index ->
                        val isSelected = index == currentPage
                        val dotWidth by animateDpAsState(
                            targetValue = if (isSelected) 24.dp else 7.dp,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "onboarding_dot_width"
                        )
                        val dotColor = if (isSelected) animatedAccent
                        else if (isDark) Color.White.copy(alpha = 0.28f)
                        else Color.Black.copy(alpha = 0.18f)
                        Box(
                            modifier = Modifier
                                .width(dotWidth)
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }

                val isLastPage = currentPage == pages.size - 1
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedVisibility(
                        visible = currentPage > 0,
                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.85f),
                        exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.85f)
                    ) {
                        val backMotion = rememberLiquidGlassButtonMotion(
                            pressLift = 4.dp,
                            maxTravel = 12.dp,
                            stretchAmount = 0.08f,
                            glowIntensity = 0.20f,
                        )
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .drawLiquidGlass(
                                    backdrop = ambientLayer,
                                    shape = { LiquidCapsule() },
                                    specular = if (LiquidGlass.supportsRefraction) null else {
                                        { glassFallbackSpecular(!isDark) }
                                    },
                                    depthShadow = {
                                        LiquidDepthShadow(
                                            radius = 14.dp,
                                            color = Color.Black.copy(alpha = if (isDark) 0.34f else 0.09f)
                                        )
                                    },
                                    layerBlock = { with(backMotion) { applyTransform() } },
                                    effects = {
                                        applyRegularGlass(
                                            density = density,
                                            isLightTheme = !isDark,
                                            tint = if (isDark) Color(0xFF1F1F24) else Color.White,
                                            tintAmount = if (isDark) 0.56f else 0.74f,
                                            frostDp = 16.dp,
                                            refractionHeightDp = 10.dp,
                                            refractionAmountDp = 16.dp,
                                            lightIntensity = if (isDark) 0.56f else 0.68f,
                                            rimWrap = 0.24f,
                                        )
                                    },
                                    onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                                        {
                                            drawRect(
                                                if (isDark) Color(0xFF1F1F24).copy(alpha = 0.80f)
                                                else Color.White.copy(alpha = 0.86f)
                                            )
                                        }
                                    }
                                )
                                .liquidGlassButtonHighlight(backMotion) { CircleShape }
                                .liquidGlassButtonInput(
                                    motion = backMotion,
                                    consumesDrag = true,
                                    contentDescription = "Previous page",
                                    onClick = {
                                        scope.launch {
                                            pagerState.animateScrollToPage((currentPage - 1).coerceAtLeast(0))
                                        }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    val ctaMotion = rememberLiquidGlassButtonMotion(
                        pressLift = 4.dp,
                        maxTravel = 14.dp,
                        stretchAmount = 0.07f,
                        glowIntensity = 0.26f,
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .drawLiquidGlass(
                                backdrop = ambientLayer,
                                shape = { LiquidCapsule() },
                                specular = if (LiquidGlass.supportsRefraction) null else {
                                    { glassFallbackSpecular(!isDark) }
                                },
                                depthShadow = {
                                    LiquidDepthShadow(
                                        radius = 18.dp,
                                        color = animatedAccent.copy(alpha = if (isDark) 0.42f else 0.30f)
                                    )
                                },
                                layerBlock = { with(ctaMotion) { applyTransform() } },
                                effects = {
                                    applyRegularGlass(
                                        density = density,
                                        isLightTheme = !isDark,
                                        tint = animatedAccent,
                                        tintAmount = if (isDark) 0.78f else 0.86f,
                                        frostDp = 12.dp,
                                        refractionHeightDp = 10.dp,
                                        refractionAmountDp = 18.dp,
                                        lightIntensity = 0.78f,
                                        rimWrap = 0.28f,
                                    )
                                },
                                onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                                    { drawRect(animatedAccent) }
                                }
                            )
                            .liquidGlassButtonHighlight(ctaMotion) { CircleShape }
                            .liquidGlassButtonInput(
                                motion = ctaMotion,
                                consumesDrag = true,
                                contentDescription = if (isLastPage) "Get Started" else "Next page",
                                onClick = {
                                    if (isLastPage) {
                                        finishOnboarding()
                                    } else {
                                        scope.launch {
                                            pagerState.animateScrollToPage(currentPage + 1)
                                        }
                                    }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AnimatedContent(
                                targetState = isLastPage,
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                                label = "onboarding_cta_text"
                            ) { last ->
                                Text(
                                    text = if (last) "Get Started" else "Continue",
                                    fontFamily = InterFontFamily,
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Icon(
                                imageVector = if (isLastPage) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingPageContent(
    page: OnboardingPage,
    isActive: Boolean,
    backdrop: LiquidGlassBackdrop,
    isDark: Boolean
) {
    val heroScale by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.88f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 320f),
        label = "onboarding_hero_scale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.35f,
        animationSpec = tween(260),
        label = "onboarding_content_alpha"
    )
    val floatTransition = rememberInfiniteTransition(label = "onboarding_hero_float")
    val floatY by floatTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_y"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .graphicsLayer { alpha = contentAlpha },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Floating frosted glass hero medallion
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .graphicsLayer {
                        scaleX = heroScale
                        scaleY = heroScale
                        translationY = floatY
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    page.accent.copy(alpha = if (isDark) 0.32f else 0.24f),
                                    Color.Transparent
                                )
                            ),
                            shape = CircleShape
                        )
                )
                OnboardingGlassSurface(
                    backdrop = backdrop,
                    isDark = isDark,
                    cornerRadius = 28.dp,
                    modifier = Modifier.size(76.dp),
                    tintColor = page.accent,
                    tintAmount = if (isDark) 0.24f else 0.16f
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = page.heroIcon,
                            contentDescription = null,
                            tint = page.accent,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Eyebrow badge
            Surface(
                shape = CircleShape,
                color = page.accent.copy(alpha = if (isDark) 0.20f else 0.13f),
                border = BorderStroke(0.75.dp, page.accent.copy(alpha = 0.36f))
            ) {
                Text(
                    text = page.badge,
                    fontFamily = InterFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.9.sp,
                    color = page.accent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = page.title,
                fontFamily = InterFontFamily,
                fontSize = 33.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.8).sp,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = page.description,
                fontFamily = InterFontFamily,
                fontSize = 14.5.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.Normal,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 6.dp)
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Page-specific rich glass preview card
            when (page.visualKind) {
                OnboardingVisualKind.SCHEDULE_PREVIEW -> {
                    OnboardingSchedulePreviewCard(
                        backdrop = backdrop,
                        isDark = isDark
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                OnboardingVisualKind.ATTENDANCE_PREVIEW -> {
                    OnboardingAttendancePreviewCard(
                        backdrop = backdrop,
                        isDark = isDark,
                        accent = page.accent
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                OnboardingVisualKind.FEATURE_LIST -> Unit
            }

            // Frosted glass feature summary card
            OnboardingGlassSurface(
                backdrop = backdrop,
                isDark = isDark,
                cornerRadius = 26.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    page.features.forEachIndexed { idx, row ->
                        if (idx > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 48.dp)
                                    .height(0.6.dp)
                                    .background(
                                        if (isDark) Color.White.copy(alpha = 0.09f)
                                        else Color.Black.copy(alpha = 0.07f)
                                    )
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(row.tint.copy(alpha = if (isDark) 0.22f else 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = row.icon,
                                    contentDescription = null,
                                    tint = row.tint,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.5.dp)
                            ) {
                                Text(
                                    text = row.title,
                                    fontFamily = InterFontFamily,
                                    fontSize = 14.sp,
                                    lineHeight = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = row.detail,
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingSchedulePreviewCard(
    backdrop: LiquidGlassBackdrop,
    isDark: Boolean
) {
    OnboardingGlassSurface(
        backdrop = backdrop,
        isDark = isDark,
        cornerRadius = 26.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MiniPreviewClassRow("09:00", "CS-201", "Data Structures • B-204", "Present", Color(0xFF0A84FF), Color(0xFF30D158), isDark)
            MiniPreviewClassRow("10:00", "MATH-204", "Linear Algebra • A-102", "LIVE", Color(0xFF5E5CE6), Color(0xFF00C7BE), isDark)
            MiniPreviewClassRow("FRI", "HOLIDAY", "Academic Break • Classes Paused", "Off", Color(0xFF30D158), Color(0xFF30D158), isDark)
        }
    }
}

@Composable
private fun MiniPreviewClassRow(
    time: String,
    code: String,
    title: String,
    badge: String,
    stripe: Color,
    badgeColor: Color,
    isDark: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isDark) Color.White.copy(alpha = 0.055f)
                else Color.Black.copy(alpha = 0.035f)
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = time,
            fontFamily = InterFontFamily,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            modifier = Modifier.width(42.dp)
        )
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(28.dp)
                .clip(CircleShape)
                .background(stripe)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = code,
                fontFamily = InterFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = stripe
            )
            Text(
                text = title,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            shape = CircleShape,
            color = badgeColor.copy(alpha = if (isDark) 0.22f else 0.14f)
        ) {
            Text(
                text = badge,
                fontFamily = InterFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = badgeColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun OnboardingAttendancePreviewCard(
    backdrop: LiquidGlassBackdrop,
    isDark: Boolean,
    accent: Color
) {
    OnboardingGlassSurface(
        backdrop = backdrop,
        isDark = isDark,
        cornerRadius = 26.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AttendanceProgressRing(
                percentage = 82,
                totalClasses = 17,
                targetGoal = 75,
                size = 64.dp,
                strokeWidth = 6.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "CS-201 • Target 75%",
                        fontFamily = InterFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF30D158).copy(alpha = if (isDark) 0.22f else 0.14f)
                    ) {
                        Text(
                            text = "Safe +3",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF30D158),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "14 attended • 3 missed • 17 held",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary
                )
                Text(
                    text = "Instant forecasts adjust every time you mark a class.",
                    fontFamily = InterFontFamily,
                    fontSize = 11.5.sp,
                    color = accent
                )
            }
        }
    }
}

@Composable
private fun OnboardingGlassSurface(
    backdrop: LiquidGlassBackdrop,
    isDark: Boolean,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    tintColor: Color = if (isDark) Color(0xFF1F1F24) else Color.White,
    tintAmount: Float = if (isDark) 0.54f else 0.72f,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val shape = remember(cornerRadius) {
        LiquidRoundedRectangle(cornerRadius, LiquidRoundedCornerStyle.Continuous)
    }
    Box(
        modifier = modifier.drawLiquidGlass(
            backdrop = backdrop,
            shape = { shape },
            specular = if (LiquidGlass.supportsRefraction) null else {
                { glassFallbackSpecular(!isDark) }
            },
            depthShadow = {
                LiquidDepthShadow(
                    radius = 18.dp,
                    color = Color.Black.copy(alpha = if (isDark) 0.34f else 0.08f)
                )
            },
            effects = {
                applyRegularGlass(
                    density = density,
                    isLightTheme = !isDark,
                    tint = tintColor,
                    tintAmount = tintAmount,
                    frostDp = 18.dp,
                    refractionHeightDp = 10.dp,
                    refractionAmountDp = 18.dp,
                    lightIntensity = if (isDark) 0.56f else 0.66f,
                    rimWrap = 0.24f,
                )
            },
            onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                {
                    drawRect(
                        if (isDark) tintColor.copy(alpha = 0.74f)
                        else Color.White.copy(alpha = 0.84f)
                    )
                }
            }
        ),
        content = { content() }
    )
}
