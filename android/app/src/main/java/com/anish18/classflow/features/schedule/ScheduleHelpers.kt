package com.anish18.classflow.features.schedule

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anish18.classflow.core.data.model.Attendance
import com.anish18.classflow.core.data.model.ClassSession
import com.anish18.classflow.core.data.model.Exam
import com.anish18.classflow.core.data.model.Holiday
import com.anish18.classflow.core.data.model.Task
import com.anish18.classflow.core.data.model.isActiveOnDate
import com.anish18.classflow.core.designsystem.components.*
import com.anish18.classflow.core.designsystem.glass.agsl.LiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenu
import com.anish18.classflow.core.designsystem.glass.agsl.components.LiquidGlassMenuItem
import com.anish18.classflow.core.designsystem.glass.agsl.components.liquidMenuAnchor
import com.anish18.classflow.core.designsystem.glass.agsl.components.liquidMenuItemReveal
import com.anish18.classflow.core.designsystem.glass.agsl.drawLiquidGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.applyFloatingChromeGlass
import com.anish18.classflow.core.designsystem.glass.agsl.effects.floatingChromeDepthShadow
import com.anish18.classflow.core.designsystem.glass.agsl.effects.glassFallbackSpecular
import com.anish18.classflow.core.designsystem.glass.agsl.effects.glassFallbackSurfaceColor
import com.anish18.classflow.core.designsystem.glass.agsl.shapes.LiquidCapsule
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.layerBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberCombinedBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.backdrops.rememberLayerBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.drawBackdrop
import com.anish18.classflow.core.designsystem.glass.engine.effects.blur
import com.anish18.classflow.core.designsystem.glass.engine.effects.lens
import com.anish18.classflow.core.designsystem.glass.engine.effects.vibrancy
import com.anish18.classflow.core.designsystem.glass.engine.highlight.Highlight
import com.anish18.classflow.core.designsystem.glass.shapes.Capsule
import com.anish18.classflow.core.designsystem.icons.AppIcons
import com.anish18.classflow.core.designsystem.theme.*
import com.anish18.classflow.features.deadlines.ExamDetailsLiquidDialog
import com.anish18.classflow.features.holidays.AddHolidayLiquidDialog
import java.io.File
import java.io.FileOutputStream
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlinx.coroutines.launch

internal data class WeekPlacedItem(
    val item: WeekGridItem,
    val columnIndex: Int,
    val laneCount: Int
)

internal fun layoutWeekDayItems(items: List<WeekGridItem>): List<WeekPlacedItem> {
    if (items.isEmpty()) return emptyList()
    val sorted = items.sortedWith(compareBy<WeekGridItem>({ it.startMin }, { it.endMin }, { it.id }))
    val result = mutableListOf<WeekPlacedItem>()

    val clusters = mutableListOf<List<WeekGridItem>>()
    var currentCluster = mutableListOf<WeekGridItem>()
    var clusterEnd = Int.MIN_VALUE

    for (item in sorted) {
        if (currentCluster.isEmpty()) {
            currentCluster.add(item)
            clusterEnd = item.endMin
        } else if (item.startMin < clusterEnd) {
            currentCluster.add(item)
            clusterEnd = maxOf(clusterEnd, item.endMin)
        } else {
            clusters.add(currentCluster)
            currentCluster = mutableListOf(item)
            clusterEnd = item.endMin
        }
    }
    if (currentCluster.isNotEmpty()) {
        clusters.add(currentCluster)
    }

    for (cluster in clusters) {
        val laneEnds = mutableListOf<Int>()
        val assigned = mutableListOf<Pair<WeekGridItem, Int>>()
        for (item in cluster) {
            var laneIndex = -1
            for (i in laneEnds.indices) {
                if (laneEnds[i] <= item.startMin) {
                    laneIndex = i
                    laneEnds[i] = item.endMin
                    break
                }
            }
            if (laneIndex == -1) {
                laneIndex = laneEnds.size
                laneEnds.add(item.endMin)
            }
            assigned.add(item to laneIndex)
        }
        val laneCount = laneEnds.size.coerceAtLeast(1)
        for ((item, laneIdx) in assigned) {
            result.add(WeekPlacedItem(item = item, columnIndex = laneIdx, laneCount = laneCount))
        }
    }

    return result
}

