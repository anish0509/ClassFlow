package com.anish18.classflow.features.assistant

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import android.graphics.BitmapFactory
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick as semanticOnClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.Regular
import com.adamglin.phosphoricons.fill.*
import com.adamglin.phosphoricons.regular.*
import com.anish18.classflow.core.ai.*
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.designsystem.components.LocalBackdrop
import com.anish18.classflow.core.designsystem.components.LocalLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.components.liquidGlassButtonInput
import com.anish18.classflow.core.designsystem.components.rememberLiquidGlassButtonMotion
import com.anish18.classflow.core.designsystem.components.toLiquidGlassBackdrop
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyIos27FloatingChromeGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.ios27FallbackSpecular
import com.anish18.classflow.core.designsystem.glass.agsl.effects.ios27FallbackSurfaceColor
import com.anish18.classflow.core.designsystem.glass.agsl.effects.ios27FloatingChromeDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.theme.*
import com.anish18.classflow.features.settings.GeminiSettingsDialog
import kotlinx.coroutines.launch
import java.util.*


@Composable
private fun Modifier.iosSpringClickable(
    enabled: Boolean = true,
    hapticType: HapticFeedbackType = HapticFeedbackType.TextHandleMove,
    targetScale: Float = 0.93f,
    onClick: () -> Unit
): Modifier {
    val haptic = LocalHapticFeedback.current
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) targetScale else 1.0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 550f),
        label = "ios_spring_scale"
    )

    return this
        .semantics(mergeDescendants = false) {
            role = Role.Button
            if (!enabled) {
                disabled()
            } else {
                semanticOnClick {
                    haptic.performHapticFeedback(hapticType)
                    onClick()
                    true
                }
            }
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enabled) {
            if (enabled) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        tryAwaitRelease()
                        isPressed = false
                    },
                    onTap = {
                        haptic.performHapticFeedback(hapticType)
                        onClick()
                    }
                )
            }
        }
}

@Composable
fun FlowAiScreen(
    viewModel: FlowAiViewModel = hiltViewModel(),
    onClose: (() -> Unit)? = null,
    onNavigateToTab: ((String) -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val currentApiKey by viewModel.geminiApiKey.collectAsStateWithLifecycle()
    val currentModel by viewModel.geminiModel.collectAsStateWithLifecycle()

    // Auto-scroll to bottom on new messages
    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.size - 1)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {

        Column(modifier = Modifier.fillMaxSize()) {
            // ── Header + Status Strip matching iOS FlowAiView ─────────────────
            FlowAiHeader(
                isGeminiActive = uiState.isGeminiActive,
                geminiModel = uiState.geminiModel,
                onConfigureGemini = viewModel::openGeminiDialog,
                onResetChat = viewModel::clearHistory,
                onClose = onClose
            )

            val cardActions = remember(viewModel, onNavigateToTab) {
                FlowAiCardActions(
                    onMarkSessionAttendance = viewModel::markSessionAttendanceFromCard,
                    onCompleteTask = viewModel::completeTaskFromCard,
                    onCompleteExam = viewModel::completeExamFromCard,
                    onRemoveHoliday = viewModel::removeHolidayFromCard,
                    onUndoAction = viewModel::undoLastActionFromCard,
                    onGenerateRevisionPlan = viewModel::generateRevisionPlanFromCard,
                    onToggleSyllabusTopic = viewModel::toggleSyllabusTopicFromCard,
                    onConfirmPendingAction = viewModel::confirmPendingActionFromCard,
                    onCancelPendingAction = viewModel::cancelPendingActionFromCard,
                    onNavigateToTab = { tab ->
                        onNavigateToTab?.invoke(tab)
                    },
                    onRetryQuery = viewModel::retryQuery
                )
            }

            // ── Messages ──────────────────────────────────────────────────────
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp,
                    top = 14.dp, bottom = 10.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(
                    items = uiState.messages,
                    key = { it.id }
                ) { message ->
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(220)) + slideInVertically(
                            initialOffsetY = { it / 4 },
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 360f)
                        )
                    ) {
                        ChatBubble(message = message, cardActions = cardActions)
                    }
                }

                // Typing indicator matching iOS FlowAiView
                if (uiState.isLoading) {
                    item {
                        TypingIndicator()
                    }
                }
            }

            // ── Horizontal Quick Suggestion Chips Bar above composer ──────────
            val dynamicSuggestions = uiState.messages
                .lastOrNull { it.role == ChatMessage.Role.ASSISTANT }
                ?.suggestions
                .orEmpty()
            QuickChipsBar(
                isGeminiActive = uiState.isGeminiActive,
                proactiveChips = uiState.proactiveChips,
                dynamicChips = dynamicSuggestions,
                enabled = !uiState.isLoading,
                onChipClick = { chip ->
                    viewModel.onSuggestionClick(chip)
                    scope.launch {
                        kotlinx.coroutines.delay(100)
                        if (uiState.messages.isNotEmpty()) {
                            listState.animateScrollToItem(uiState.messages.size)
                        }
                    }
                }
            )

            // ── iOS Bottom Composer Dock ──────────────────────────────────────
            ChatInputBar(
                text = uiState.inputText,
                selectedImage = uiState.selectedImage,
                attachedDocumentName = uiState.attachedDocumentName,
                attachedPageCount = if (uiState.selectedImage != null) 1 + uiState.selectedExtraImages.size else 0,
                onTextChange = viewModel::onInputChange,
                onImageSelected = viewModel::onImageSelected,
                onDocumentSelected = viewModel::onDocumentAttached,
                onClearImage = viewModel::onClearImage,
                onVoiceResult = viewModel::onVoiceInput,
                onSend = {
                    viewModel.sendMessage()
                    scope.launch {
                        kotlinx.coroutines.delay(100)
                        if (uiState.messages.isNotEmpty()) {
                            listState.animateScrollToItem(uiState.messages.size)
                        }
                    }
                },
                onStopGeneration = viewModel::stopGeneration,
                isLoading = uiState.isLoading
            )
        }

        // ── Gemini Settings Dialog ────────────────────────────────────────────
        GeminiSettingsDialog(
            visible = uiState.showGeminiDialog,
            currentKey = currentApiKey,
            currentModel = currentModel,
            onTestConnection = viewModel::testGeminiConnection,
            onSave = { key, model ->
                viewModel.setGeminiApiKey(key)
                viewModel.setGeminiModel(model)
            },
            onDismiss = viewModel::dismissGeminiDialog
        )
    }
}

// ── Header (Apple Intelligence Siri Liquid Header) ─────────────────────────────

