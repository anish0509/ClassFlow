package com.anish18.classflow.features.assistant

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.anish18.classflow.core.designsystem.theme.*
import com.anish18.classflow.features.settings.GeminiSettingsDialog
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.PI
import kotlin.math.sin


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
    onClose: (() -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val currentApiKey by viewModel.geminiApiKey.collectAsState()
    val currentModel by viewModel.geminiModel.collectAsState()

    // Auto-scroll to bottom on new messages
    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.size - 1)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {

        Column(modifier = Modifier.fillMaxSize()) {
            // ── Header ────────────────────────────────────────────────────────
            FlowAiHeader(
                isGeminiActive = uiState.isGeminiActive,
                geminiModel = uiState.geminiModel,
                onConfigureGemini = viewModel::openGeminiDialog,
                onResetChat = viewModel::clearHistory,
                onClose = onClose
            )

            // ── Messages ──────────────────────────────────────────────────────
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp,
                    top = 8.dp, bottom = 12.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(
                    items = uiState.messages,
                    key = { it.id }
                ) { message ->
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(250)) + slideInVertically(
                            initialOffsetY = { it / 3 },
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 340f)
                        )
                    ) {
                        ChatBubble(
                            message = message,
                            onSuggestionClick = { suggestion ->
                                viewModel.onSuggestionClick(suggestion)
                                scope.launch {
                                    kotlinx.coroutines.delay(100)
                                    if (uiState.messages.isNotEmpty()) {
                                        listState.animateScrollToItem(uiState.messages.size)
                                    }
                                }
                            }
                        )
                    }
                }

                // Typing indicator
                if (uiState.isLoading) {
                    item {
                        TypingIndicator()
                    }
                }
            }

            // ── Offline Gemini Hint Banner ───────────────────────────────────
            if (!uiState.isGeminiActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .shadow(
                            elevation = 6.dp,
                            shape = CircleShape,
                            spotColor = Color.Black.copy(alpha = if (ThemeState.isDark) 0.35f else 0.10f)
                        )
                        .clip(CircleShape)
                        .background(
                            if (ThemeState.isDark) Color.White.copy(alpha = 0.08f)
                            else Color.White.copy(alpha = 0.80f)
                        )
                        .border(
                            0.8.dp,
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (ThemeState.isDark) 0.30f else 0.60f),
                                    Color.White.copy(alpha = if (ThemeState.isDark) 0.08f else 0.15f)
                                )
                            ),
                            CircleShape
                        )
                        .iosSpringClickable(targetScale = 0.96f) { viewModel.openGeminiDialog() }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = PhosphorIcons.Fill.Sparkle,
                            contentDescription = null,
                            tint = if (ThemeState.isDark) Color.White.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.75f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Connect Gemini for conversational advice & vision",
                            color = TextPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Connect ↗",
                        color = TextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // ── Type to Siri Island Dock ──────────────────────────────────────
            ChatInputBar(
                text = uiState.inputText,
                selectedImage = uiState.selectedImage,
                onTextChange = viewModel::onInputChange,
                onImageSelected = viewModel::onImageSelected,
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
    val pillFill = if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.85f)
    val pillBorder = if (isDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.08f)
    val greenTint = if (isDark) Color(0xFF30D158) else Color(0xFF34C759)
    val purpleTint = if (isDark) Color(0xFFBF5AF2) else Color(0xFFAF52DE)
    val keyTint = if (isGeminiActive) greenTint else purpleTint

    Column(modifier = Modifier.fillMaxWidth()) {
        // Inline iOS Navigation Bar: [🔑 Gemini] | Flow AI | [↻ | Done] grouped glass pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Left: Key / Setup glass pill
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .clip(CircleShape)
                    .background(pillFill)
                    .border(0.75.dp, pillBorder, CircleShape)
                    .iosSpringClickable(targetScale = 0.92f) { onConfigureGemini() }
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Key,
                    contentDescription = "Gemini Key Setup",
                    tint = keyTint,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (isGeminiActive) "Gemini" else "Setup",
                    color = keyTint,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Center: Flow AI inline title
            Text(
                text = "Flow AI",
                color = TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                modifier = Modifier.align(Alignment.Center)
            )

            // Right: Fused grouped glass pill [ ↻ | Done ] matching iOS ToolbarItemGroup
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clip(CircleShape)
                    .background(pillFill)
                    .border(0.75.dp, pillBorder, CircleShape),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .iosSpringClickable(targetScale = 0.88f) { onResetChat() }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "New Chat",
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (onClose != null) {
                    Box(
                        modifier = Modifier
                            .width(0.6.dp)
                            .height(18.dp)
                            .background(if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.10f))
                    )
                    Box(
                        modifier = Modifier
                            .iosSpringClickable(targetScale = 0.90f) { onClose() }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Done",
                            color = TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Thin status bar strip directly below inline navbar matching FlowAiView.swift
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.035f))
                .iosSpringClickable(targetScale = 0.99f) { onConfigureGemini() }
                .padding(horizontal = 16.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (isGeminiActive) greenTint else Color(0xFFFF9F0A))
            )
            Text(
                text = if (isGeminiActive) "Connected • $geminiModel" else "Offline Mode • Local timetable assistant",
                color = TextSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (isGeminiActive) "Change" else "Add Key",
                color = WaterBlue,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// ── Chat Bubble (Siri Liquid Direct Surface) ───────────────────────────────────

@Composable
private fun ChatBubble(
    message: ChatMessage,
    onSuggestionClick: (String) -> Unit
) {
    val isUser = message.role == ChatMessage.Role.USER
    val isDark = ThemeState.isDark

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            // User Bubble — Apple iOS iMessage Electric Blue Glass Pill
            val userBubbleShape = RoundedCornerShape(
                topStart = 20.dp, topEnd = 6.dp,
                bottomStart = 20.dp, bottomEnd = 20.dp
            )
            Box(
                modifier = Modifier
                    .widthIn(max = 285.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = userBubbleShape,
                        spotColor = Color.Black.copy(alpha = if (isDark) 0.40f else 0.10f),
                        ambientColor = Color.Black.copy(alpha = if (isDark) 0.20f else 0.05f)
                    )
                    .clip(userBubbleShape)
                    .background(
                        Brush.verticalGradient(
                            if (isDark) listOf(Color(0xFF0A84FF), Color(0xFF0070E0))
                            else listOf(Color(0xFF007AFF), Color(0xFF0063CC))
                        )
                    )
                    .border(
                        width = 0.8.dp,
                        color = Color.White.copy(alpha = 0.28f),
                        shape = userBubbleShape
                    )
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = Color.White,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
                )
            }
        } else {
            // Assistant Bubble — Direct Borderless Surface
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 2.dp)
                ) {
                    Icon(
                        imageVector = PhosphorIcons.Fill.Sparkle,
                        contentDescription = null,
                        tint = if (isDark) Color.White.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.70f),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Flow AI",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 0.5.sp
                        )
                    )
                }

                // Sanitize any debug or mechanical prefix
                val cleanRaw = message.text
                    .replace(Regex("""^⚡\s*\*[^*]+\*:\s*\n+"""), "")
                    .replace(Regex("""^⚡\s*Flow AI.*?\n+"""), "")
                    .trim()

                if (cleanRaw.isNotBlank()) {
                    val formattedText = cleanRaw.replace(Regex("(?m)^[*-]\\s+"), "• ")
                    val parts = formattedText.split("**")
                    val annotated = buildAnnotatedString(parts)
                    Text(
                        text = annotated,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = TextPrimary,
                            lineHeight = 22.sp,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                // Action card below the response (Apple Siri Widget)
                message.actionCard?.let { card ->
                    ActionCardView(card = card)
                }

                // Interactive quick-reply suggestion chips below the response
                if (message.suggestions.isNotEmpty()) {
                    SuggestionChips(
                        suggestions = message.suggestions,
                        onSuggestionClick = onSuggestionClick
                    )
                }
            }
        }

        // Timestamp
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = formatTime(message.timestampMs),
            style = MaterialTheme.typography.labelSmall.copy(
                color = TextMuted.copy(alpha = 0.70f),
                fontSize = 10.sp
            ),
            modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
}

