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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.anish18.classflow.core.designsystem.components.CupertinoTopAppBar
import com.anish18.classflow.core.designsystem.components.rememberScrollEdgeProgress
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.glass.backdrop.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalHazeState
import com.anish18.classflow.features.settings.IosSettingDivider
import com.anish18.classflow.features.settings.LiquidSettingSectionCard
import com.anish18.classflow.features.settings.SettingSectionHeader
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hazeState = remember { HazeState() }
    val isDark = ThemeState.isDark

    val versionName = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "1.0.0"
    }

    // Decode App Icon off the main thread and cache per context
    val appIconBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, key1 = context) {
        value = withContext(Dispatchers.IO) {
            try {
                val drawable = context.packageManager.getApplicationIcon(context.packageName)
                val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth.coerceAtMost(512) else 256
                val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight.coerceAtMost(512) else 256
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                bitmap.asImageBitmap()
            } catch (_: Exception) {
                null
            }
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
                        val currentIcon = appIconBitmap
                        if (currentIcon != null) {
                            Image(
                                bitmap = currentIcon,
                                contentDescription = "ClassFlow Logo",
                                modifier = Modifier
                                    .size(66.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(
                                        1.dp,
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.White.copy(alpha = 0.36f),
                                                Color.White.copy(alpha = 0.10f)
                                            )
                                        ),
                                        RoundedCornerShape(18.dp)
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        role = Role.Button
                                    ) {
                                        logoTapCount++
                                        if (logoTapCount >= 5) {
                                            toastMessage = "ClassFlow Build v$versionName • SQLite Engine"
                                            logoTapCount = 0
                                        }
                                    }
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(66.dp)
                                    .clip(RoundedCornerShape(18.dp))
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
                        text = "v$versionName • Release Build",
                        onClick = {
                            toastMessage = "ClassFlow v$versionName • Local SQLite Build"
                        }
                    )
                }

                // 2. Resources Section (grouped Settings-style card)
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingSectionHeader("Resources")
                    LiquidSettingSectionCard {
                        AboutGroupedLinkRow(
                            icon = Icons.Default.Code,
                            iconBgColor = Color(0xFF9E59F2),
                            title = "Source Code & Docs",
                            subtitle = "github.com/anish0509/ClassFlow",
                            onClick = { openUrlHelper(context, "https://github.com/anish0509/ClassFlow") }
                        )
                    }
                }

                // 3. Developer & Contact Section (single unified grouped card)
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingSectionHeader("Developer & Contact")
                    LiquidSettingSectionCard {
                        AboutGroupedLinkRow(
                            icon = Icons.Default.Person,
                            iconBgColor = Color(0xFF0A84FF),
                            title = "Anish Kumar",
                            subtitle = "Creator of ClassFlow",
                            onClick = { openUrlHelper(context, "https://github.com/anish0509") }
                        )
                        IosSettingDivider()
                        AboutGroupedLinkRow(
                            icon = Icons.Default.AlternateEmail,
                            iconBgColor = Color(0xFFFF375F),
                            title = "Instagram",
                            subtitle = "@anish.___18__",
                            onClick = { openUrlHelper(context, "https://www.instagram.com/anish.___18__") }
                        )
                        IosSettingDivider()
                        AboutGroupedLinkRow(
                            icon = Icons.Default.Business,
                            iconBgColor = Color(0xFF0A66C2),
                            title = "LinkedIn",
                            subtitle = "anish-kumar-94331a324",
                            onClick = { openUrlHelper(context, "https://www.linkedin.com/in/anish-kumar-94331a324") }
                        )
                        IosSettingDivider()
                        AboutGroupedLinkRow(
                            icon = Icons.Default.Mail,
                            iconBgColor = Color(0xFFFF9F0A),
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
                }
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
 * Clean iOS Settings-style row inside a grouped LiquidSettingSectionCard.
 */
@Composable
private fun AboutGroupedLinkRow(
    icon: ImageVector,
    iconBgColor: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = ThemeState.isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressBg = if (isPressed) {
        if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(pressBg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(iconBgColor.copy(alpha = 0.88f), iconBgColor)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Normal,
                color = TextSecondary
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            tint = TextSecondary.copy(alpha = 0.50f),
            modifier = Modifier.size(15.dp)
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