@Composable
private fun FlowAiHeader(
    isGeminiActive: Boolean,
    geminiModel: String,
    onConfigureGemini: () -> Unit,
    onResetChat: () -> Unit,
    onClose: (() -> Unit)? = null
) {
    val isDark = ThemeState.isDark
    val density = LocalDensity.current
    val backdrop = LocalBackdrop.current
    val liquidBackdrop = LocalLiquidGlassBackdrop.current ?: remember(backdrop) {
        backdrop.toLiquidGlassBackdrop()
    }
    val greenTint = if (isDark) Color(0xFF30D158) else Color(0xFF34C759)
    val purpleTint = if (isDark) Color(0xFFBF5AF2) else Color(0xFFAF52DE)
    val keyTint = if (isGeminiActive) greenTint else purpleTint

    val keyPillMotion = rememberLiquidGlassButtonMotion(
        pressLift = 3.5.dp,
        maxTravel = 11.dp,
        dragResponse = 0.26f,
        stretchAmount = 0.08f,
        glowIntensity = 0.20f,
    )
    val rightPillMotion = rememberLiquidGlassButtonMotion(
        pressLift = 3.5.dp,
        maxTravel = 11.dp,
        dragResponse = 0.26f,
        stretchAmount = 0.075f,
        glowIntensity = 0.20f,
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        // Inline iOS Navigation Bar: [🔑 Setup/Gemini] | Flow AI | [↻  Done]
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Left: Key / Setup Floating Chrome glass pill
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .height(38.dp)
                    .drawLiquidGlass(
                        backdrop = liquidBackdrop,
                        shape = { LiquidCapsule() },
                        specular = if (LiquidGlass.supportsRefraction) null else {
                            { ios27FallbackSpecular(!isDark) }
                        },
                        depthShadow = { ios27FloatingChromeDepthShadow(!isDark) },
                        layerBlock = {
                            with(keyPillMotion) { applyTransform() }
                        },
                        effects = {
                            applyIos27FloatingChromeGlass(
                                density = density,
                                isLightTheme = !isDark,
                            )
                        },
                        onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                            { drawRect(ios27FallbackSurfaceColor(!isDark)) }
                        }
                    )
                    .then(keyPillMotion.highlightModifier { CircleShape })
                    .liquidGlassButtonInput(
                        motion = keyPillMotion,
                        consumesDrag = true,
                        contentDescription = "Gemini Key Setup",
                        onClick = onConfigureGemini
                    )
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = keyTint,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isGeminiActive) "Gemini" else "Setup",
                        color = keyTint,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = InterFontFamily
                    )
                }
            }

            // Center: Flow AI inline title
            Text(
                text = "Flow AI",
                color = TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
                modifier = Modifier.align(Alignment.Center)
            )

            // Right: Fused Floating Chrome capsule [ ↻   Done ] matching iOS ToolbarItemGroup
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .height(38.dp)
                    .drawLiquidGlass(
                        backdrop = liquidBackdrop,
                        shape = { LiquidCapsule() },
                        specular = if (LiquidGlass.supportsRefraction) null else {
                            { ios27FallbackSpecular(!isDark) }
                        },
                        depthShadow = { ios27FloatingChromeDepthShadow(!isDark) },
                        layerBlock = {
                            with(rightPillMotion) { applyTransform() }
                        },
                        effects = {
                            applyIos27FloatingChromeGlass(
                                density = density,
                                isLightTheme = !isDark,
                            )
                        },
                        onDrawSurface = if (LiquidGlass.supportsRefraction) null else {
                            { drawRect(ios27FallbackSurfaceColor(!isDark)) }
                        }
                    )
                    .then(rightPillMotion.highlightModifier { CircleShape })
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .iosSpringClickable(targetScale = 0.88f) { onResetChat() }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "New Chat",
                        tint = TextPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                }

                if (onClose != null) {
                    Box(
                        modifier = Modifier
                            .iosSpringClickable(targetScale = 0.90f) { onClose() }
                            .padding(start = 4.dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Done",
                            color = TextPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = InterFontFamily
                        )
                    }
                }
            }
        }

        // Single Grouped Status Banner directly below navbar matching iOS FlowAiView.swift
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isDark) Color(0xFF161618) else Color(0xFFE9E9EE))
                .iosSpringClickable(targetScale = 0.99f) { onConfigureGemini() }
                .padding(horizontal = 16.dp, vertical = 7.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isGeminiActive) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(greenTint)
                )
                Text(
                    text = "Connected • $geminiModel",
                    color = TextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Change",
                    color = WaterBlue,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Icon(
                    imageVector = PhosphorIcons.Fill.Sparkle,
                    contentDescription = null,
                    tint = purpleTint,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "Offline assistant active • Add a Gemini key for AI reasoning",
                    color = TextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Setup Key",
                    color = purpleTint,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// ── Chat Bubble (iOS FlowAiView 1:1 Bubbles) ───────────────────────────────────

private data class FlowAiCardActions(
    val onMarkSessionAttendance: (classId: String, courseId: String, dateStr: String, status: String) -> Unit,
    val onCompleteTask: (taskId: String) -> Unit,
    val onCompleteExam: (examId: Long) -> Unit,
    val onRemoveHoliday: (holidayId: String) -> Unit,
    val onUndoAction: () -> Unit,
    val onGenerateRevisionPlan: (courseName: String, examTitle: String?) -> Unit,
    val onToggleSyllabusTopic: (topicId: String) -> Unit,
    val onConfirmPendingAction: (confirmationId: String) -> Unit = {},
    val onCancelPendingAction: (confirmationId: String) -> Unit = {},
    val onNavigateToTab: (tab: String) -> Unit,
    val onRetryQuery: (String) -> Unit
)

@Composable
private fun ChatBubble(
    message: ChatMessage,
    cardActions: FlowAiCardActions
) {
    val isUser = message.role == ChatMessage.Role.USER
    val isDark = ThemeState.isDark

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            // User Bubble — iOS Blue Pill matching FlowAiView.swift
            val userBubbleShape = RoundedCornerShape(18.dp)
            Box(
                modifier = Modifier
                    .padding(start = 48.dp)
                    .clip(userBubbleShape)
                    .background(WaterBlue)
            ) {
                Text(
                    text = message.text,
                    color = Color.White,
                    fontSize = 15.sp,
                    lineHeight = 20.5.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        } else {
            // Assistant Bubble — iOS Liquid Glass Card Bubble matching FlowAiView.swift
            val cleanRaw = message.text
                .replace(Regex("""^⚡\s*\*[^*]+\*:\s*\n+"""), "")
                .replace(Regex("""^⚡\s*Flow AI.*?\n+"""), "")
                .trim()

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (cleanRaw.isNotBlank()) {
                    val formattedText = cleanRaw.replace(Regex("(?m)^[*-]\\s+"), "• ")
                    val annotated = buildMarkdownAnnotatedString(formattedText)
                    val assistantShape = RoundedCornerShape(18.dp)

                    Box(
                        modifier = Modifier
                            .padding(end = 32.dp)
                            .clip(assistantShape)
                            .background(
                                if (isDark) Color(0xFF1C1C1E).copy(alpha = 0.88f)
                                else Color.White
                            )
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (isDark) 0.08f else 0.35f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .border(
                                width = 0.7.dp,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        if (isDark) Color.White.copy(alpha = 0.22f) else Color.White,
                                        if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.08f)
                                    )
                                ),
                                shape = assistantShape
                            )
                    ) {
                        SelectionContainer {
                            Text(
                                text = annotated,
                                color = TextPrimary,
                                fontSize = 15.sp,
                                lineHeight = 21.sp,
                                fontWeight = FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                // Action card below the bubble (when local tools return rich widgets)
                message.actionCard?.let { card ->
                    ActionCardView(
                        card = card,
                        retryQuery = message.retryQuery,
                        cardActions = cardActions
                    )
                }
            }
        }
    }
}

private val MarkdownHeadingRegex = Regex("""(?m)^#{1,4}\s+(.+)$""")
private val MarkdownSpanRegex = Regex("""\*\*(.+?)\*\*|~~(.+?)~~|`([^`]+)`|\*([^*\n]+)\*""")

private fun buildMarkdownAnnotatedString(raw: String): androidx.compose.ui.text.AnnotatedString {
    val lines = raw.lines()
    val builder = androidx.compose.ui.text.AnnotatedString.Builder()
    lines.forEachIndexed { lineIdx, line ->
        val headingMatch = MarkdownHeadingRegex.matchEntire(line.trimStart())
        if (headingMatch != null) {
            builder.pushStyle(
                androidx.compose.ui.text.SpanStyle(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp
                )
            )
            appendStyledInlineMarkdown(builder, headingMatch.groupValues[1])
            builder.pop()
        } else {
            appendStyledInlineMarkdown(builder, line)
        }
        if (lineIdx < lines.lastIndex) builder.append("\n")
    }
    return builder.toAnnotatedString()
}

private fun appendStyledInlineMarkdown(
    builder: androidx.compose.ui.text.AnnotatedString.Builder,
    text: String
) {
    var lastIndex = 0
    for (match in MarkdownSpanRegex.findAll(text)) {
        if (match.range.first > lastIndex) {
            builder.append(text.substring(lastIndex, match.range.first))
        }
        val boldContent = match.groups[1]?.value
        val strikeContent = match.groups[2]?.value
        val codeContent = match.groups[3]?.value
        val italicContent = match.groups[4]?.value
        when {
            boldContent != null -> {
                builder.pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
                builder.append(boldContent)
                builder.pop()
            }
            strikeContent != null -> {
                builder.pushStyle(
                    androidx.compose.ui.text.SpanStyle(
                        textDecoration = TextDecoration.LineThrough,
                        fontWeight = FontWeight.Normal
                    )
                )
                builder.append(strikeContent)
                builder.pop()
            }
            codeContent != null -> {
                builder.pushStyle(
                    androidx.compose.ui.text.SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.5.sp
                    )
                )
                builder.append(codeContent)
                builder.pop()
            }
            italicContent != null -> {
                builder.pushStyle(androidx.compose.ui.text.SpanStyle(fontStyle = FontStyle.Italic))
                builder.append(italicContent)
                builder.pop()
            }
        }
        lastIndex = match.range.last + 1
    }
    if (lastIndex < text.length) {
        builder.append(text.substring(lastIndex))
    }
}

@Composable
private fun QuickChipsBar(
    isGeminiActive: Boolean,
    proactiveChips: List<String>,
    dynamicChips: List<String>,
    enabled: Boolean,
    onChipClick: (String) -> Unit
) {
    val isDark = ThemeState.isDark
    val baseChips = remember(isGeminiActive, proactiveChips) {
        val defaults = if (isGeminiActive) {
            listOf("Daily briefing", "Today's schedule", "Exam readiness", "Analyze my week", "When am I free?", "Attendance status")
        } else {
            listOf("Setup Gemini", "Daily briefing", "Today's schedule", "Exam readiness", "Analyze my week", "Attendance status")
        }
        (proactiveChips + defaults).distinct()
    }
    val mergedChips = remember(dynamicChips, baseChips) {
        buildList {
            for (item in dynamicChips + baseChips) {
                if (item.isNotBlank() && !contains(item)) add(item)
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        mergedChips.forEach { chip ->
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isDark) Color(0xFF1C1C1E) else Color.White)
                    .border(
                        width = 0.65.dp,
                        color = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.09f),
                        shape = CircleShape
                    )
                    .iosSpringClickable(
                        enabled = enabled,
                        targetScale = 0.94f
                    ) {
                        onChipClick(chip)
                    }
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = chip,
                    color = if (enabled) TextPrimary else TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

// ── Action Card Views (Apple Siri Widgets) ───────────────────────────────────

@Composable
private fun ActionCardView(
    card: ActionCard,
    retryQuery: String?,
    cardActions: FlowAiCardActions
) {
    val isDark = ThemeState.isDark
    val borderBrush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (isDark) 0.18f else 0.65f),
            Color.White.copy(alpha = if (isDark) 0.05f else 0.18f)
        )
    )

    // Single luminous frosted Apple Siri Widget panel
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 12.dp,
                shape = RoundedCornerShape(22.dp),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.35f else 0.08f),
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.18f else 0.04f)
            )
            .clip(RoundedCornerShape(22.dp))
            .background(
                if (isDark) Color.White.copy(alpha = 0.06f)
                else Color.White.copy(alpha = 0.84f)
            )
            .border(1.dp, borderBrush, RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        // Specular top highlight shelf
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = if (isDark) 0.10f else 0.30f),
                        0.25f to Color.Transparent
                    )
                )
        )

        when (card) {
            is ActionCard.TodayScheduleCard -> TodayScheduleCardView(card, cardActions)
            is ActionCard.AttendanceCard -> AttendanceCardView(card)
            is ActionCard.TasksCard -> TasksCardView(card, cardActions)
            is ActionCard.ExamsCard -> ExamsCardView(card, cardActions)
            is ActionCard.FreeTimeCard -> FreeTimeCardView(card)
            is ActionCard.StatsCard -> StatsCardView(card)
            is ActionCard.ConfirmationCard -> ConfirmationCardView(card, cardActions)
            is ActionCard.PendingConfirmationCard -> PendingConfirmationCardView(card, cardActions)
            is ActionCard.ErrorCard -> ErrorCardView(card, retryQuery, cardActions)
            is ActionCard.WhatIfCard -> WhatIfCardView(card)
            is ActionCard.CancelledGapCard -> CancelledGapCardView(card, cardActions)
            is ActionCard.SwapClassesCard -> SwapClassesCardView(card, cardActions)
            is ActionCard.HolidayRangeCard -> HolidayRangeCardView(card, cardActions)
            is ActionCard.HolidaysCard -> HolidaysCardView(card, cardActions)
            is ActionCard.AppScopeCard -> AppScopeCardView(card)
            is ActionCard.AppGuidanceCard -> AppGuidanceCardView(card, cardActions)
            is ActionCard.ExamReadinessCard -> ExamReadinessCardView(card, cardActions)
            is ActionCard.WeeklyAuditCard -> WeeklyAuditCardView(card)
            is ActionCard.SyllabusStatusCard -> SyllabusStatusCardView(card, cardActions)
        }
    }
}

