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
internal fun Modifier.iosSpringClickable(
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


private val MarkdownHeadingRegex = Regex("""(?m)^#{1,4}\s+(.+)$""")
private val MarkdownRuleRegex = Regex("""^(\s*[-*_]\s*){3,}$""")
private val MarkdownSpanRegex = Regex("""\*\*(.+?)\*\*|~~(.+?)~~|`([^`]+)`|\*([^*\n]+)\*""")

internal sealed interface MarkdownBlock {
    data class TextBlock(val text: String) : MarkdownBlock
    data class CodeBlock(val code: String) : MarkdownBlock
    data object Divider : MarkdownBlock
}

internal fun parseMarkdownBlocks(raw: String): List<MarkdownBlock> {
    val lines = raw.lines()
    val blocks = mutableListOf<MarkdownBlock>()
    val textBuffer = mutableListOf<String>()
    val codeBuffer = mutableListOf<String>()
    var inCodeFence = false

    fun flushText() {
        val joined = textBuffer.joinToString("\n").trimEnd('\n')
        if (joined.isNotBlank()) {
            blocks.add(MarkdownBlock.TextBlock(joined.trimStart('\n')))
        }
        textBuffer.clear()
    }

    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            if (inCodeFence) {
                blocks.add(MarkdownBlock.CodeBlock(codeBuffer.joinToString("\n")))
                codeBuffer.clear()
                inCodeFence = false
            } else {
                flushText()
                inCodeFence = true
            }
            continue
        }
        if (inCodeFence) {
            codeBuffer.add(line)
            continue
        }
        if (MarkdownRuleRegex.matches(trimmed)) {
            flushText()
            if (blocks.lastOrNull() != MarkdownBlock.Divider) {
                blocks.add(MarkdownBlock.Divider)
            }
            continue
        }
        textBuffer.add(line)
    }
    if (inCodeFence && codeBuffer.isNotEmpty()) {
        blocks.add(MarkdownBlock.CodeBlock(codeBuffer.joinToString("\n")))
    } else {
        flushText()
    }
    return blocks
}

internal fun buildMarkdownAnnotatedString(raw: String): androidx.compose.ui.text.AnnotatedString {
    val lines = raw.lines()
    val builder = androidx.compose.ui.text.AnnotatedString.Builder()
    lines.forEachIndexed { lineIdx, line ->
        val trimmed = line.trim()
        val headingMatch = MarkdownHeadingRegex.matchEntire(trimmed)
        when {
            headingMatch != null -> {
                builder.pushStyle(
                    androidx.compose.ui.text.SpanStyle(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp
                    )
                )
                appendStyledInlineMarkdown(builder, headingMatch.groupValues[1])
                builder.pop()
            }
            MarkdownRuleRegex.matches(trimmed) -> {
                // Skip literal rule characters when rendered as plain annotated text.
            }
            else -> {
                appendStyledInlineMarkdown(builder, line)
            }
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


internal fun resolveDisplayName(context: android.content.Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
    }.getOrNull().orEmpty()
}

internal fun decodeSafeSoftwareBitmap(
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

internal fun renderPdfPagesToBitmaps(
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
