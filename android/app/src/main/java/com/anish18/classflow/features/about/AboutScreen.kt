package com.anish18.classflow.features.about

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import androidx.hilt.navigation.compose.hiltViewModel
import com.anish18.classflow.features.settings.SettingsViewModel
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.lerp
import com.anish18.classflow.core.designsystem.components.CupertinoTopAppBar
import com.anish18.classflow.core.designsystem.components.rememberScrollEdgeProgress
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalHazeState
import com.anish18.classflow.core.designsystem.components.liquidGlassButtonInput
import com.anish18.classflow.core.designsystem.components.rememberLiquidGlassButtonMotion
import com.anish18.classflow.core.designsystem.theme.*
import com.anish18.classflow.core.designsystem.glass.backdrop.Backdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.interaction.InteractiveHighlight
import com.anish18.classflow.core.designsystem.glass.backdrop.drawBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.blur
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.lens
import com.anish18.classflow.core.designsystem.glass.backdrop.effects.vibrancy
import com.anish18.classflow.core.designsystem.glass.backdrop.highlight.Highlight
import com.anish18.classflow.core.designsystem.glass.shapes.Capsule
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val hazeState = remember { HazeState() }
    val isDark = ThemeState.isDark
    val semesters by settingsViewModel.semesters.collectAsState()
    val courses by settingsViewModel.courses.collectAsState()
    val classes by settingsViewModel.classes.collectAsState()
    val tasks by settingsViewModel.tasks.collectAsState()
    val exams by settingsViewModel.exams.collectAsState()

    // Load App Icon safely as Bitmap to support Adaptive Icons without Compose crashes
    val appIconBitmap = remember(context) {
        try {
            val drawable = context.packageManager.getApplicationIcon(context.packageName)
            val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 512
            val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 512
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }

    var logoTapCount by remember { mutableStateOf(0) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val scrollState = rememberScrollState()
    val scrollEdgeProgress = rememberScrollEdgeProgress(scrollState)
    val screenBackdrop = LocalBackdrop.current
    val contentBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = rememberCombinedBackdrop(screenBackdrop, contentBackdrop)

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            kotlinx.coroutines.delay(2200)
            toastMessage = null
        }
    }

    CompositionLocalProvider(LocalHazeState provides hazeState) {
        Box(
            modifier = modifier.fillMaxSize()
        ) {
            // Scrollable proportioned container with status bar clearance
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(contentBackdrop)
                    .verticalScroll(scrollState)
                    .haze(hazeState)
                    .padding(
                        top = statusBarHeight + 58.dp,
                        bottom = 32.dp,
                        start = 16.dp,
                        end = 16.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. App Identity Header
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(76.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Ambient glow aura
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            NeonBlue.copy(alpha = 0.35f),
                                            NeonPurple.copy(alpha = 0.18f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        if (appIconBitmap != null) {
                            Image(
                                bitmap = appIconBitmap,
                                contentDescription = "ClassFlow Logo",
                                modifier = Modifier
                                    .size(66.dp)
                                    .clip(RoundedCornerShape(26.dp))
                                    .border(
                                        1.dp,
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.White.copy(alpha = 0.40f),
                                                Color.White.copy(alpha = 0.10f)
                                            )
                                        ),
                                        RoundedCornerShape(26.dp)
                                    )
                                    .clickable(
                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        logoTapCount++
                                        if (logoTapCount >= 5) {
                                            toastMessage = "ClassFlow Build v2.5.9 • SQLite Engine"
                                            logoTapCount = 0
                                        }
                                    }
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(66.dp)
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(WaterBlue, NeonPurple)
                                        )
                                    )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "ClassFlow",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) Color.White else Color.Black
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Status Version Pill with Liquid Glass Physics
                    AboutVersionPill(
                        text = "v2.5.9 • Release Build",
                        onClick = {
                            toastMessage = "ClassFlow v2.5.9 • Local SQLite Build"
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Local Statistics Strip matching iOS About page
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDark) Color.White.copy(alpha = 0.065f) else Color.White,
                        border = BorderStroke(
                            0.75.dp,
                            if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                AboutStatColumn(
                                    if (semesters.size == 1) "Semester" else "Semesters",
                                    "${semesters.size}",
                                    WaterBlue
                                )
                            }
                            HorizontalDivider(
                                modifier = Modifier.width(0.5.dp).height(26.dp),
                                color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
                            )
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                AboutStatColumn(
                                    if (courses.size == 1) "Course" else "Courses",
                                    "${courses.size}",
                                    NeonPurple
                                )
                            }
                            HorizontalDivider(
                                modifier = Modifier.width(0.5.dp).height(26.dp),
                                color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
                            )
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                AboutStatColumn(
                                    if (classes.size == 1) "Class" else "Classes",
                                    "${classes.size}",
                                    NeonGreen
                                )
                            }
                            HorizontalDivider(
                                modifier = Modifier.width(0.5.dp).height(26.dp),
                                color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
                            )
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                val deadlineTotal = tasks.size + exams.size
                                AboutStatColumn(
                                    if (deadlineTotal == 1) "Deadline" else "Deadlines",
                                    "$deadlineTotal",
                                    NeonOrange
                                )
                            }
                        }
                    }
                }

                // 2. Resources Section
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Resources",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary,
                        modifier = Modifier.padding(start = 4.dp, bottom = 1.dp)
                    )

                    AboutCapsuleLiquidButton(
                        icon = Icons.Default.Language,
                        iconTint = WaterBlue,
                        title = "Official Website",
                        subtitle = "anish0509.github.io/ClassFlow",
                        onClick = { openUrlHelper(context, "https://anish0509.github.io/ClassFlow") }
                    )

                    AboutCapsuleLiquidButton(
                        icon = Icons.Default.Code,
                        iconTint = NeonPurple,
                        title = "Source Code & Docs",
                        subtitle = "github.com/anish0509/ClassFlow",
                        onClick = { openUrlHelper(context, "https://github.com/anish0509/ClassFlow") }
                    )
                }

                // 3. Developer & Contact Section
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Developer & Contact",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary,
                        modifier = Modifier.padding(start = 4.dp, bottom = 1.dp)
                    )

                    AboutCapsuleLiquidButton(
                        icon = Icons.Default.Person,
                        iconTint = NeonBlue,
                        title = "Anish Kumar",
                        subtitle = "Creator of ClassFlow",
                        onClick = { openUrlHelper(context, "https://github.com/anish0509") }
                    )

                    AboutCapsuleLiquidButton(
                        icon = Icons.Default.AlternateEmail,
                        iconTint = NeonPink,
                        title = "Instagram",
                        subtitle = "@anish.___18__",
                        onClick = { openUrlHelper(context, "https://www.instagram.com/anish.___18__?igsh=MXBmdGowbDFjdjV0cQ==") }
                    )

                    AboutCapsuleLiquidButton(
                        icon = Icons.Default.Business,
                        iconTint = WaterBlue,
                        title = "LinkedIn",
                        subtitle = "anish-kumar-94331a324",
                        onClick = { openUrlHelper(context, "https://www.linkedin.com/in/anish-kumar-94331a324?utm_source=share_via&utm_content=profile&utm_medium=member_android") }
                    )

                    AboutCapsuleLiquidButton(
                        icon = Icons.Default.Mail,
                        iconTint = NeonOrange,
                        title = "Email",
                        subtitle = "anish.kmr0509@gmail.com",
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:anish.kmr0509@gmail.com")
                                    putExtra(Intent.EXTRA_SUBJECT, "ClassFlow Feedback")
                                }
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("ClassFlow Email", "anish.kmr0509@gmail.com"))
                                toastMessage = "Copied anish.kmr0509@gmail.com"
                            }
                        }
                    )
                }

                // 4. Local SQLite Storage Footer matching iOS AboutSettingsView
                Text(
                    text = "ClassFlow stores your timetable, attendance logs, tasks, exams, and semester data 100% locally in SQLite.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            // Floating In-App Toast Pill matching iOS AboutSettingsView
            AnimatedVisibility(
                visible = toastMessage != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp)
            ) {
                toastMessage?.let { msg ->
                    Surface(
                        shape = CircleShape,
                        color = if (isDark) Color(0xFF23252C).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.95f),
                        border = BorderStroke(
                            0.75.dp,
                            if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
                        ),
                        shadowElevation = 6.dp
                    ) {
                        Text(
                            text = msg,
                            color = TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            // Top Header overlay matching iOS AboutView
            CupertinoTopAppBar(
                title = "About ClassFlow",
                scrollEdgeProgress = scrollEdgeProgress,
                onBack = onBack,
                backdrop = combinedBackdrop,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}

/**
 * Authentic Surface Liquid Glass Capsule Button with interactive physics,
 * hold-and-drag gestures, lens refraction, and specular highlight.
 */
@Composable
private fun AboutCapsuleLiquidButton(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current
) {
    val isDark = ThemeState.isDark
    val cardShape = remember { RoundedCornerShape(20.dp) }
    val buttonMotion = rememberLiquidGlassButtonMotion(
        pressLift = 4.dp,
        maxTravel = 12.dp,
        dragResponse = 0.24f,
        stretchAmount = 0.055f,
        glowIntensity = 0.18f,
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .drawBackdrop(
                backdrop = backdrop,
                shape = { com.anish18.classflow.core.designsystem.glass.shapes.RoundedRectangle(20.dp) },
                effects = {
                    vibrancy()
                    blur(2f.dp.toPx())
                    lens(12f.dp.toPx(), 24f.dp.toPx())
                },
                highlight = { null },
                layerBlock = {
                    with(buttonMotion) { applyTransform() }
                },
                onDrawSurface = {
                    if (isDark) {
                        drawRect(Color.White.copy(alpha = 0.065f))
                        drawRect(iconTint.copy(alpha = 0.04f))
                    } else {
                        drawRect(Color.White)
                        drawRect(iconTint.copy(alpha = 0.03f))
                    }
                }
            )
            .border(
                0.75.dp,
                if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f),
                cardShape
            )
            .clip(cardShape)
            .then(buttonMotion.highlightModifier { cardShape })
            .liquidGlassButtonInput(
                motion = buttonMotion,
                consumesDrag = false,
                contentDescription = title,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = if (isDark) 0.18f else 0.14f))
                .border(0.6.dp, iconTint.copy(alpha = 0.28f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                color = TextSecondary
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            tint = TextSecondary.copy(alpha = 0.7f),
            modifier = Modifier.size(14.dp)
        )
    }
}

/**
 * Surface Liquid Glass Version Pill with tap & drag physics
 */
@Composable
private fun AboutVersionPill(
    text: String,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalBackdrop.current
) {
    val isDark = ThemeState.isDark
    val animationScope = rememberCoroutineScope()
    val interactiveHighlight = remember(animationScope) {
        InteractiveHighlight(animationScope = animationScope)
    }

    Row(
        modifier = modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = { Capsule() },
                effects = {
                    vibrancy()
                    blur(2f.dp.toPx())
                    lens(10f.dp.toPx(), 20f.dp.toPx())
                },
                highlight = { Highlight.Plain },
                layerBlock = {
                    val width = size.width
                    val height = size.height

                    val progress = interactiveHighlight.pressProgress
                    val scale = lerp(1f, 1f + 3f.dp.toPx() / size.height, progress)

                    val maxOffset = size.minDimension
                    val initialDerivative = 0.05f
                    val offset = interactiveHighlight.offset
                    translationX = maxOffset * tanh(initialDerivative * offset.x / maxOffset)
                    translationY = maxOffset * tanh(initialDerivative * offset.y / maxOffset)

                    val maxDragScale = 3f.dp.toPx() / size.height
                    val offsetAngle = atan2(offset.y, offset.x)
                    scaleX = scale + maxDragScale * abs(cos(offsetAngle) * offset.x / size.maxDimension) * (width / height).fastCoerceAtMost(1f)
                    scaleY = scale + maxDragScale * abs(sin(offsetAngle) * offset.y / size.maxDimension) * (height / width).fastCoerceAtMost(1f)
                },
                onDrawSurface = {
                    drawRect(Color(0xFF30D158).copy(alpha = if (isDark) 0.07f else 0.05f))
                    drawRect(if (isDark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.03f))
                }
            )
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .then(interactiveHighlight.modifier)
            .then(interactiveHighlight.gestureModifier)
            .padding(horizontal = 12.dp, vertical = 4.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.5.dp)
                .clip(CircleShape)
                .background(Color(0xFF30D158))
        )
        Text(
            text = text,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimary
        )
    }
}

private fun openUrlHelper(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "Could not open link", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun AboutStatColumn(
    label: String,
    value: String,
    tint: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = tint,
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
        )
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondary
        )
    }
}