@Composable
private fun TodayScheduleCardView(
    card: ActionCard.TodayScheduleCard,
    cardActions: FlowAiCardActions
) {
    val holidayReason = card.holidayReason
    if (holidayReason != null) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🌴", fontSize = 20.sp)
            Column {
                Text(
                    text = "${card.dateLabel} • Academic Holiday",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = NeonGreen)
                )
                Text(
                    text = holidayReason,
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                )
            }
        }
        return
    }
    if (card.entries.isEmpty()) {
        Text(
            "No classes scheduled",
            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
        )
        return
    }

    val isDark = ThemeState.isDark
    val infiniteTransition = rememberInfiniteTransition(label = "schedule_pulse")
    val livePulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_pulse_alpha"
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Widget Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = PhosphorIcons.Regular.CalendarBlank,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = card.dateLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp
                    )
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (isDark) 0.08f else 0.40f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "${card.entries.size} session${if (card.entries.size > 1) "s" else ""}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextSecondary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.5.sp
                    )
                )
            }
        }

        // Clean borderless session items (NO NESTED BOXES!)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            card.entries.forEachIndexed { index, entry ->
                val entryColor = runCatching {
                    Color(android.graphics.Color.parseColor(entry.courseColor))
                }.getOrDefault(if (isDark) Color.White else Color.Black)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Glowing vertical course accent capsule
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(38.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(entryColor)
                    )

                    // Course info
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.courseName,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = when {
                                    entry.isCancelled -> TextSecondary.copy(alpha = 0.5f)
                                    entry.isPast -> TextSecondary
                                    else -> TextPrimary
                                },
                                fontSize = 14.5.sp,
                                textDecoration = if (entry.isCancelled) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${entry.startTime} – ${entry.endTime}" +
                                   (entry.room?.let { " · Room $it" } ?: ""),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextSecondary.copy(alpha = if (entry.isCancelled || entry.isPast) 0.5f else 0.85f),
                                fontSize = 12.sp
                            )
                        )
                    }

                    // Live / Cancelled status + 1-tap attendance action pills on the right
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (entry.isCancelled) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(NeonOrange.copy(alpha = 0.16f))
                                    .border(0.5.dp, NeonOrange.copy(alpha = 0.4f), CircleShape)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "CANCELLED",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = NeonOrange,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp
                                    )
                                )
                            }
                        } else if (entry.isOngoing) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(NeonGreen.copy(alpha = 0.16f))
                                    .border(0.5.dp, NeonGreen.copy(alpha = livePulseAlpha), CircleShape)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(NeonGreen.copy(alpha = livePulseAlpha))
                                )
                                Text(
                                    text = "LIVE",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = NeonGreen,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 9.sp,
                                        letterSpacing = 0.5.sp
                                    )
                                )
                            }
                        }

                        if (!entry.isCancelled && entry.classId != null && entry.courseId != null && entry.dateStr != null) {
                            val isPresent = AttendanceStatus.isAttended(entry.attendanceStatus)
                            val isAbsent = AttendanceStatus.isAbsent(entry.attendanceStatus)
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isPresent) NeonGreen.copy(alpha = 0.22f)
                                        else Color.White.copy(alpha = if (isDark) 0.08f else 0.55f)
                                    )
                                    .border(
                                        0.7.dp,
                                        if (isPresent) NeonGreen else FrostedGlassBorder,
                                        CircleShape
                                    )
                                    .iosSpringClickable(targetScale = 0.88f) {
                                        cardActions.onMarkSessionAttendance(
                                            entry.classId,
                                            entry.courseId,
                                            entry.dateStr,
                                            AttendanceStatus.PRESENT.value
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Mark Present",
                                    tint = if (isPresent) NeonGreen else TextSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isAbsent) NeonPink.copy(alpha = 0.22f)
                                        else Color.White.copy(alpha = if (isDark) 0.08f else 0.55f)
                                    )
                                    .border(
                                        0.7.dp,
                                        if (isAbsent) NeonPink else FrostedGlassBorder,
                                        CircleShape
                                    )
                                    .iosSpringClickable(targetScale = 0.88f) {
                                        cardActions.onMarkSessionAttendance(
                                            entry.classId,
                                            entry.courseId,
                                            entry.dateStr,
                                            AttendanceStatus.ABSENT.value
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Mark Absent",
                                    tint = if (isAbsent) NeonPink else TextSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }

                if (index < card.entries.size - 1) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp)
                            .height(0.5.dp)
                            .background(Color.White.copy(alpha = if (isDark) 0.06f else 0.20f))
                    )
                }
            }
        }
    }
}