internal fun timeToMinutes(timeStr: String): Int {
    return try {
        val cleanTime = timeStr.trim()
        val parts = cleanTime.split(":")
        var hours = parts[0].toInt()

        val secondPart = parts[1]
        val minutes = secondPart.filter { it.isDigit() }.toInt()

        if (cleanTime.contains("PM", ignoreCase = true)) {
            if (hours < 12) {
                hours += 12
            }
        } else if (cleanTime.contains("AM", ignoreCase = true)) {
            if (hours == 12) {
                hours = 0
            }
        }
        hours * 60 + minutes
    } catch (e: Exception) {
        0
    }
}

internal fun captureAndShareScreenshot(context: Context, view: View, bounds: Rect?) {
    try {
        fun Context.findActivity(): Activity? = when (this) {
            is Activity -> this
            is ContextWrapper -> baseContext.findActivity()
            else -> null
        }

        val activity = context.findActivity()
        if (activity == null) {
            Toast.makeText(context, "Could not find Activity", Toast.LENGTH_SHORT).show()
            return
        }

        val window = activity.window

        val density = context.resources.displayMetrics.density
        val bottomBarHeightPx = (74 * density).toInt()
        val navBarInsets = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            view.rootWindowInsets?.getInsets(android.view.WindowInsets.Type.navigationBars())?.bottom ?: 0
        } else {
            @Suppress("DEPRECATION")
            view.rootWindowInsets?.stableInsetBottom ?: 0
        }
        val cropBottomAmount = bottomBarHeightPx + navBarInsets

        val rect = if (bounds != null) {
            val cropBottom = (bounds.bottom - cropBottomAmount).toInt()
            android.graphics.Rect(
                bounds.left.toInt(),
                bounds.top.toInt(),
                bounds.right.toInt(),
                maxOf(bounds.top.toInt() + 10, cropBottom)
            )
        } else {
            val locationOfViewInWindow = IntArray(2)
            view.getLocationInWindow(locationOfViewInWindow)
            val fullHeight = view.height - cropBottomAmount
            android.graphics.Rect(
                locationOfViewInWindow[0],
                locationOfViewInWindow[1],
                locationOfViewInWindow[0] + view.width,
                locationOfViewInWindow[1] + maxOf(10, fullHeight)
            )
        }

        val width = rect.width()
        val height = rect.height()
        val bitmap = createBitmap(width, height)

        PixelCopy.request(
            window,
            rect,
            bitmap,
            { copyResult ->
                if (copyResult == PixelCopy.SUCCESS) {
                    saveAndShare(context, bitmap)
                } else {
                    fallbackCaptureAndShare(context, view, bounds)
                }
            },
            Handler(Looper.getMainLooper())
        )
    } catch (e: Exception) {
        android.util.Log.e("ScheduleScreen", "Failed screenshot capture", e)
        fallbackCaptureAndShare(context, view, bounds)
    }
}

private fun fallbackCaptureAndShare(context: Context, view: View, bounds: Rect?) {
    try {
        val fullBitmap = createBitmap(view.width, view.height)
        val canvas = Canvas(fullBitmap)
        view.draw(canvas)

        val density = context.resources.displayMetrics.density
        val bottomBarHeightPx = (74 * density).toInt()
        val navBarInsets = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            view.rootWindowInsets?.getInsets(android.view.WindowInsets.Type.navigationBars())?.bottom ?: 0
        } else {
            @Suppress("DEPRECATION")
            view.rootWindowInsets?.stableInsetBottom ?: 0
        }
        val cropBottomAmount = bottomBarHeightPx + navBarInsets

        val croppedBitmap = if (bounds != null) {
            val cropBottom = (bounds.bottom - cropBottomAmount).toInt()
            val left = bounds.left.toInt().coerceIn(0, view.width - 1)
            val top = bounds.top.toInt().coerceIn(0, view.height - 1)
            val right = bounds.right.toInt().coerceIn(left + 1, view.width)
            val bottom = cropBottom.coerceIn(top + 1, view.height)
            Bitmap.createBitmap(fullBitmap, left, top, right - left, bottom - top)
        } else {
            val croppedHeight = (view.height - cropBottomAmount).coerceIn(1, view.height)
            Bitmap.createBitmap(fullBitmap, 0, 0, view.width, croppedHeight)
        }

        saveAndShare(context, croppedBitmap)
    } catch (e: Exception) {
        android.util.Log.e("ScheduleScreen", "Fallback capture failed", e)
        Toast.makeText(context, "Failed to capture schedule", Toast.LENGTH_SHORT).show()
    }
}