private fun buildAnnotatedString(parts: List<String>): androidx.compose.ui.text.AnnotatedString {
    val builder = androidx.compose.ui.text.AnnotatedString.Builder()
    parts.forEachIndexed { index, part ->
        if (index % 2 == 0) {
            builder.append(part)
        } else {
            builder.pushStyle(
                androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)
            )
            builder.append(part)
            builder.pop()
        }
    }
    return builder.toAnnotatedString()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuggestionChips(
    suggestions: List<String>,
    onSuggestionClick: (String) -> Unit
) {
    val isDark = ThemeState.isDark

    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        suggestions.forEach { suggestion ->
            Box(
                modifier = Modifier
                    .shadow(
                        elevation = 4.dp,
                        shape = CircleShape,
                        spotColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.08f)
                    )
                    .clip(CircleShape)
                    .background(
                        if (isDark) Color.White.copy(alpha = 0.08f)
                        else Color.White.copy(alpha = 0.85f)
                    )
                    .border(
                        width = 0.9.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (isDark) 0.32f else 0.65f),
                                Color.White.copy(alpha = if (isDark) 0.08f else 0.15f)
                            )
                        ),
                        shape = CircleShape
                    )
                    .iosSpringClickable(targetScale = 0.92f) { onSuggestionClick(suggestion) }
            ) {
                // 3D Top Specular Highlight Shelf
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = if (isDark) 0.18f else 0.45f),
                                0.5f to Color.Transparent
                            )
                        )
                )

                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = PhosphorIcons.Fill.Sparkle,
                        contentDescription = null,
                        tint = if (isDark) Color.White.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.70f),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = suggestion,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp
                        )
                    )
                }
            }
        }
    }
}