@Composable
private fun AttendanceCardView(card: ActionCard.AttendanceCard) {
    if (card.rows.isEmpty()) {
        Text(
            "No attendance data recorded yet.",
            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
        )
        return
    }

    val isDark = ThemeState.isDark

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Widget Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = PhosphorIcons.Regular.ChartPieSlice,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "ATTENDANCE OVERVIEW",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp
                    )
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (isDark) 0.08f else 0.40f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "${card.rows.size} courses",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextSecondary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.5.sp
                    )
                )
            }
        }

        // Clean borderless course rows (NO NESTED BOXES!)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            card.rows.forEachIndexed { index, row ->
                val minPct = row.minRequired?.toFloat() ?: 75f
                val pct = row.percentage
                val isLow = pct < minPct
                val isSafe = pct >= minPct + 10f

                val statusColor = when {
                    isLow -> Color(0xFFE53935)
                    isSafe -> Color(0xFF34C759)
                    else -> Color(0xFFFB8C00)
                }

                val courseColor = runCatching {
                    Color(android.graphics.Color.parseColor(row.courseColor))
                }.getOrDefault(if (isDark) Color.White else Color.Black)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Header: Course name + Percentage badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(courseColor)
                            )
                            Column {
                                Text(
                                    text = row.courseName,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary,
                                        fontSize = 14.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${row.attended}/${row.total} attended · P:${row.presents} A:${row.absents}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TextSecondary,
                                        fontSize = 10.5.sp
                                    )
                                )
                            }
                        }

                        // Percentage Badge
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(statusColor.copy(alpha = 0.15f))
                                .border(0.6.dp, statusColor.copy(alpha = 0.35f), CircleShape)
                                .padding(horizontal = 9.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${pct.toInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = statusColor,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp
                                )
                            )
                        }
                    }

                    // Progress Bar
                    LinearProgressIndicator(
                        progress = { (pct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = statusColor,
                        trackColor = Color.White.copy(alpha = if (isDark) 0.08f else 0.20f)
                    )

                    // Smart Bunk / Catch-up advice
                    val adviceText = when {
                        row.total == 0 -> "No sessions recorded yet."
                        row.skipCount > 0 -> "🟢 Safe to bunk up to ${row.skipCount} class${if (row.skipCount > 1) "es" else ""}!"
                        row.attendNeeded > 0 -> "🔴 Need to attend ${row.attendNeeded} consecutive class${if (row.attendNeeded > 1) "es" else ""} for ${row.minRequired ?: 75}%!"
                        else -> "🟢 Exactly on track at ${pct.toInt()}% (target ${row.minRequired ?: 75}%)."
                    }

                    Text(
                        text = adviceText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (row.attendNeeded > 0) Color(0xFFE53935) else Color(0xFF34C759),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp
                        ),
                        modifier = Modifier.padding(start = 14.dp)
                    )
                }

                if (index < card.rows.size - 1) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp)
                            .height(0.5.dp)
                            .background(Color.White.copy(alpha = if (isDark) 0.06f else 0.20f))
                    )
                }
            }
        }
    }
}