private fun saveAndShare(context: Context, bitmap: Bitmap) {
    try {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val imageFile = File(exportDir, "week_schedule.png")
        FileOutputStream(imageFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            imageFile
        )

        if (contentUri != null) {
            val shareIntent = Intent().apply {
                action = Intent.ACTION_SEND
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra(Intent.EXTRA_STREAM, contentUri)
                type = "image/png"
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Week Schedule"))
        }
    } catch (e: Exception) {
        android.util.Log.e("ScheduleScreen", "Failed saving or sharing screenshot", e)
        Toast.makeText(context, "Failed to share schedule image", Toast.LENGTH_SHORT).show()
    }
}

@Composable
internal fun WeekViewModePillContent(
    icon: ImageVector,
    isDark: Boolean
) {
    val contentTint = if (isDark) Color.White.copy(alpha = 0.94f) else Color(0xFF1C1C1E)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentTint,
            modifier = Modifier.size(16.5.dp)
        )
        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = if (isDark) Color.White.copy(alpha = 0.65f) else Color.Black.copy(alpha = 0.55f),
            modifier = Modifier.size(14.dp)
        )
    }
}

internal data class WeekBlockStyle(
    val accent: Color,
    val fill: Color,
    val border: Color,
    val stripe: Color,
    val title: Color,
    val expandedTitle: Color,
    val subtitle: Color
)

internal fun weekBlockStyle(
    baseColor: Color,
    isDark: Boolean,
    isSuspended: Boolean,
    isEmphasizedBorder: Boolean = false,
    isExam: Boolean = false
): WeekBlockStyle {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(baseColor.toArgb(), hsv)
    val hue = hsv[0]
    val origSat = hsv[1]
    val origVal = hsv[2]
    val isChromatic = origSat > 0.12f

    return if (isDark) {
        val accentSat = if (isChromatic) (origSat * 1.06f).coerceIn(0.58f, 0.92f) else origSat
        val accentVal = origVal.coerceAtLeast(0.96f)
        val accent = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, accentSat, accentVal)))
        val fillAlpha = when {
            isSuspended -> 0.16f
            isExam -> 0.38f
            else -> 0.32f
        }
        val borderAlpha = when {
            isEmphasizedBorder -> 0.78f
            isSuspended -> 0.22f
            isExam -> 0.48f
            else -> 0.38f
        }
        val title = lerp(accent, Color.White, 0.56f).copy(alpha = if (isSuspended) 0.62f else 1f)
        val subtitle = lerp(accent, Color.White, 0.76f).copy(alpha = if (isSuspended) 0.48f else 0.88f)
        WeekBlockStyle(
            accent = accent,
            fill = accent.copy(alpha = fillAlpha),
            border = accent.copy(alpha = borderAlpha),
            stripe = accent.copy(alpha = if (isSuspended) 0.50f else 0.96f),
            title = title,
            expandedTitle = Color.White.copy(alpha = if (isSuspended) 0.64f else 0.98f),
            subtitle = subtitle
        )
    } else {
        val accentSat = if (isChromatic) (origSat * 1.05f).coerceIn(0.50f, 0.92f) else origSat
        val accentVal = origVal.coerceAtMost(0.88f)
        val accent = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, accentSat, accentVal)))
        val fillAlpha = when {
            isSuspended -> 0.11f
            isExam -> 0.26f
            else -> 0.21f
        }
        val borderAlpha = when {
            isEmphasizedBorder -> 0.62f
            isSuspended -> 0.18f
            isExam -> 0.34f
            else -> 0.26f
        }
        val titleSat = if (isChromatic) origSat.coerceAtLeast(0.68f) else origSat
        val titleVal = origVal.coerceAtMost(0.42f)
        val title = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, titleSat, titleVal)))
            .copy(alpha = if (isSuspended) 0.58f else 1f)
        WeekBlockStyle(
            accent = accent,
            fill = accent.copy(alpha = fillAlpha),
            border = accent.copy(alpha = borderAlpha),
            stripe = accent.copy(alpha = if (isSuspended) 0.45f else 0.95f),
            title = title,
            expandedTitle = Color(0xFF111113).copy(alpha = if (isSuspended) 0.58f else 0.96f),
            subtitle = lerp(title, Color(0xFF18181A), 0.28f).copy(alpha = if (isSuspended) 0.46f else 0.82f)
        )
    }
}