// ── Action Card Views (Apple Siri Widgets) ───────────────────────────────────

@Composable
private fun ActionCardView(card: ActionCard) {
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
            is ActionCard.TodayScheduleCard -> TodayScheduleCardView(card)
            is ActionCard.AttendanceCard -> AttendanceCardView(card)
            is ActionCard.TasksCard -> TasksCardView(card)
            is ActionCard.ExamsCard -> ExamsCardView(card)
            is ActionCard.FreeTimeCard -> FreeTimeCardView(card)
            is ActionCard.StatsCard -> StatsCardView(card)
            is ActionCard.ConfirmationCard -> ConfirmationCardView(card)
            is ActionCard.ErrorCard -> ErrorCardView(card)
            is ActionCard.WhatIfCard -> WhatIfCardView(card)
            is ActionCard.CancelledGapCard -> CancelledGapCardView(card)
            is ActionCard.SwapClassesCard -> SwapClassesCardView(card)
            is ActionCard.HolidayRangeCard -> HolidayRangeCardView(card)
            is ActionCard.AppScopeCard -> AppScopeCardView(card)
            is ActionCard.AppGuidanceCard -> AppGuidanceCardView(card)
        }
    }
}

@Composable
private fun TodayScheduleCardView(card: ActionCard.TodayScheduleCard) {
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

                    // Live / Cancelled status pill on the right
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
private fun TasksCardView(card: ActionCard.TasksCard) {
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
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(priorityColor)
                )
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
private fun ExamsCardView(card: ActionCard.ExamsCard) {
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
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
private fun ConfirmationCardView(card: ActionCard.ConfirmationCard) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = PhosphorIcons.Regular.CheckCircle,
            contentDescription = null,
            tint = NeonGreen,
            modifier = Modifier.size(22.dp)
        )
        Column {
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
    }
}

@Composable
private fun ErrorCardView(card: ActionCard.ErrorCard) {
    Row(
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
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Medium,
                color = TextPrimary
            )
        )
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
private fun CancelledGapCardView(card: ActionCard.CancelledGapCard) {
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
                }
            }
        }
    }
}

@Composable
private fun SwapClassesCardView(card: ActionCard.SwapClassesCard) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
            text = "Timetable updated! Say 'revert back' anytime to restore original slots.",
            style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp)
        )
    }
}

