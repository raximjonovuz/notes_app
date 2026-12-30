package com.example.notes.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.notes.alarm.NoteAlarmScheduler
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.ui.i18n.ReminderStrings
import com.example.notes.ui.i18n.appStrings
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import com.example.notes.util.QuickReminder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderPickerSheet(
    initialReminderAt: Long?,
    initialRepeat: String,
    initialAlertMode: String,
    onDismiss: () -> Unit,
    onSave: (reminderAt: Long, repeat: String, alertMode: String) -> Unit,
    onRemove: () -> Unit
) {
    val s = appStrings().reminders
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialCal = remember(initialReminderAt) {
        Calendar.getInstance().apply {
            if (initialReminderAt != null && initialReminderAt > System.currentTimeMillis()) {
                timeInMillis = initialReminderAt
            } else {
                add(Calendar.HOUR_OF_DAY, 1)
                set(Calendar.MINUTE, (get(Calendar.MINUTE) / 5) * 5)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }
    }

    var selectedYear by remember { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var selectedMonth by remember { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }
    var selectedDay by remember { mutableIntStateOf(initialCal.get(Calendar.DAY_OF_MONTH)) }
    var displayYear by remember { mutableIntStateOf(selectedYear) }
    var displayMonth by remember { mutableIntStateOf(selectedMonth) }

    var selectedHour by remember { mutableIntStateOf(initialCal.get(Calendar.HOUR_OF_DAY)) }
    var selectedMinute by remember { mutableIntStateOf(initialCal.get(Calendar.MINUTE)) }

    var repeat by remember { mutableStateOf(initialRepeat.ifBlank { NoteAlarmScheduler.REPEAT_NONE }) }
    var alertMode by remember { mutableStateOf(initialAlertMode.ifBlank { NoteAlarmScheduler.ALERT_SOUND }) }
    var optionsMenuExpanded by remember { mutableStateOf(false) }

    val repeatLabel = when (repeat) {
        NoteAlarmScheduler.REPEAT_DAILY -> s.daily
        NoteAlarmScheduler.REPEAT_WEEKLY -> s.weekly
        else -> s.monthly.takeIf { NoteAlarmScheduler.isMonthly(repeat) }
    }
    val isAlarmMode = alertMode == NoteAlarmScheduler.ALERT_ALARM
    val selectedMillis = remember(selectedYear, selectedMonth, selectedDay, selectedHour, selectedMinute) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, selectedYear)
            set(Calendar.MONTH, selectedMonth)
            set(Calendar.DAY_OF_MONTH, selectedDay)
            set(Calendar.HOUR_OF_DAY, selectedHour)
            set(Calendar.MINUTE, selectedMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val isPastTime = selectedMillis <= System.currentTimeMillis()
    val pickerContext = androidx.compose.ui.platform.LocalContext.current

    fun saveAt(millis: Long) {
        askForExactAlarms(pickerContext)
        // The day a monthly reminder keeps follows the date picked here.
        val unchanged = millis == initialReminderAt && repeat == initialRepeat
        val rule = if (NoteAlarmScheduler.isMonthly(repeat) && !unchanged) {
            NoteAlarmScheduler.monthly(Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.DAY_OF_MONTH))
        } else {
            repeat
        }
        onSave(millis, rule, alertMode)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header row: title + overflow menu (alert type, repeat)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.pickerTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )

                Box {
                    IconButton(onClick = { optionsMenuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = s.options
                        )
                    }
                    DropdownMenu(
                        expanded = optionsMenuExpanded,
                        onDismissRequest = { optionsMenuExpanded = false }
                    ) {
                        Text(
                            text = s.alertType,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                        DropdownMenuItem(
                            text = { Text(s.notification) },
                            leadingIcon = {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                if (!isAlarmMode) Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            onClick = {
                                alertMode = NoteAlarmScheduler.ALERT_SOUND
                                optionsMenuExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(s.alarm) },
                            leadingIcon = {
                                Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                if (isAlarmMode) Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            onClick = {
                                alertMode = NoteAlarmScheduler.ALERT_ALARM
                                optionsMenuExpanded = false
                            }
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        Text(
                            text = s.repeat,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                        val repeatOptions = listOf(
                            NoteAlarmScheduler.REPEAT_NONE to s.once,
                            NoteAlarmScheduler.REPEAT_DAILY to s.daily,
                            NoteAlarmScheduler.REPEAT_WEEKLY to s.weekly,
                            NoteAlarmScheduler.REPEAT_MONTHLY to s.monthly
                        )
                        repeatOptions.forEach { (key, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                trailingIcon = {
                                    if (repeat == key || (key == NoteAlarmScheduler.REPEAT_MONTHLY && NoteAlarmScheduler.isMonthly(repeat))) Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    repeat = key
                                    optionsMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // One tap sets the reminder, no need to turn the wheels.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val evening = QuickReminder.thisEvening(System.currentTimeMillis())
                SuggestionChip(
                    onClick = { saveAt(QuickReminder.inOneHour(System.currentTimeMillis())) },
                    label = { Text(s.inOneHour) }
                )
                if (evening != null) {
                    SuggestionChip(onClick = { saveAt(evening) }, label = { Text(s.thisEvening) })
                }
                SuggestionChip(
                    onClick = { saveAt(QuickReminder.tomorrowMorning(System.currentTimeMillis())) },
                    label = { Text(s.tomorrowMorning) }
                )
            }

            // Live selected Date & Time preview banner (turns red when selected time is in the past)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isPastTime) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                val bannerContentColor = if (isPastTime) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                }
                val timeColor = if (isPastTime) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "$selectedDay ${s.monthsInDate[selectedMonth]} $selectedYear",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = bannerContentColor
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isAlarmMode) Icons.Filled.Alarm else Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = bannerContentColor.copy(alpha = 0.85f)
                            )
                            Text(
                                text = buildString {
                                    append(if (isAlarmMode) s.alarm else s.notification)
                                    if (repeatLabel != null) {
                                        append(" • ")
                                        append(repeatLabel)
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = bannerContentColor.copy(alpha = 0.85f)
                            )
                        }
                    }

                    Text(
                        text = String.format(Locale.US, "%02d:%02d", selectedHour, selectedMinute),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = timeColor
                    )
                }
            }

            // Monthly calendar picker
            CompactCalendarPicker(
                displayYear = displayYear,
                displayMonth = displayMonth,
                selectedYear = selectedYear,
                selectedMonth = selectedMonth,
                selectedDay = selectedDay,
                onPrevMonth = {
                    val c = Calendar.getInstance().apply {
                        set(Calendar.YEAR, displayYear)
                        set(Calendar.MONTH, displayMonth)
                        set(Calendar.DAY_OF_MONTH, 1)
                        add(Calendar.MONTH, -1)
                    }
                    displayYear = c.get(Calendar.YEAR)
                    displayMonth = c.get(Calendar.MONTH)
                },
                onNextMonth = {
                    val c = Calendar.getInstance().apply {
                        set(Calendar.YEAR, displayYear)
                        set(Calendar.MONTH, displayMonth)
                        set(Calendar.DAY_OF_MONTH, 1)
                        add(Calendar.MONTH, 1)
                    }
                    displayYear = c.get(Calendar.YEAR)
                    displayMonth = c.get(Calendar.MONTH)
                },
                onSelectDay = { y, m, d ->
                    selectedYear = y
                    selectedMonth = m
                    selectedDay = d
                }
            )

            // iOS-style 3D Drum 24-hour Wheel Time Picker (live scroll snap + haptic)
            DrumWheelTimePicker24h(
                hour = selectedHour,
                minute = selectedMinute,
                onHourChange = { selectedHour = it },
                onMinuteChange = { selectedMinute = it }
            )

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initialReminderAt != null) {
                    OutlinedButton(
                        onClick = onRemove,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(s.remove)
                    }
                }
                Button(
                    enabled = !isPastTime,
                    onClick = { saveAt(selectedMillis) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(appStrings().save)
                }
            }
        }
    }
}

internal fun askForExactAlarms(context: android.content.Context) {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S ||
        NoteAlarmScheduler(context).canScheduleExactAlarms()
    ) return
    runCatching {
        context.startActivity(
            android.content.Intent(
                android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                android.net.Uri.parse("package:${context.packageName}")
            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

@Composable
private fun CompactCalendarPicker(
    displayYear: Int,
    displayMonth: Int,
    selectedYear: Int,
    selectedMonth: Int,
    selectedDay: Int,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (Int, Int, Int) -> Unit
) {
    val s = appStrings().reminders
    val dayHeaders = s.weekdays

    val today = remember { Calendar.getInstance() }
    val firstOfMonth = remember(displayYear, displayMonth) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    val daysInMonth = firstOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOffset = (firstOfMonth.get(Calendar.DAY_OF_WEEK) + 5) % 7

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrevMonth, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = s.previousMonth)
                }
                Text(
                    text = "${s.months[displayMonth]} $displayYear",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = onNextMonth, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Filled.ChevronRight, contentDescription = s.nextMonth)
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                dayHeaders.forEach { d ->
                    Text(
                        text = d,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            val totalCells = ((firstDayOffset + daysInMonth + 6) / 7) * 7
            for (row in 0 until (totalCells / 7)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayNum = cellIndex - firstDayOffset + 1
                        if (dayNum in 1..daysInMonth) {
                            val isSelected =
                                displayYear == selectedYear &&
                                displayMonth == selectedMonth &&
                                dayNum == selectedDay
                            val isToday =
                                displayYear == today.get(Calendar.YEAR) &&
                                displayMonth == today.get(Calendar.MONTH) &&
                                dayNum == today.get(Calendar.DAY_OF_MONTH)

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1.15f)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                    )
                                    .then(
                                        if (isToday && !isSelected) {
                                            Modifier.border(
                                                1.dp,
                                                MaterialTheme.colorScheme.primary,
                                                CircleShape
                                            )
                                        } else Modifier
                                    )
                                    .clickable { onSelectDay(displayYear, displayMonth, dayNum) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayNum.toString(),
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1.15f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * 24-hour iOS-style 3D drum wheel picker with live snap-scroll selection,
 * looping columns (00..23 and 00..59), center highlight band, hairline ticks,
 * and subtle haptic ticks on each row change.
 */
@Composable
private fun DrumWheelTimePicker24h(
    hour: Int,
    minute: Int,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit
) {
    val itemHeight = 38.dp
    val visibleRows = 5
    val totalHeight = itemHeight * visibleRows

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(18.dp)
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeight)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            // Shared center selection band
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
            )

            // Hairline ruler ticks on left & right edges of selection band
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(5.dp)
                    .height(1.5.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(5.dp)
                    .height(1.5.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
            )

            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LoopingDrumColumn(
                    count = 24,
                    selected = hour,
                    itemHeight = itemHeight,
                    visibleRows = visibleRows,
                    onSelect = onHourChange
                )
                Text(
                    text = ":",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                LoopingDrumColumn(
                    count = 60,
                    selected = minute,
                    itemHeight = itemHeight,
                    visibleRows = visibleRows,
                    onSelect = onMinuteChange
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LoopingDrumColumn(
    count: Int,
    selected: Int,
    itemHeight: androidx.compose.ui.unit.Dp,
    visibleRows: Int,
    onSelect: (Int) -> Unit
) {
    val totalVirtualItems = count * 400
    val middleBase = (totalVirtualItems / 2) - ((totalVirtualItems / 2) % count)
    val initialIndex = middleBase + selected.coerceIn(0, count - 1)

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val itemHeightPx = with(LocalDensity.current) { itemHeight.toPx() }
    val verticalPadding = itemHeight * (visibleRows / 2)

    val currentSelected by androidx.compose.runtime.rememberUpdatedState(selected)
    val currentOnSelect by androidx.compose.runtime.rememberUpdatedState(onSelect)

    // Live-emit centered item as the user scrolls or flings!
    LaunchedEffect(listState, count, itemHeightPx) {
        snapshotFlow {
            val offsetFraction = if (itemHeightPx > 0f) {
                listState.firstVisibleItemScrollOffset / itemHeightPx
            } else 0f
            val centeredVirtual = listState.firstVisibleItemIndex + if (offsetFraction >= 0.5f) 1 else 0
            ((centeredVirtual % count) + count) % count
        }
            .distinctUntilChanged()
            .collect { value ->
                if (value != currentSelected) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentOnSelect(value)
                }
            }
    }

    LazyColumn(
        state = listState,
        flingBehavior = flingBehavior,
        contentPadding = PaddingValues(vertical = verticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(84.dp)
            .height(itemHeight * visibleRows)
    ) {
        items(totalVirtualItems) { virtualIndex ->
            val value = ((virtualIndex % count) + count) % count
            val centerPos = listState.firstVisibleItemIndex +
                (if (itemHeightPx > 0f) listState.firstVisibleItemScrollOffset / itemHeightPx else 0f)
            val distance = virtualIndex - centerPos
            val absDist = abs(distance).coerceAtMost(2.5f)

            val rotationXDeg = (distance * -20f).coerceIn(-55f, 55f)
            val alpha = (1f - absDist * 0.32f).coerceIn(0.22f, 1f)
            val scale = (1f - absDist * 0.08f).coerceIn(0.78f, 1f)
            val isCentered = absDist < 0.45f

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clickable {
                        scope.launch {
                            listState.animateScrollToItem(virtualIndex)
                        }
                    }
                    .graphicsLayer {
                        rotationX = rotationXDeg
                        this.alpha = alpha
                        scaleX = scale
                        scaleY = scale
                        cameraDistance = 12f * density
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = String.format(Locale.US, "%02d", value),
                    fontSize = if (isCentered) 22.sp else 18.sp,
                    fontWeight = if (isCentered) FontWeight.Bold else FontWeight.Normal,
                    color = if (isCentered) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

/** Human-readable short reminder badge text (e.g. "Bugun, 20:00" or "12 Dek, 09:30"). */
fun formatReminderLabel(reminderAt: Long, strings: ReminderStrings): String {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = reminderAt }
    val locale = LanguageManager.currentLocale
    val timeFmt = SimpleDateFormat("HH:mm", locale)
    val timeStr = timeFmt.format(Date(reminderAt))

    fun sameDay(a: Calendar, b: Calendar) =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    val tomorrow = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }

    return when {
        sameDay(target, now) -> "${strings.today}, $timeStr"
        sameDay(target, tomorrow) -> "${strings.tomorrow}, $timeStr"
        else -> {
            val dateFmt = SimpleDateFormat("d MMM, HH:mm", locale)
            dateFmt.format(Date(reminderAt))
        }
    }
}
