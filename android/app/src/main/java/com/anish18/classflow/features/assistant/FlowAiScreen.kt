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
import com.anish18.classflow.core.designsystem.layout.LocalClassFlowLayoutSpec
import com.anish18.classflow.core.designsystem.layout.responsiveMaxWidth
import com.anish18.classflow.core.designsystem.theme.*
import com.anish18.classflow.features.settings.GeminiSettingsDialog
import kotlinx.coroutines.launch
import java.util.*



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
            val layoutSpec = LocalClassFlowLayoutSpec.current
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .responsiveMaxWidth(layoutSpec.contentMaxWidth)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(
                    start = layoutSpec.horizontalPadding,
                    end = layoutSpec.horizontalPadding,
                    top = 14.dp,
                    bottom = 10.dp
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

internal data class FlowAiCardActions(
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
                    val blocks = remember(formattedText) { parseMarkdownBlocks(formattedText) }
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
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                blocks.forEach { block ->
                                    when (block) {
                                        is MarkdownBlock.TextBlock -> {
                                            Text(
                                                text = buildMarkdownAnnotatedString(block.text),
                                                color = TextPrimary,
                                                fontSize = 15.sp,
                                                lineHeight = 21.sp,
                                                fontWeight = FontWeight.Normal
                                            )
                                        }
                                        is MarkdownBlock.Divider -> {
                                            HorizontalDivider(
                                                thickness = 0.6.dp,
                                                color = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
                                            )
                                        }
                                        is MarkdownBlock.CodeBlock -> {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(
                                                        if (isDark) Color.Black.copy(alpha = 0.36f)
                                                        else Color.Black.copy(alpha = 0.05f)
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    text = block.code,
                                                    color = TextPrimary,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 13.sp,
                                                    lineHeight = 18.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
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
                .responsiveMaxWidth(LocalClassFlowLayoutSpec.current.contentMaxWidth)
                .align(Alignment.CenterHorizontally)
                .windowInsetsPadding(WindowInsets.navigationBars.exclude(WindowInsets.ime))
                .padding(horizontal = LocalClassFlowLayoutSpec.current.horizontalPadding, vertical = 10.dp)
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