@Composable
private fun HolidayRangeCardView(card: ActionCard.HolidayRangeCard) {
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
        }

        Text(
            text = "Dates: ${card.dateRange}\n• **${card.mutedClassesCount} classes muted** across this period with zero attendance penalties.",
            style = MaterialTheme.typography.bodySmall.copy(
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        )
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
private fun AppGuidanceCardView(card: ActionCard.AppGuidanceCard) {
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
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF30D158).copy(alpha = 0.18f))
                        .border(0.5.dp, Color(0xFF30D158).copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${card.targetTab.uppercase()} TAB",
                        color = Color(0xFF30D158),
                        fontSize = 10.sp,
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

// ── Typing Indicator ──────────────────────────────────────────────────────────

@Composable
private fun TypingIndicator() {
    val isDark = ThemeState.isDark
    val infiniteTransition = rememberInfiniteTransition(label = "typing_3d")
    val bounceCycle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing)
        ),
        label = "bounce_cycle"
    )

    val bubbleShape = RoundedCornerShape(
        topStart = 6.dp, topEnd = 20.dp,
        bottomStart = 20.dp, bottomEnd = 20.dp
    )

    Box(
        modifier = Modifier
            .shadow(
                elevation = 10.dp,
                shape = bubbleShape,
                spotColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.08f),
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.15f else 0.04f)
            )
            .clip(bubbleShape)
            .background(
                if (isDark) Color.White.copy(alpha = 0.08f)
                else Color.White.copy(alpha = 0.78f)
            )
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (isDark) 0.45f else 0.90f),
                        Color.White.copy(alpha = if (isDark) 0.08f else 0.20f)
                    )
                ),
                bubbleShape
            )
            .padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        // 3D Glass Top Specular Gloss Reflection
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(bubbleShape)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = if (isDark) 0.16f else 0.40f),
                        0.4f to Color.Transparent
                    )
                )
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            (0 until 3).forEach { i ->
                val phase = (bounceCycle + i * 0.22f) % 1f
                val bounceY = (-sin(phase * 2 * PI).toFloat() * 4.5f).coerceAtMost(0f)
                val dotAlpha = (0.50f + (-sin(phase * 2 * PI).toFloat() * 0.50f)).coerceIn(0.40f, 1f)

                // 3D Liquid Glass Pearl Bead
                Box(
                    modifier = Modifier
                        .size(8.5.dp)
                        .graphicsLayer {
                            translationY = bounceY
                            alpha = dotAlpha
                        }
                        .shadow(
                            elevation = 3.dp,
                            shape = CircleShape,
                            spotColor = Color(0xFF8B5CF6).copy(alpha = 0.55f)
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF8B5CF6),
                                    Color(0xFF06B6D4)
                                )
                            )
                        )
                ) {
                    // Specular highlight spot at top-left
                    Box(
                        modifier = Modifier
                            .size(2.5.dp)
                            .offset(x = 1.2.dp, y = 1.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.90f))
                    )
                }
            }
        }
    }
}

// ── Chat Input Bar ────────────────────────────────────────────────────────────

