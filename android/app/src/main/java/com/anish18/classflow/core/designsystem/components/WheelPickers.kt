package com.anish18.classflow.core.designsystem.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.anish18.classflow.core.designsystem.theme.*
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private val WHEEL_HOURS_12 = listOf("12","01","02","03","04","05","06","07","08","09","10","11")
private val WHEEL_MINUTES = (0..59).map { String.format(Locale.US, "%02d", it) }
private val WHEEL_AM_PM = listOf("AM", "PM")
private val WHEEL_MONTHS = listOf("Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec")
private val WHEEL_DAYS = (1..31).map { String.format(Locale.US, "%02d", it) }

private fun buildYearRange(anchorYear: Int): List<String> {
    val currentYear = LocalDate.now().year
    val start = minOf(currentYear - 5, anchorYear - 2)
    val end = maxOf(currentYear + 10, anchorYear + 2)
    return (start..end).map { it.toString() }
}

// ---------------------------------------------------------------------------
// Reusable drum-roll wheel picker
// ---------------------------------------------------------------------------
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WheelPicker(
    items: List<String>,
    initialIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    width: androidx.compose.ui.unit.Dp = 72.dp,
    itemHeight: androidx.compose.ui.unit.Dp = 36.dp,
    selectedFontSize: androidx.compose.ui.unit.TextUnit = 20.sp,
    unselectedFontSize: androidx.compose.ui.unit.TextUnit = 11.sp,
    letterSpacing: androidx.compose.ui.unit.TextUnit = 1.sp,
    label: String? = null
) {
    val density = LocalDensity.current
    val itemHeightPx = with(density) { itemHeight.toPx() }.coerceAtLeast(1f)
    val maxIdx = (items.size - 1).coerceAtLeast(0)
    val safeInitial = initialIndex.coerceIn(0, maxIdx)

    val paddedItems = remember(items) { listOf("") + items + listOf("") }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeInitial)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    LaunchedEffect(safeInitial, items.size) {
        if (listState.firstVisibleItemIndex != safeInitial) {
            listState.scrollToItem(safeInitial)
        }
    }

    LaunchedEffect(listState, items.size) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { idx ->
                if (idx in items.indices) onItemSelected(idx)
            }
    }

    val currentValue by remember(items) {
        derivedStateOf { items.getOrNull(listState.firstVisibleItemIndex).orEmpty() }
    }

    Box(
        modifier = modifier
            .height(itemHeight * 3)
            .width(width)
            .semantics {
                if (label != null) {
                    contentDescription = label
                }
                stateDescription = currentValue
            },
        contentAlignment = Alignment.Center
    ) {
        // Premium gradient highlight capsule for the selected slot
        val isDark = ThemeState.isDark
        // iOS 27 Liquid Glass cylindrical lens slot
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.05f),
                            if (isDark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.02f)
                        )
                    ),
                    shape = CircleShape
                )
                .border(
                    width = 0.8.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            if (isDark) Color.White.copy(alpha = 0.32f) else Color.White.copy(alpha = 0.80f),
                            if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f)
                        )
                    ),
                    shape = CircleShape
                )
        )

        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            itemsIndexed(paddedItems) { index, item ->
                // Smooth fractional distance from center, interpolated per-scroll-pixel
                val distFromCenter by remember {
                    derivedStateOf {
                        val firstIdx = listState.firstVisibleItemIndex
                        val firstOffset = listState.firstVisibleItemScrollOffset
                        (index - 1 - firstIdx).toFloat() - (firstOffset / itemHeightPx)
                    }
                }

                val absDist = abs(distFromCenter).coerceIn(0f, 1f)
                // iOS convex optical lens magnification: center item expands to 1.12x, adjacent items shrink to 62%
                val scale = lerp(1.12f, 0.62f, absDist)
                val alpha = lerp(1f, 0.22f, absDist)
                val isSelected = absDist < 0.45f

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (item.isNotEmpty()) {
                        Text(
                            text = item,
                            color = TextPrimary,
                            fontSize = if (isSelected) selectedFontSize else unselectedFontSize,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            letterSpacing = if (isSelected) letterSpacing else 0.sp
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Content-only composables — embed inside any existing LiquidDialog
// ---------------------------------------------------------------------------

/**
 * Time picker content to be placed INSIDE an existing LiquidDialog.
 * Call this with AnimatedContent so it slides in/out within the same
 * glass card, keeping only one GLSurfaceView active at all times.
 */
@Composable
fun WheelTimePickerContent(
    initialHour: Int,   // 24-hour (0..23)
    initialMinute: Int,
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (hour24: Int, minute: Int) -> Unit
) {
    val isDark = ThemeState.isDark
    val safeHour = initialHour.coerceIn(0, 23)
    val safeMinute = initialMinute.coerceIn(0, 59)

    val initialIsPm = safeHour >= 12
    var selectedHourIndex   by remember(safeHour) { mutableIntStateOf(safeHour % 12) }
    var selectedMinuteIndex by remember(safeMinute) { mutableIntStateOf(safeMinute) }
    var selectedAmPmIndex   by remember(safeHour) { mutableIntStateOf(if (initialIsPm) 1 else 0) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(top = 18.dp, bottom = 12.dp, start = 14.dp, end = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Centered iOS title
        Text(
            text = title,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 17.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color.White else Color(0xFF1C1C1E),
                letterSpacing = (-0.3).sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            ),
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )

        // Concentric Glass Wheel Container Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            CardBackground.copy(alpha = if (isDark) 0.55f else 0.35f),
                            CardBackground.copy(alpha = if (isDark) 0.35f else 0.20f)
                        )
                    ),
                    shape = RoundedCornerShape(32.dp)
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f),
                            WaterBlue.copy(alpha = 0.18f)
                        )
                    ),
                    shape = RoundedCornerShape(32.dp)
                )
                .padding(vertical = 14.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val itemH = 36.dp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WheelPicker(
                    items = WHEEL_HOURS_12,
                    initialIndex = selectedHourIndex,
                    onItemSelected = { selectedHourIndex = it },
                    width = 82.dp,
                    itemHeight = itemH,
                    selectedFontSize = 23.sp,
                    unselectedFontSize = 12.sp,
                    letterSpacing = 1.sp,
                    label = "Hour"
                )
                Spacer(Modifier.width(4.dp))
                Text(":", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(4.dp))
                WheelPicker(
                    items = WHEEL_MINUTES,
                    initialIndex = selectedMinuteIndex,
                    onItemSelected = { selectedMinuteIndex = it },
                    width = 82.dp,
                    itemHeight = itemH,
                    selectedFontSize = 23.sp,
                    unselectedFontSize = 12.sp,
                    letterSpacing = 1.sp,
                    label = "Minute"
                )
                Spacer(Modifier.width(8.dp))
                WheelPicker(
                    items = WHEEL_AM_PM,
                    initialIndex = selectedAmPmIndex,
                    onItemSelected = { selectedAmPmIndex = it },
                    width = 60.dp,
                    itemHeight = itemH,
                    selectedFontSize = 16.5.sp,
                    unselectedFontSize = 10.5.sp,
                    letterSpacing = 1.sp,
                    label = "AM or PM"
                )
            }
        }

        // Action Buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidDialogButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            ) {
                Text("Cancel", color = TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            LiquidDialogButton(
                onClick = {
                    val hour24 = when {
                        selectedAmPmIndex == 0 -> if (selectedHourIndex == 0) 0  else selectedHourIndex
                        else                   -> if (selectedHourIndex == 0) 12 else selectedHourIndex + 12
                    }
                    onConfirm(hour24, selectedMinuteIndex)
                },
                isPrimary = true,
                accentColor = WaterBlue,
                modifier = Modifier.weight(1f)
            ) {
                Text("Confirm", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Date picker content to be placed INSIDE an existing LiquidDialog.
 */
@Composable
fun WheelDatePickerContent(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val isDark = ThemeState.isDark
    val years = remember(initialDate.year) { buildYearRange(initialDate.year) }

    var selectedMonthIndex by remember(initialDate) { mutableIntStateOf(initialDate.monthValue - 1) }
    var selectedDayIndex   by remember(initialDate) { mutableIntStateOf(initialDate.dayOfMonth - 1) }
    var selectedYearIndex  by remember(initialDate, years) { mutableIntStateOf(years.indexOf(initialDate.year.toString()).coerceAtLeast(0)) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(top = 18.dp, bottom = 12.dp, start = 14.dp, end = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Centered iOS title
        Text(
            text = "Select Date",
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 17.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color.White else Color(0xFF1C1C1E),
                letterSpacing = (-0.3).sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            ),
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )

        // Concentric Glass Wheel Container Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            CardBackground.copy(alpha = if (isDark) 0.55f else 0.35f),
                            CardBackground.copy(alpha = if (isDark) 0.35f else 0.20f)
                        )
                    ),
                    shape = RoundedCornerShape(32.dp)
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f),
                            WaterBlue.copy(alpha = 0.18f)
                        )
                    ),
                    shape = RoundedCornerShape(32.dp)
                )
                .padding(vertical = 14.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val itemH = 36.dp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WheelPicker(
                    items = WHEEL_MONTHS,
                    initialIndex = selectedMonthIndex,
                    onItemSelected = { selectedMonthIndex = it },
                    width = 94.dp,
                    itemHeight = itemH,
                    selectedFontSize = 23.sp,
                    unselectedFontSize = 12.5.sp,
                    letterSpacing = 1.sp,
                    label = "Month"
                )
                Spacer(Modifier.width(8.dp))
                WheelPicker(
                    items = WHEEL_DAYS,
                    initialIndex = selectedDayIndex,
                    onItemSelected = { selectedDayIndex = it },
                    width = 78.dp,
                    itemHeight = itemH,
                    selectedFontSize = 23.sp,
                    unselectedFontSize = 12.5.sp,
                    letterSpacing = 1.sp,
                    label = "Day"
                )
                Spacer(Modifier.width(8.dp))
                WheelPicker(
                    items = years,
                    initialIndex = selectedYearIndex,
                    onItemSelected = { selectedYearIndex = it },
                    width = 98.dp,
                    itemHeight = itemH,
                    selectedFontSize = 23.sp,
                    unselectedFontSize = 12.5.sp,
                    letterSpacing = 1.sp,
                    label = "Year"
                )
            }
        }

        // Action Buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidDialogButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            ) {
                Text("Cancel", color = TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            LiquidDialogButton(
                onClick = {
                    val year  = years[selectedYearIndex].toInt()
                    val month = selectedMonthIndex + 1
                    val max   = java.time.YearMonth.of(year, month).lengthOfMonth()
                    val day   = (selectedDayIndex + 1).coerceAtMost(max)
                    onConfirm(LocalDate.of(year, month, day))
                },
                isPrimary = true,
                accentColor = WaterBlue,
                modifier = Modifier.weight(1f)
            ) {
                Text("Confirm", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun PickerDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit
) {
    LiquidDialog(
        visible = visible,
        onDismissRequest = onDismissRequest,
        modifier = Modifier.fillMaxWidth(),
        captureEnabled = true,
        containerColor = liquidIosSheetBackground(),
        solidContainer = true
    ) {
        content()
    }
}

@Composable
fun WheelDatePickerDialog(
    visible: Boolean = true,
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    PickerDialog(visible = visible, onDismissRequest = onDismiss) {
        WheelDatePickerContent(
            initialDate = initialDate,
            onDismiss = onDismiss,
            onConfirm = onConfirm
        )
    }
}

@Composable
fun WheelTimePickerDialog(
    visible: Boolean = true,
    initialHour: Int,
    initialMinute: Int,
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    PickerDialog(visible = visible, onDismissRequest = onDismiss) {
        WheelTimePickerContent(
            initialHour = initialHour,
            initialMinute = initialMinute,
            title = title,
            onDismiss = onDismiss,
            onConfirm = onConfirm
        )
    }
}

@Composable
fun WheelDatePickerInline(
    initialDate: LocalDate,
    onDateChanged: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val years = remember(initialDate.year) { buildYearRange(initialDate.year) }

    var selectedMonthIndex by remember { mutableIntStateOf(initialDate.monthValue - 1) }
    var selectedDayIndex   by remember { mutableIntStateOf(initialDate.dayOfMonth - 1) }
    var selectedYearIndex  by remember(years) { mutableIntStateOf(years.indexOf(initialDate.year.toString()).coerceAtLeast(0)) }

    LaunchedEffect(initialDate, years) {
        val targetYearIdx = years.indexOf(initialDate.year.toString()).coerceAtLeast(0)
        if (selectedMonthIndex != initialDate.monthValue - 1) selectedMonthIndex = initialDate.monthValue - 1
        if (selectedDayIndex != initialDate.dayOfMonth - 1) selectedDayIndex = initialDate.dayOfMonth - 1
        if (selectedYearIndex != targetYearIdx) selectedYearIndex = targetYearIdx
    }

    var didInitDate by remember { mutableStateOf(false) }
    LaunchedEffect(selectedMonthIndex, selectedDayIndex, selectedYearIndex) {
        if (!didInitDate) {
            didInitDate = true
            return@LaunchedEffect
        }
        val year  = years[selectedYearIndex].toInt()
        val month = selectedMonthIndex + 1
        val max   = java.time.YearMonth.of(year, month).lengthOfMonth()
        val day   = (selectedDayIndex + 1).coerceAtMost(max)
        onDateChanged(LocalDate.of(year, month, day))
    }

    val itemH = 30.dp
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        WheelPicker(
            items = WHEEL_MONTHS,
            initialIndex = selectedMonthIndex,
            onItemSelected = { selectedMonthIndex = it },
            width = 82.dp,
            itemHeight = itemH,
            selectedFontSize = 22.sp,
            unselectedFontSize = 11.5.sp,
            letterSpacing = 1.sp,
            label = "Month"
        )
        Spacer(Modifier.width(8.dp))
        WheelPicker(
            items = WHEEL_DAYS,
            initialIndex = selectedDayIndex,
            onItemSelected = { selectedDayIndex = it },
            width = 72.dp,
            itemHeight = itemH,
            selectedFontSize = 22.sp,
            unselectedFontSize = 11.5.sp,
            letterSpacing = 1.sp,
            label = "Day"
        )
        Spacer(Modifier.width(8.dp))
        WheelPicker(
            items = years,
            initialIndex = selectedYearIndex,
            onItemSelected = { selectedYearIndex = it },
            width = 86.dp,
            itemHeight = itemH,
            selectedFontSize = 22.sp,
            unselectedFontSize = 11.5.sp,
            letterSpacing = 1.sp,
            label = "Year"
        )
    }
}

@Composable
fun WheelTimePickerInline(
    initialHour: Int,
    initialMinute: Int,
    onTimeChanged: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeHour = initialHour.coerceIn(0, 23)
    val safeMinute = initialMinute.coerceIn(0, 59)
    val initialIsPm = safeHour >= 12
    var selectedHourIndex   by remember { mutableIntStateOf(safeHour % 12) }
    var selectedMinuteIndex by remember { mutableIntStateOf(safeMinute) }
    var selectedAmPmIndex   by remember { mutableIntStateOf(if (initialIsPm) 1 else 0) }

    LaunchedEffect(safeHour, safeMinute) {
        val targetH = safeHour % 12
        val targetAmPm = if (safeHour >= 12) 1 else 0
        if (selectedHourIndex != targetH) selectedHourIndex = targetH
        if (selectedMinuteIndex != safeMinute) selectedMinuteIndex = safeMinute
        if (selectedAmPmIndex != targetAmPm) selectedAmPmIndex = targetAmPm
    }

    var didInitTime by remember { mutableStateOf(false) }
    LaunchedEffect(selectedHourIndex, selectedMinuteIndex, selectedAmPmIndex) {
        if (!didInitTime) {
            didInitTime = true
            return@LaunchedEffect
        }
        val hour24 = when {
            selectedAmPmIndex == 0 -> if (selectedHourIndex == 0) 0  else selectedHourIndex
            else                   -> if (selectedHourIndex == 0) 12 else selectedHourIndex + 12
        }
        onTimeChanged(hour24, selectedMinuteIndex)
    }

    val itemH = 30.dp

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        WheelPicker(
            items = WHEEL_HOURS_12,
            initialIndex = selectedHourIndex,
            onItemSelected = { selectedHourIndex = it },
            width = 72.dp,
            itemHeight = itemH,
            selectedFontSize = 22.sp,
            unselectedFontSize = 11.5.sp,
            letterSpacing = 1.sp,
            label = "Hour"
        )
        Spacer(Modifier.width(3.dp))
        Text(":", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.width(3.dp))
        WheelPicker(
            items = WHEEL_MINUTES,
            initialIndex = selectedMinuteIndex,
            onItemSelected = { selectedMinuteIndex = it },
            width = 72.dp,
            itemHeight = itemH,
            selectedFontSize = 22.sp,
            unselectedFontSize = 11.5.sp,
            letterSpacing = 1.sp,
            label = "Minute"
        )
        Spacer(Modifier.width(6.dp))
        WheelPicker(
            items = WHEEL_AM_PM,
            initialIndex = selectedAmPmIndex,
            onItemSelected = { selectedAmPmIndex = it },
            width = 52.dp,
            itemHeight = itemH,
            selectedFontSize = 15.sp,
            unselectedFontSize = 10.sp,
            letterSpacing = 1.sp,
            label = "AM or PM"
        )
    }
}