@Composable
private fun TasksCardView(
    card: ActionCard.TasksCard,
    cardActions: FlowAiCardActions
) {
    if (card.tasks.isEmpty()) {
        Text("No pending tasks", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        card.tasks.forEach { task ->
            val priorityColor = when (task.priority.lowercase()) {
                "high" -> NeonPink
                "low" -> NeonGreen
                else -> NeonOrange
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.03f))
                    .border(0.5.dp, FrostedGlassBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(priorityColor.copy(alpha = 0.14f))
                        .border(1.2.dp, priorityColor, CircleShape)
                        .iosSpringClickable(targetScale = 0.86f) {
                            cardActions.onCompleteTask(task.id)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Complete Task",
                        tint = priorityColor,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary
                        )
                    )
                    val meta = buildString {
                        task.courseName?.let { append(it) }
                        task.dueDate?.let {
                            if (isNotEmpty()) append(" · ")
                            append("Due $it")
                        }
                    }
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                        )
                    }
                }
                if (task.isOverdue) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(NeonPink.copy(alpha = 0.2f))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "OVERDUE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = NeonPink,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamsCardView(
    card: ActionCard.ExamsCard,
    cardActions: FlowAiCardActions
) {
    if (card.exams.isEmpty()) {
        Text("No upcoming exams", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        card.exams.forEach { exam ->
            val countdown = when {
                exam.daysUntil <= 0 -> "Today!"
                exam.daysUntil == 1 -> "Tomorrow"
                else -> "In ${exam.daysUntil} days"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.03f))
                    .border(0.5.dp, FrostedGlassBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (exam.id > 0L) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(NeonOrange.copy(alpha = 0.14f))
                            .border(1.1.dp, NeonOrange, CircleShape)
                            .iosSpringClickable(targetScale = 0.86f) {
                                cardActions.onCompleteExam(exam.id)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Mark Exam Completed",
                            tint = NeonOrange,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exam.title,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                    )
                    val details = buildString {
                        append(exam.examType)
                        exam.courseName?.let { append(" · $it") }
                        exam.examTime?.let { append(" · $it") }
                        exam.location?.let { append(" · $it") }
                    }
                    Text(
                        text = details,
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = countdown,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = NeonOrange,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = exam.examDate,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun FreeTimeCardView(card: ActionCard.FreeTimeCard) {
    if (card.windows.isEmpty()) {
        Text("No free windows found", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Total Free Time: ${card.totalFreeMinutes} minutes",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                color = NeonGreen
            )
        )
        card.windows.forEach { window ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.03f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${window.startTime} – ${window.endTime}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary
                    )
                )
                Text(
                    text = "${window.durationMinutes} min",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = NeonGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }
    }
}

@Composable
private fun StatsCardView(card: ActionCard.StatsCard) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Academic Summary",
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatMiniBox(
                modifier = Modifier.weight(1f),
                title = "Attendance",
                value = "${card.overallAttendance.toInt()}%",
                valueColor = if (card.overallAttendance >= 75f) NeonGreen else NeonPink
            )
            StatMiniBox(
                modifier = Modifier.weight(1f),
                title = "Courses",
                value = "${card.totalCourses}",
                valueColor = NeonBlue
            )
            StatMiniBox(
                modifier = Modifier.weight(1f),
                title = "Today",
                value = "${card.classesToday}",
                valueColor = NeonPurple
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatMiniBox(
                modifier = Modifier.weight(1f),
                title = "Tasks",
                value = "${card.pendingTasks} due",
                valueColor = NeonOrange
            )
            StatMiniBox(
                modifier = Modifier.weight(1f),
                title = "Exams",
                value = "${card.upcomingExams} soon",
                valueColor = NeonPink
            )
        }

        if (card.nextClass != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "⏰ Next: ${card.nextClass}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
    }
}

@Composable
private fun StatMiniBox(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    valueColor: Color
) {
    val isDark = ThemeState.isDark
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = if (isDark) 0.06f else 0.50f))
            .border(
                0.8.dp,
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (isDark) 0.25f else 0.60f),
                        Color.White.copy(alpha = if (isDark) 0.05f else 0.12f)
                    )
                ),
                RoundedCornerShape(12.dp)
            )
            .padding(vertical = 8.dp, horizontal = 10.dp)
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TextSecondary,
                    fontSize = 10.sp
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = valueColor
                )
            )
        }
    }
}