@Composable
private fun ChatInputBar(
    text: String,
    selectedImage: Bitmap?,
    onTextChange: (String) -> Unit,
    onImageSelected: (Bitmap?) -> Unit,
    onClearImage: () -> Unit,
    onVoiceResult: (String) -> Unit,
    onSend: () -> Unit,
    isLoading: Boolean
) {
    val context = LocalContext.current
    val isDark = ThemeState.isDark

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val bitmap = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source)
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
            } catch (e: Exception) {
                null
            }
            onImageSelected(bitmap)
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

    // Breathing glow & subtle scale pulse for the Send button when active
    val sendPulseTransition = rememberInfiniteTransition(label = "send_pulse")
    val sendPulseScale by sendPulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (canSend) 1.05f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "send_scale_pulse"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // iOS 27 Attached Visual Preview Card (Dynamic Pop-in)
        AnimatedVisibility(
            visible = selectedImage != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            if (selectedImage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(FrostedGlass)
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color(0xFFC084FC).copy(alpha = 0.6f),
                                    Color(0xFF8B5CF6).copy(alpha = 0.3f),
                                    Color.White.copy(alpha = 0.1f)
                                )
                            ),
                            shape = RoundedCornerShape(20.dp)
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
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(0.5.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Timetable Attached",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF8B5CF6).copy(alpha = 0.25f))
                                        .border(0.5.dp, Color(0xFFC084FC).copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "AI VISION",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = Color(0xFFC084FC),
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 8.5.sp
                                        )
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Ask Flow AI to extract & sync your schedule",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TextSecondary.copy(alpha = 0.85f),
                                    fontSize = 11.sp
                                )
                            )
                        }

                        // Circular Glass Dismiss Button
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(0.5.dp, Color.White.copy(alpha = 0.25f), CircleShape)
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
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3D Floating Liquid Glass Island Dock
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 16.dp,
                    shape = CircleShape,
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.12f),
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.25f else 0.05f)
                )
                .clip(CircleShape)
                .background(
                    if (isDark) Color.White.copy(alpha = 0.09f)
                    else Color.White.copy(alpha = 0.85f)
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (isDark) 0.35f else 0.70f),
                            Color.White.copy(alpha = if (isDark) 0.08f else 0.20f)
                        )
                    ),
                    shape = CircleShape
                )
                .padding(horizontal = 6.dp, vertical = 5.dp)
        ) {
            // 3D Top Specular Shelf Glass Reflection
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.White.copy(alpha = if (isDark) 0.20f else 0.45f),
                            0.45f to Color.White.copy(alpha = 0.02f),
                            1.0f to Color.Transparent
                        )
                    )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Photo / Media Picker Button with spring haptic feedback
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .shadow(
                            elevation = 3.dp,
                            shape = CircleShape,
                            spotColor = Color.Black.copy(alpha = if (isDark) 0.20f else 0.06f)
                        )
                        .clip(CircleShape)
                        .background(
                            if (selectedImage != null) Color.White.copy(alpha = 0.22f)
                            else Color.White.copy(alpha = if (isDark) 0.08f else 0.16f)
                        )
                        .border(
                            0.8.dp,
                            if (selectedImage != null) Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.80f), Color.White.copy(alpha = 0.30f))
                            ) else Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (isDark) 0.35f else 0.60f),
                                    Color.White.copy(alpha = if (isDark) 0.06f else 0.15f)
                                )
                            ),
                            CircleShape
                        )
                        .iosSpringClickable(
                            targetScale = 0.88f,
                            hapticType = HapticFeedbackType.TextHandleMove
                        ) {
                            imagePicker.launch("image/*")
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AddPhotoAlternate,
                        contentDescription = "Attach Timetable Photo",
                        tint = if (selectedImage != null) (if (isDark) Color.White else Color.Black) else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Speech-to-Text Mic Button with spring haptic feedback
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .shadow(
                            elevation = 3.dp,
                            shape = CircleShape,
                            spotColor = Color.Black.copy(alpha = if (isDark) 0.20f else 0.06f)
                        )
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = if (isDark) 0.08f else 0.16f))
                        .border(
                            0.8.dp,
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (isDark) 0.35f else 0.60f),
                                    Color.White.copy(alpha = if (isDark) 0.06f else 0.15f)
                                )
                            ),
                            CircleShape
                        )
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
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Borderless Text Input Field
                TextField(
                    value = text,
                    onValueChange = onTextChange,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp),
                    placeholder = {
                        Text(
                            text = if (selectedImage != null) "Ask about this timetable…" else "Ask Flow AI anything…",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = TextMuted.copy(alpha = 0.65f),
                                fontSize = 14.5.sp
                            )
                        )
                    },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        cursorColor = if (isDark) Color.White else Color.Black,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (!isLoading && (text.isNotBlank() || selectedImage != null)) onSend()
                    }),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = TextPrimary,
                        fontSize = 14.5.sp
                    )
                )

                // 3D Liquid Glass Action Button (Send / Loading Indicator)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .graphicsLayer {
                            scaleX = sendPulseScale
                            scaleY = sendPulseScale
                        },
                    contentAlignment = Alignment.Center
                ) {
                    // Pulsing Glow Aura behind send button when active
                    if (canSend) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(
                                    Brush.radialGradient(
                                        listOf(
                                            Color.White.copy(alpha = if (isDark) 0.20f else 0.35f),
                                            Color.Transparent
                                        )
                                    ),
                                    shape = CircleShape
                                )
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .shadow(
                                elevation = if (canSend) 8.dp else 0.dp,
                                shape = CircleShape,
                                spotColor = Color.Black.copy(alpha = if (isDark) 0.50f else 0.18f)
                            )
                            .clip(CircleShape)
                            .background(
                                if (canSend) Brush.verticalGradient(
                                    listOf(
                                        if (isDark) Color.White else Color(0xFF1E222A),
                                        if (isDark) Color(0xFFE2E4E9) else Color(0xFF14171E)
                                    )
                                ) else Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (isDark) 0.06f else 0.12f),
                                        Color.White.copy(alpha = if (isDark) 0.04f else 0.08f)
                                    )
                                )
                            )
                            .border(
                                width = if (canSend) 1.dp else 0.6.dp,
                                brush = if (canSend) Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.90f), Color.White.copy(alpha = 0.40f))
                                ) else Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.18f), Color.Transparent)
                                ),
                                shape = CircleShape
                            )
                            .then(
                                if (canSend) {
                                    Modifier.iosSpringClickable(
                                        targetScale = 0.84f,
                                        hapticType = HapticFeedbackType.TextHandleMove,
                                        onClick = onSend
                                    )
                                } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        // 3D Glass Specular Highlight Crescent
                        if (canSend) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawOval(
                                    brush = Brush.verticalGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.70f),
                                            Color.Transparent
                                        )
                                    ),
                                    topLeft = Offset(size.width * 0.18f, size.height * 0.08f),
                                    size = Size(size.width * 0.64f, size.height * 0.35f)
                                )
                            }
                        }

                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(17.dp),
                                strokeWidth = 2.dp,
                                color = if (canSend && isDark) Color.Black else Color.White
                            )
                        } else {
                            Icon(
                                imageVector = PhosphorIcons.Regular.PaperPlaneRight,
                                contentDescription = "Send",
                                tint = if (canSend) (if (isDark) Color(0xFF14171E) else Color.White) else TextMuted.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun formatTime(ms: Long): String {
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ms))
}
