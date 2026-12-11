package com.tapocdev.packpulse.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.reminders.GrowthReminderConfig
import com.tapocdev.packpulse.reminders.GrowthReminderNotificationManager
import java.text.DateFormat
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun GrowthReminderScheduleCard(
    dog: DogProfile,
    reminderConfig: GrowthReminderConfig,
    canScheduleExactAlarms: Boolean,
    onTakeGrowthPhotoClick: () -> Unit,
    onScheduleReminder: (intervalDays: Int, hourOfDay: Int, minute: Int) -> Unit,
    onDisableReminder: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasNotificationPermission by remember {
        mutableStateOf(GrowthReminderNotificationManager.hasNotificationPermission(context))
    }
    var pendingEnableAfterPermission by remember { mutableStateOf(false) }
    var showTimePicker by rememberSaveable(dog.id) { mutableStateOf(false) }

    // Refresh permission state when returning from system Settings
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            hasNotificationPermission = GrowthReminderNotificationManager.hasNotificationPermission(context)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (pendingEnableAfterPermission) {
            pendingEnableAfterPermission = false
            onScheduleReminder(
                reminderConfig.intervalDays,
                reminderConfig.hourOfDay,
                reminderConfig.minute
            )
        }
    }

    val dateTimeFormatter = remember {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    }
    val timeDisplay = remember(reminderConfig.hourOfDay, reminderConfig.minute) {
        formatReminderClockTime(reminderConfig.hourOfDay, reminderConfig.minute)
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (reminderConfig.enabled) {
                            Icons.Default.NotificationsActive
                        } else {
                            Icons.Default.NotificationsOff
                        },
                        contentDescription = null,
                        tint = if (reminderConfig.enabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Column {
                        Text(
                            text = "Facial Growth Photo Log",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (reminderConfig.enabled && reminderConfig.nextTriggerEpochMs != null) {
                                "Next reminder: ${dateTimeFormatter.format(Date(reminderConfig.nextTriggerEpochMs))}"
                            } else {
                                "Scheduled reminders off for ${dog.name}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = onTakeGrowthPhotoClick,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Take Growth Photo")
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Recurring Photo Reminder",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "AlarmManager + WorkManager backup • $timeDisplay",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = reminderConfig.enabled,
                    onCheckedChange = { shouldEnable ->
                        if (shouldEnable) {
                            if (!hasNotificationPermission) {
                                pendingEnableAfterPermission = true
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onScheduleReminder(
                                    reminderConfig.intervalDays,
                                    reminderConfig.hourOfDay,
                                    reminderConfig.minute
                                )
                            }
                        } else {
                            onDisableReminder()
                        }
                    }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Reminder Interval",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GrowthReminderConfig.presetIntervalDays.forEach { days ->
                        val selected = reminderConfig.intervalDays == days
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (!hasNotificationPermission && !reminderConfig.enabled) {
                                    pendingEnableAfterPermission = true
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                onScheduleReminder(days, reminderConfig.hourOfDay, reminderConfig.minute)
                            },
                            label = { Text("Every $days days") }
                        )
                    }

                    FilterChip(
                        selected = false,
                        onClick = { showTimePicker = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(timeDisplay) }
                    )
                }
            }

            if (reminderConfig.enabled && !hasNotificationPermission) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Notification permission required",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Grant notifications so scheduled growth photo alerts can appear.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        TextButton(
                            onClick = {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        ) {
                            Text("Allow")
                        }
                    }
                }
            } else if (reminderConfig.enabled && !canScheduleExactAlarms) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Exact alarms restricted — using Doze-safe window + WorkManager backup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onOpenExactAlarmSettings) {
                            Text("Exact")
                        }
                    }
                }
            }
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = reminderConfig.hourOfDay,
            initialMinute = reminderConfig.minute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Reminder Time") },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showTimePicker = false
                        onScheduleReminder(
                            reminderConfig.intervalDays,
                            timePickerState.hour,
                            timePickerState.minute
                        )
                    }
                ) {
                    Text("Save Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun GrowthPhotoComparisonGallery(
    dog: DogProfile,
    photos: List<GrowthPhotoLog>,
    isWideScreen: Boolean,
    onTakeGrowthPhotoClick: () -> Unit,
    onUpdatePhotoNotes: (GrowthPhotoLog, String) -> Unit,
    onDeletePhoto: (GrowthPhotoLog) -> Unit,
    modifier: Modifier = Modifier
) {
    val chronologicalOldestFirst = remember(photos) {
        photos.sortedBy { it.timestampEpochMs }
    }
    val baselineEpochMs = chronologicalOldestFirst.firstOrNull()?.timestampEpochMs

    var newestFirst by rememberSaveable(dog.id) { mutableStateOf(true) }
    var compareLeftId by rememberSaveable(dog.id) { mutableStateOf<Long?>(null) }
    var compareRightId by rememberSaveable(dog.id) { mutableStateOf<Long?>(null) }
    var overlayBlendMode by rememberSaveable(dog.id) { mutableStateOf(false) }
    var blendRatio by rememberSaveable(dog.id) { mutableFloatStateOf(0.5f) }
    var inspectingPhotoId by rememberSaveable(dog.id) { mutableStateOf<Long?>(null) }

    val defaultLeft = chronologicalOldestFirst.firstOrNull()
    val defaultRight = chronologicalOldestFirst.lastOrNull()
    val compareLeft = photos.find { it.id == compareLeftId } ?: defaultLeft
    val compareRight = photos.find { it.id == compareRightId } ?: defaultRight

    val orderedGallery = remember(chronologicalOldestFirst, newestFirst) {
        if (newestFirst) chronologicalOldestFirst.reversed() else chronologicalOldestFirst
    }

    val inspectingPhoto = photos.find { it.id == inspectingPhotoId }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (photos.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "No facial growth photos logged yet for ${dog.name}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Capture a baseline photo now. Future captures will display a faint semi-transparent overlay of the previous photo to help keep angle and distance consistent.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(onClick = onTakeGrowthPhotoClick) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Take Baseline Photo")
                    }
                }
            }
            return
        }

        // Chronological Side-by-Side / Blend Comparison Card when 2+ photos exist
        if (photos.size >= 2 && compareLeft != null && compareRight != null) {
            GrowthPhotoCompareCard(
                leftPhoto = compareLeft,
                rightPhoto = compareRight,
                baselineEpochMs = baselineEpochMs,
                overlayBlendMode = overlayBlendMode,
                blendRatio = blendRatio,
                onToggleBlendMode = { overlayBlendMode = it },
                onBlendRatioChange = { blendRatio = it },
                onUseBaselineVsLatest = {
                    compareLeftId = chronologicalOldestFirst.firstOrNull()?.id
                    compareRightId = chronologicalOldestFirst.lastOrNull()?.id
                },
                onUsePreviousVsLatest = {
                    val count = chronologicalOldestFirst.size
                    if (count >= 2) {
                        compareLeftId = chronologicalOldestFirst[count - 2].id
                        compareRightId = chronologicalOldestFirst[count - 1].id
                    }
                }
            )
        }

        // Gallery header & chronological sort control
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Chronological Photo Gallery (${photos.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Tap any photo to inspect, edit notes, or compare",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = { newestFirst = !newestFirst }) {
                Icon(
                    imageVector = Icons.Default.SwapVert,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (newestFirst) "Newest" else "Oldest")
            }
        }

        // Adaptive multi-column gallery rows (fits cleanly inside outer LazyColumn without nested scroll)
        val columnCount = if (isWideScreen) 3 else 2
        val rows = remember(orderedGallery, columnCount) {
            orderedGallery.chunked(columnCount)
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { photo ->
                        val isCompareA = photos.size >= 2 && photo.id == compareLeft?.id
                        val isCompareB = photos.size >= 2 && photo.id == compareRight?.id
                        GrowthPhotoGalleryTile(
                            photo = photo,
                            baselineEpochMs = baselineEpochMs,
                            compareBadge = when {
                                isCompareA && isCompareB -> "A / B"
                                isCompareA -> "Compare A"
                                isCompareB -> "Compare B"
                                else -> null
                            },
                            onClick = { inspectingPhotoId = photo.id },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columnCount - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (inspectingPhoto != null) {
        GrowthPhotoDetailDialog(
            photo = inspectingPhoto,
            baselineEpochMs = baselineEpochMs,
            canCompare = photos.size >= 2,
            onDismiss = { inspectingPhotoId = null },
            onSaveNotes = { updatedNotes ->
                onUpdatePhotoNotes(inspectingPhoto, updatedNotes)
                inspectingPhotoId = null
            },
            onSetCompareA = {
                compareLeftId = inspectingPhoto.id
                inspectingPhotoId = null
            },
            onSetCompareB = {
                compareRightId = inspectingPhoto.id
                inspectingPhotoId = null
            },
            onDelete = {
                onDeletePhoto(inspectingPhoto)
                inspectingPhotoId = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GrowthPhotoCompareCard(
    leftPhoto: GrowthPhotoLog,
    rightPhoto: GrowthPhotoLog,
    baselineEpochMs: Long?,
    overlayBlendMode: Boolean,
    blendRatio: Float,
    onToggleBlendMode: (Boolean) -> Unit,
    onBlendRatioChange: (Float) -> Unit,
    onUseBaselineVsLatest: () -> Unit,
    onUsePreviousVsLatest: () -> Unit
) {
    val leftBitmap by rememberLocalImageBitmap(leftPhoto.photoPath, maxDimensionPx = 1024)
    val rightBitmap by rememberLocalImageBitmap(rightPhoto.photoPath, maxDimensionPx = 1024)
    val dateFormatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    val deltaDays = remember(leftPhoto.timestampEpochMs, rightPhoto.timestampEpochMs) {
        val diffMs = kotlin.math.abs(rightPhoto.timestampEpochMs - leftPhoto.timestampEpochMs)
        TimeUnit.MILLISECONDS.toDays(diffMs)
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Compare,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Side-by-Side Comparison",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (deltaDays == 0L) "Same day" else "$deltaDays days apart",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = !overlayBlendMode,
                    onClick = { onToggleBlendMode(false) },
                    label = { Text("Side-by-Side") }
                )
                FilterChip(
                    selected = overlayBlendMode,
                    onClick = { onToggleBlendMode(true) },
                    label = { Text("Overlay Blend") }
                )
                OutlinedButton(
                    onClick = onUseBaselineVsLatest,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("Baseline vs Latest", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onUsePreviousVsLatest,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("Previous vs Latest", style = MaterialTheme.typography.labelSmall)
                }
            }

            if (overlayBlendMode && leftBitmap != null && rightBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.scrim)
                ) {
                    Image(
                        bitmap = leftBitmap!!,
                        contentDescription = "Comparison photo A",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Image(
                        bitmap = rightBitmap!!,
                        contentDescription = "Comparison photo B",
                        contentScale = ContentScale.Crop,
                        alpha = blendRatio,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "A: ${dateFormatter.format(Date(leftPhoto.timestampEpochMs))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "B: ${dateFormatter.format(Date(rightPhoto.timestampEpochMs))} (${(blendRatio * 100).toInt()}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Slider(
                    value = blendRatio,
                    onValueChange = onBlendRatioChange,
                    valueRange = 0f..1f
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ComparisonSlot(
                        slotLabel = "A • ${formatRelativeGrowthDay(leftPhoto.timestampEpochMs, baselineEpochMs)}",
                        dateLabel = dateFormatter.format(Date(leftPhoto.timestampEpochMs)),
                        notes = leftPhoto.notes,
                        bitmap = leftBitmap,
                        modifier = Modifier.weight(1f)
                    )
                    ComparisonSlot(
                        slotLabel = "B • ${formatRelativeGrowthDay(rightPhoto.timestampEpochMs, baselineEpochMs)}",
                        dateLabel = dateFormatter.format(Date(rightPhoto.timestampEpochMs)),
                        notes = rightPhoto.notes,
                        bitmap = rightBitmap,
                        highlight = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ComparisonSlot(
    slotLabel: String,
    dateLabel: String,
    notes: String,
    bitmap: androidx.compose.ui.graphics.ImageBitmap?,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = slotLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "$slotLabel photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = dateLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium
        )
        if (notes.isNotBlank()) {
            Text(
                text = notes,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GrowthPhotoGalleryTile(
    photo: GrowthPhotoLog,
    baselineEpochMs: Long?,
    compareBadge: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bitmap by rememberLocalImageBitmap(photo.photoPath, maxDimensionPx = 640)
    val dateFormatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    val timeFormatter = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    val relativeLabel = remember(photo.timestampEpochMs, baselineEpochMs) {
        formatRelativeGrowthDay(photo.timestampEpochMs, baselineEpochMs)
    }

    Card(
        border = if (compareBadge != null) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap!!,
                        contentDescription = "Facial growth photo from ${dateFormatter.format(Date(photo.timestampEpochMs))}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.88f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = relativeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                if (compareBadge != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = compareBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = dateFormatter.format(Date(photo.timestampEpochMs)),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = timeFormatter.format(Date(photo.timestampEpochMs)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = photo.notes.ifBlank { "No notes — tap to add" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (photo.notes.isNotBlank()) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun GrowthPhotoDetailDialog(
    photo: GrowthPhotoLog,
    baselineEpochMs: Long?,
    canCompare: Boolean,
    onDismiss: () -> Unit,
    onSaveNotes: (String) -> Unit,
    onSetCompareA: () -> Unit,
    onSetCompareB: () -> Unit,
    onDelete: () -> Unit
) {
    val bitmap by rememberLocalImageBitmap(photo.photoPath, maxDimensionPx = 1440)
    val dateFormatter = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    var editableNotes by rememberSaveable(photo.id) { mutableStateOf(photo.notes) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatRelativeGrowthDay(photo.timestampEpochMs, baselineEpochMs),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = dateFormatter.format(Date(photo.timestampEpochMs)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete photo",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap!!,
                        contentDescription = "Full growth photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.scrim)
                    )
                }

                if (canCompare) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSetCompareA,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Set Compare A")
                        }
                        OutlinedButton(
                            onClick = onSetCompareB,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Set Compare B")
                        }
                    }
                }

                OutlinedTextField(
                    value = editableNotes,
                    onValueChange = { editableNotes = it },
                    label = { Text("Notes") },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                if (confirmDelete) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Remove this entry?",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Row {
                                TextButton(onClick = { confirmDelete = false }) {
                                    Text("Keep")
                                }
                                TextButton(onClick = onDelete) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSaveNotes(editableNotes.trim()) }) {
                Text("Save Notes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun TodayFacialGrowthCard(
    dog: DogProfile,
    latestPhoto: GrowthPhotoLog?,
    totalPhotos: Int,
    reminderConfig: GrowthReminderConfig?,
    onTakeGrowthPhotoClick: () -> Unit,
    onOpenGalleryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestBitmap by rememberLocalImageBitmap(latestPhoto?.photoPath, maxDimensionPx = 320)
    val dateFormatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    val dateTimeFormatter = remember {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center
                ) {
                    if (latestBitmap != null) {
                        Image(
                            bitmap = latestBitmap!!,
                            contentDescription = "Latest growth photo for ${dog.name}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Facial Growth Photo Log",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (latestPhoto != null) {
                            "Last photo: ${dateFormatter.format(Date(latestPhoto.timestampEpochMs))} ($totalPhotos total)"
                        } else {
                            "No baseline photo yet for ${dog.name}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val nextTrigger = reminderConfig?.takeIf { it.enabled }?.nextTriggerEpochMs
                    Text(
                        text = if (nextTrigger != null) {
                            "Next reminder: ${dateTimeFormatter.format(Date(nextTrigger))} (every ${reminderConfig.intervalDays}d)"
                        } else {
                            "Reminder off — tap Gallery & Reminders to schedule"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (nextTrigger != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onTakeGrowthPhotoClick,
                    modifier = Modifier.weight(1.2f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Take Growth Photo")
                }
                FilledTonalButton(
                    onClick = onOpenGalleryClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Gallery")
                }
            }
        }
    }
}

fun formatRelativeGrowthDay(timestampEpochMs: Long, baselineEpochMs: Long?): String {
    if (baselineEpochMs == null) return "Day 0"
    val diffDays = TimeUnit.MILLISECONDS.toDays((timestampEpochMs - baselineEpochMs).coerceAtLeast(0L))
    return if (diffDays == 0L) "Baseline • Day 0" else "+$diffDays days"
}

fun formatReminderClockTime(hourOfDay: Int, minute: Int): String {
    val safeTime = LocalTime.of(hourOfDay.coerceIn(0, 23), minute.coerceIn(0, 59))
    return safeTime.format(DateTimeFormatter.ofPattern("h:mm a"))
}