@Composable
private fun PendingConfirmationCardView(
    card: ActionCard.PendingConfirmationCard,
    cardActions: FlowAiCardActions
) {
    val accent = if (card.isDestructive) Color(0xFFFF453A) else Color(0xFFFF9500)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (card.resolved) PhosphorIcons.Regular.CheckCircle else PhosphorIcons.Regular.Warning,
                contentDescription = null,
                tint = if (card.resolved) WaterBlue else accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = card.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
        }
        Text(
            text = card.detail,
            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
        )
        card.warning?.takeIf { it.isNotBlank() }?.let { warn ->
            Text(
                text = warn,
                style = MaterialTheme.typography.labelSmall.copy(color = accent)
            )
        }
        if (card.resolved && !card.resolution.isNullOrBlank()) {
            Text(
                text = "Status: ${card.resolution}",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TextMuted,
                    fontWeight = FontWeight.SemiBold
                )
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(TextSecondary.copy(alpha = 0.14f))
                        .iosSpringClickable(targetScale = 0.96f) {
                            cardActions.onCancelPendingAction(card.confirmationId)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = card.cancelLabel,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.18f))
                        .border(0.8.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .iosSpringClickable(targetScale = 0.96f) {
                            cardActions.onConfirmPendingAction(card.confirmationId)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = card.confirmLabel,
                        color = accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfirmationCardView(
    card: ActionCard.ConfirmationCard,
    cardActions: FlowAiCardActions
) {
    val (statusIcon, statusTint) = when {
        card.icon.contains("⚠") || card.action.contains("Error", ignoreCase = true) ||
            card.action.contains("Not Found", ignoreCase = true) ||
            card.action.contains("Invalid", ignoreCase = true) ||
            card.action.contains("Missing", ignoreCase = true) ->
            PhosphorIcons.Regular.Warning to Color(0xFFFF9500)
        card.icon.contains("ℹ") -> PhosphorIcons.Regular.Info to WaterBlue
        card.icon.contains("🗑") || card.action.contains("Deleted", ignoreCase = true) ||
            card.action.contains("Removed", ignoreCase = true) ->
            PhosphorIcons.Regular.Trash to Color(0xFFFF453A)
        else -> PhosphorIcons.Regular.CheckCircle to NeonGreen
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = statusIcon,
            contentDescription = null,
            tint = statusTint,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = card.action,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
            Text(
                text = card.detail,
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
            )
        }
        if (card.canUndo) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(WaterBlue.copy(alpha = 0.14f))
                    .border(0.7.dp, WaterBlue.copy(alpha = 0.45f), CircleShape)
                    .iosSpringClickable(targetScale = 0.90f) {
                        cardActions.onUndoAction()
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "Undo",
                    color = WaterBlue,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ErrorCardView(
    card: ActionCard.ErrorCard,
    retryQuery: String?,
    cardActions: FlowAiCardActions
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = PhosphorIcons.Regular.Warning,
            contentDescription = null,
            tint = NeonPink,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = card.reason,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Medium,
                color = TextPrimary
            )
        )
        if (card.canRetry && !retryQuery.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(NeonPink.copy(alpha = 0.14f))
                    .border(0.7.dp, NeonPink.copy(alpha = 0.45f), CircleShape)
                    .iosSpringClickable(targetScale = 0.90f) {
                        cardActions.onRetryQuery(retryQuery)
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "Retry",
                    color = NeonPink,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun WhatIfCardView(card: ActionCard.WhatIfCard) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("🔮", fontSize = 16.sp)
                Text(
                    text = "What-If Simulator",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (card.isSafeOverall) Color(0xFF30D158).copy(alpha = 0.18f)
                        else Color(0xFFFF453A).copy(alpha = 0.18f)
                    )
                    .border(
                        0.5.dp,
                        if (card.isSafeOverall) Color(0xFF30D158).copy(alpha = 0.5f)
                        else Color(0xFFFF453A).copy(alpha = 0.5f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (card.isSafeOverall) "SAFE TO BUNK" else "AT RISK",
                    color = if (card.isSafeOverall) Color(0xFF30D158) else Color(0xFFFF453A),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Text(
            text = "Scenario: \"${card.scenario}\"",
            style = MaterialTheme.typography.bodySmall.copy(
                color = TextSecondary,
                fontSize = 11.sp
            )
        )

        // Recommendation Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (card.isSafeOverall) Color(0xFF30D158).copy(alpha = 0.10f)
                    else Color(0xFFFF453A).copy(alpha = 0.12f)
                )
                .border(
                    0.5.dp,
                    if (card.isSafeOverall) Color(0xFF30D158).copy(alpha = 0.35f)
                    else Color(0xFFFF453A).copy(alpha = 0.35f),
                    RoundedCornerShape(10.dp)
                )
                .padding(10.dp)
        ) {
            Text(
                text = card.recommendation,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 16.sp
                )
            )
        }

        // Affected courses list
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            card.rows.forEach { row ->
                val courseColor = runCatching { Color(android.graphics.Color.parseColor(row.courseColor)) }.getOrDefault(Color(0xFF0A84FF))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(FrostedGlass)
                        .border(0.5.dp, FrostedGlassBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(courseColor)
                        )
                        Column {
                            Text(
                                text = row.courseName,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = "Current ${row.currentPct.toInt()}%  →  Projected ${row.projectedPct.toInt()}% (Target: ${row.targetPct}%)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }

                    val deltaText = "%+.1f%%".format(row.deltaPct)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (row.isAtRisk) Color(0xFFFF453A).copy(alpha = 0.18f)
                                else Color(0xFF8B5CF6).copy(alpha = 0.18f)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = deltaText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (row.isAtRisk) Color(0xFFFF453A) else Color(0xFFC084FC),
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CancelledGapCardView(
    card: ActionCard.CancelledGapCard,
    cardActions: FlowAiCardActions
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("⚡", fontSize = 16.sp)
                Text(
                    text = "Class Cancelled",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFFF9F0A).copy(alpha = 0.18f))
                    .border(0.5.dp, Color(0xFFFF9F0A).copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "${card.durationMinutes}m Free Window",
                    color = Color(0xFFFF9F0A),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Text(
            text = "\"${card.courseName}\" session (${card.openedSlot}) was cancelled today. Attendance marked with zero penalty.",
            style = MaterialTheme.typography.bodySmall.copy(
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        )

        if (!card.suggestedTaskTitle.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0A84FF).copy(alpha = 0.12f))
                    .border(0.5.dp, Color(0xFF0A84FF).copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "💡 Auto Gap Study Suggestion",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFF64D2FF),
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    )
                    Text(
                        text = "Use this ${card.durationMinutes}-minute window to complete:\n\"${card.suggestedTaskTitle}\"",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    card.suggestedTaskId?.let { tid ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(NeonGreen.copy(alpha = 0.16f))
                                .border(0.6.dp, NeonGreen.copy(alpha = 0.5f), CircleShape)
                                .iosSpringClickable(targetScale = 0.92f) {
                                    cardActions.onCompleteTask(tid)
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Mark Task Done",
                                color = NeonGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwapClassesCardView(
    card: ActionCard.SwapClassesCard,
    cardActions: FlowAiCardActions
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("🔁", fontSize = 16.sp)
                Text(
                    text = "Timetable Slot Swapped",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
            if (card.canUndo) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(WaterBlue.copy(alpha = 0.14f))
                        .border(0.7.dp, WaterBlue.copy(alpha = 0.45f), CircleShape)
                        .iosSpringClickable(targetScale = 0.90f) { cardActions.onUndoAction() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Undo", color = WaterBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(FrostedGlass)
                    .border(0.5.dp, FrostedGlassBorder, RoundedCornerShape(10.dp))
                    .padding(8.dp)
            ) {
                Column {
                    Text(card.course1, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, color = TextPrimary), maxLines = 1)
                    Text("Now: ${card.slot1}", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp))
                }
            }

            Text("⇄", fontSize = 18.sp, color = Color(0xFF8B5CF6), fontWeight = FontWeight.Bold)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(FrostedGlass)
                    .border(0.5.dp, FrostedGlassBorder, RoundedCornerShape(10.dp))
                    .padding(8.dp)
            ) {
                Column {
                    Text(card.course2, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, color = TextPrimary), maxLines = 1)
                    Text("Now: ${card.slot2}", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp))
                }
            }
        }

        Text(
            text = "Timetable updated. Tap Undo anytime to restore original slots.",
            style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp)
        )
    }
}

@Composable
private fun HolidayRangeCardView(
    card: ActionCard.HolidayRangeCard,
    cardActions: FlowAiCardActions
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("🌴", fontSize = 16.sp)
                Text(
                    text = card.reason,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF30D158).copy(alpha = 0.18f))
                        .border(0.5.dp, Color(0xFF30D158).copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${card.daysCount} Days Off",
                        color = Color(0xFF30D158),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (card.canUndo) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(WaterBlue.copy(alpha = 0.14f))
                            .border(0.7.dp, WaterBlue.copy(alpha = 0.45f), CircleShape)
                            .iosSpringClickable(targetScale = 0.90f) { cardActions.onUndoAction() }
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text("Undo", color = WaterBlue, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Text(
            text = buildMarkdownAnnotatedString("Dates: ${card.dateRange}\n• **${card.mutedClassesCount} classes muted** across this period with zero attendance penalties."),
            style = MaterialTheme.typography.bodySmall.copy(
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        )
    }
}

@Composable
private fun HolidaysCardView(
    card: ActionCard.HolidaysCard,
    cardActions: FlowAiCardActions
) {
    if (card.holidays.isEmpty()) {
        Text("No holidays marked yet.", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "ACADEMIC HOLIDAYS",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                color = TextPrimary,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp
            )
        )
        card.holidays.forEach { holiday ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.04f))
                    .border(0.5.dp, FrostedGlassBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = holiday.reason,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    )
                    Text(
                        text = holiday.date,
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(NeonPink.copy(alpha = 0.14f))
                        .border(0.6.dp, NeonPink.copy(alpha = 0.45f), CircleShape)
                        .iosSpringClickable(targetScale = 0.90f) {
                            cardActions.onRemoveHoliday(holiday.id)
                        }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text("Remove", color = NeonPink, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppScopeCardView(card: ActionCard.AppScopeCard) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("🛡️", fontSize = 16.sp)
                Text(
                    text = "ClassFlow Domain Only",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF6C63FF).copy(alpha = 0.18f))
                    .border(0.5.dp, Color(0xFF6C63FF).copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "ACADEMIC SCOPE",
                    color = Color(0xFF6C63FF),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Text(
            text = "Flow AI is strictly tailored for your college academic life. Here are the core areas I handle:",
            style = MaterialTheme.typography.bodySmall.copy(
                color = TextSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        )

        // Allowed categories grid
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            card.allowedCategories.forEach { category ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(0.5.dp, FrostedGlassBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = category,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }

        if (card.suggestedPrompts.isNotEmpty()) {
            Text(
                text = "Try asking:",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TextMuted,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp
                )
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                card.suggestedPrompts.forEach { prompt ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("•", color = NeonBlue, fontSize = 12.sp)
                        Text(
                            text = "\"$prompt\"",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextPrimary,
                                fontSize = 12.sp,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppGuidanceCardView(
    card: ActionCard.AppGuidanceCard,
    cardActions: FlowAiCardActions
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("💡", fontSize = 16.sp)
                Text(
                    text = card.feature,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
            if (card.targetTab != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF30D158).copy(alpha = 0.18f))
                        .border(0.6.dp, Color(0xFF30D158).copy(alpha = 0.5f), CircleShape)
                        .iosSpringClickable(targetScale = 0.90f) {
                            cardActions.onNavigateToTab(card.targetTab)
                        }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Open ${card.targetTab.replaceFirstChar { it.uppercase() }} ↗",
                        color = Color(0xFF30D158),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Description box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.04f))
                .border(0.5.dp, FrostedGlassBorder, RoundedCornerShape(10.dp))
                .padding(10.dp)
        ) {
            Text(
                text = card.description,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextPrimary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            )
        }

        // Step by step list
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            card.steps.forEach { step ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text("✓", color = Color(0xFF30D158), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    )
                }
            }
        }
    }
}

// ── Advanced Action Card Views ──────────────────────────────────────────────

@Composable
private fun ExamReadinessCardView(
    card: ActionCard.ExamReadinessCard,
    cardActions: FlowAiCardActions
) {
    val isDark = ThemeState.isDark
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "EXAM READINESS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp
                )
            )
            Text(
                text = "${card.items.size} course${if (card.items.size == 1) "" else "s"}",
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 11.sp)
            )
        }

        if (card.items.isEmpty()) {
            Text(card.summary, style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
            return
        }

        card.items.forEach { item ->
            val accent = runCatching {
                Color(android.graphics.Color.parseColor(item.courseColor))
            }.getOrDefault(WaterBlue)
            val scoreColor = when {
                item.readinessScore >= 80 -> NeonGreen
                item.readinessScore >= 55 -> NeonOrange
                else -> NeonPink
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = if (isDark) 0.04f else 0.55f))
                    .border(0.6.dp, FrostedGlassBorder, RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Column {
                            Text(
                                text = item.courseName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, color = TextPrimary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            item.examTitle?.let { ex ->
                                val dayTag = item.daysUntil?.let { if (it == 0) "Today" else "in ${it}d" } ?: item.examDate.orEmpty()
                                Text(
                                    text = "$ex • $dayTag",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 11.sp)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(scoreColor.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${item.readinessScore}%",
                            color = scoreColor,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Readiness Progress Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(TextSecondary.copy(alpha = 0.18f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((item.readinessScore / 100f).coerceIn(0.04f, 1f))
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(scoreColor)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val syllabusText = if (item.totalTopics > 0) {
                        "${item.completedTopics}/${item.totalTopics} topics · ${item.statusLabel}"
                    } else item.statusLabel
                    Text(
                        text = syllabusText,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 11.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (item.totalTopics > item.completedTopics && item.scheduledRevisionCount == 0) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(WaterBlue.copy(alpha = 0.15f))
                                .border(0.6.dp, WaterBlue.copy(alpha = 0.45f), CircleShape)
                                .iosSpringClickable(targetScale = 0.92f) {
                                    cardActions.onGenerateRevisionPlan(item.courseName, item.examTitle)
                                }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Plan Revision",
                                color = WaterBlue,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyAuditCardView(card: ActionCard.WeeklyAuditCard) {
    val isDark = ThemeState.isDark
    val maxMins = (card.days.maxOfOrNull { it.totalMinutes } ?: 60).coerceAtLeast(60)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "WEEKLY WORKLOAD AUDIT",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp
                )
            )
            Text(
                text = "${"%.1f".format(card.totalHours)} hrs / wk",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = WaterBlue,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp
                )
            )
        }

        // Compact 7-day bar chart
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 84.dp)
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            card.days.forEach { d ->
                val ratio = (d.totalMinutes.toFloat() / maxMins.toFloat()).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = if (d.classCount > 0) "${d.classCount}" else "·",
                        fontSize = 10.sp,
                        color = if (d.classCount > 0) TextSecondary else TextMuted
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .width(14.dp)
                            .height((42f * ratio).dp.coerceAtLeast(4.dp))
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                if (d.totalMinutes > 0) WaterBlue
                                else TextSecondary.copy(alpha = if (isDark) 0.16f else 0.12f)
                            )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = d.dayName,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary
                    )
                }
            }
        }

        if (card.clashes.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(NeonPink.copy(alpha = 0.12f))
                    .border(0.6.dp, NeonPink.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(9.dp)
            ) {
                Text(
                    text = "⚠️ ${card.clashes.joinToString("\n")}",
                    style = MaterialTheme.typography.labelSmall.copy(color = NeonPink, fontWeight = FontWeight.Medium)
                )
            }
        } else {
            Text(
                text = "✅ Zero schedule clashes" + (card.bestStudyWindow?.let { " · Deep focus gap: $it" } ?: ""),
                style = MaterialTheme.typography.labelSmall.copy(color = NeonGreen, fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

@Composable
private fun SyllabusStatusCardView(
    card: ActionCard.SyllabusStatusCard,
    cardActions: FlowAiCardActions
) {
    val isDark = ThemeState.isDark
    val accent = runCatching {
        Color(android.graphics.Color.parseColor(card.courseColor))
    }.getOrDefault(WaterBlue)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = card.courseName.uppercase(),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp
                )
            )
            Text(
                text = "${card.completedCount}/${card.totalCount} done",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            )
        }

        if (card.topics.isEmpty()) {
            Text(
                "No syllabus topics saved yet. Attach a PDF or photo of your syllabus!",
                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
            )
            return
        }

        card.topics.take(8).forEach { topic ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = if (isDark) 0.04f else 0.55f))
                    .iosSpringClickable(targetScale = 0.97f) {
                        cardActions.onToggleSyllabusTopic(topic.id)
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (topic.isCompleted) NeonGreen else Color.Transparent)
                        .border(1.4.dp, if (topic.isCompleted) NeonGreen else TextSecondary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (topic.isCompleted) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = topic.topicTitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (topic.isCompleted) TextSecondary else TextPrimary,
                            fontWeight = FontWeight.Medium,
                            textDecoration = if (topic.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${topic.unitTitle} · ${topic.estimatedMinutes}m",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.5.sp)
                    )
                }
            }
        }
    }
}

// ── Typing Indicator ──────────────────────────────────────────────────────────

@Composable
private fun TypingIndicator() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 1.8.dp,
            color = TextSecondary
        )
        Text(
            text = "Thinking...",
            color = TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

// ── Chat Input Bar (1:1 iOS FlowAiView Dock) ─────────────────────────────────

@Composable
private fun ChatInputBar(
    text: String,
    selectedImage: Bitmap?,
    attachedDocumentName: String?,
    attachedPageCount: Int,
    onTextChange: (String) -> Unit,
    onImageSelected: (Bitmap?) -> Unit,
    onDocumentSelected: (String, List<Bitmap>) -> Unit,
    onClearImage: () -> Unit,
    onVoiceResult: (String) -> Unit,
    onSend: () -> Unit,
    onStopGeneration: () -> Unit,
    isLoading: Boolean
) {
    val context = LocalContext.current
    val isDark = ThemeState.isDark
    val coroutineScope = rememberCoroutineScope()

    val mediaAndPdfPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            coroutineScope.launch {
                val firstUri = uris.first()
                val firstMime = context.contentResolver.getType(firstUri).orEmpty()
                val firstName = resolveDisplayName(context, firstUri)
                if (uris.size == 1 && (firstMime == "application/pdf" || firstName.endsWith(".pdf", ignoreCase = true))) {
                    val pages = withContext(Dispatchers.IO) { renderPdfPagesToBitmaps(context, firstUri, maxPages = 6) }
                    if (pages.isNotEmpty()) {
                        onDocumentSelected(firstName.ifBlank { "Syllabus.pdf" }, pages)
                    } else {
                        android.widget.Toast.makeText(context, "Could not read PDF pages", android.widget.Toast.LENGTH_SHORT).show()
                    }
                } else {
                    val decoded = withContext(Dispatchers.IO) {
                        buildList {
                            for (uri in uris.take(6)) {
                                val m = context.contentResolver.getType(uri).orEmpty()
                                val n = resolveDisplayName(context, uri)
                                if (m == "application/pdf" || n.endsWith(".pdf", ignoreCase = true)) {
                                    addAll(renderPdfPagesToBitmaps(context, uri, maxPages = 3))
                                } else {
                                    decodeSafeSoftwareBitmap(context, uri, maxDimension = 1600)?.let { add(it) }
                                }
                            }
                        }.take(6)
                    }
                    when {
                        decoded.isEmpty() -> android.widget.Toast.makeText(context, "Could not load selected file", android.widget.Toast.LENGTH_SHORT).show()
                        decoded.size == 1 && firstMime != "application/pdf" -> onImageSelected(decoded.first())
                        else -> onDocumentSelected(
                            if (uris.size > 1) "${uris.size} attached files" else firstName.ifBlank { "Attached images" },
                            decoded
                        )
                    }
                }
            }
        }
    }

    val speechRecognizer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = matches?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                onVoiceResult(spokenText)
            }
        }
    }

    val canSend = (text.isNotBlank() || selectedImage != null) && !isLoading

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isDark) Color(0xFF141416) else Color(0xFFF2F2F7))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f))
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Attached Image Preview Card
            AnimatedVisibility(
                visible = selectedImage != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                if (selectedImage != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(CardBackground)
                            .border(
                                width = 0.7.dp,
                                color = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                bitmap = selectedImage.asImageBitmap(),
                                contentDescription = "Attached Timetable",
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = attachedDocumentName ?: "Timetable / Syllabus Image",
                                    color = TextPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (attachedDocumentName != null) {
                                        "$attachedPageCount page${if (attachedPageCount == 1) "" else "s"} ready • Ask to extract syllabus"
                                    } else {
                                        "Ask Flow AI to extract schedule or syllabus topics"
                                    },
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f))
                                    .iosSpringClickable(
                                        targetScale = 0.86f,
                                        hapticType = HapticFeedbackType.TextHandleMove,
                                        onClick = onClearImage
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove image",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Clean Single-Line iOS Capsule Field + Circular ↑ Send Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color(0xFF1C1C1E) else Color.White)
                        .border(
                            width = 0.7.dp,
                            color = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.10f),
                            shape = CircleShape
                        )
                        .padding(start = 15.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (text.isEmpty()) {
                            Text(
                                text = if (selectedImage != null) "Ask about this timetable..." else "Ask about schedule, bunks, tasks...",
                                color = TextMuted.copy(alpha = 0.72f),
                                fontSize = 14.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = text,
                            onValueChange = onTextChange,
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(
                                color = TextPrimary,
                                fontSize = 15.sp,
                                lineHeight = 20.sp
                            ),
                            cursorBrush = SolidColor(WaterBlue),
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = {
                                if (canSend) onSend()
                            })
                        )
                    }

                    // Borderless inline photo & voice icons matching native iOS style
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .iosSpringClickable(
                                targetScale = 0.88f,
                                hapticType = HapticFeedbackType.TextHandleMove
                            ) {
                                mediaAndPdfPicker.launch(arrayOf("image/*", "application/pdf"))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = "Attach Timetable Photo or Syllabus PDF",
                            tint = if (selectedImage != null) WaterBlue else TextSecondary.copy(alpha = 0.75f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .iosSpringClickable(
                                targetScale = 0.88f,
                                hapticType = HapticFeedbackType.TextHandleMove
                            ) {
                                try {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Flow AI…")
                                    }
                                    speechRecognizer.launch(intent)
                                } catch (e: Exception) {
                                    android.widget.Toast.makeText(context, "Voice input not available", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Speak to Flow AI",
                            tint = TextSecondary.copy(alpha = 0.75f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Circular iOS Send / Stop Button (`↑` or `■`)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isLoading -> NeonPink
                                canSend -> WaterBlue
                                isDark -> Color(0xFF2C2C2E)
                                else -> Color(0xFFC7C7CC)
                            }
                        )
                        .then(
                            when {
                                isLoading -> Modifier.iosSpringClickable(
                                    targetScale = 0.86f,
                                    hapticType = HapticFeedbackType.TextHandleMove,
                                    onClick = onStopGeneration
                                )
                                canSend -> Modifier.iosSpringClickable(
                                    targetScale = 0.86f,
                                    hapticType = HapticFeedbackType.TextHandleMove,
                                    onClick = onSend
                                )
                                else -> Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Stop generating",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = "Send",
                            tint = if (canSend) Color.White else if (isDark) Color(0xFF8E8E93) else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun resolveDisplayName(context: android.content.Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
    }.getOrNull().orEmpty()
}

private fun decodeSafeSoftwareBitmap(
    context: android.content.Context,
    uri: Uri,
    maxDimension: Int = 1600
): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val w = info.size.width
            val h = info.size.height
            val longest = maxOf(w, h)
            if (longest > maxDimension && longest > 0) {
                val scale = maxDimension.toFloat() / longest.toFloat()
                decoder.setTargetSize(
                    (w * scale).toInt().coerceAtLeast(1),
                    (h * scale).toInt().coerceAtLeast(1)
                )
            }
        }
    } else {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val raw = BitmapFactory.decodeStream(stream) ?: return@runCatching null
            val longest = maxOf(raw.width, raw.height)
            val scaled = if (longest > maxDimension && longest > 0) {
                val scale = maxDimension.toFloat() / longest.toFloat()
                Bitmap.createScaledBitmap(
                    raw,
                    (raw.width * scale).toInt().coerceAtLeast(1),
                    (raw.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else raw
            if (scaled.config != Bitmap.Config.ARGB_8888) {
                scaled.copy(Bitmap.Config.ARGB_8888, false)
            } else scaled
        }
    }
}.getOrNull()

private fun renderPdfPagesToBitmaps(
    context: android.content.Context,
    uri: Uri,
    maxPages: Int = 5
): List<Bitmap> {
    val result = mutableListOf<Bitmap>()
    try {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = minOf(renderer.pageCount, maxPages)
                for (i in 0 until count) {
                    renderer.openPage(i).use { page ->
                        val maxWidth = 1200
                        val scale = if (page.width > 0) (maxWidth.toFloat() / page.width).coerceAtMost(2f) else 1f
                        val targetW = (page.width * scale).toInt().coerceAtLeast(1)
                        val targetH = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(AndroidColor.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        result += bmp
                    }
                }
            }
        }
    } catch (e: Exception) {
        android.util.Log.e("FlowAiPdf", "PDF render failed", e)
    }
    return result
}
