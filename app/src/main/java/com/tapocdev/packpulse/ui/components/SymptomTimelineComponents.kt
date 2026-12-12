package com.tapocdev.packpulse.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExposurePlus1
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.medical.VetSummaryPdfGenerator
import com.tapocdev.packpulse.data.storage.DogMediaStorage
import com.tapocdev.packpulse.ui.sheets.PdfPagePreviewDialog
import com.tapocdev.packpulse.ui.sheets.XrayFullScreenDialog
import com.tapocdev.packpulse.ui.viewmodel.TimelineEvent
import java.io.File
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

fun dayStartEpochMs(timestampEpochMs: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = timestampEpochMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

fun dayEndEpochMs(timestampEpochMs: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = dayStartEpochMs(timestampEpochMs)
        add(Calendar.DAY_OF_YEAR, 1)
    }
    return cal.timeInMillis
}

fun formatTimelineDayLabel(
    dayStartMs: Long,
    nowEpochMs: Long = System.currentTimeMillis()
): String {
    val todayStart = dayStartEpochMs(nowEpochMs)
    val yesterdayCal = Calendar.getInstance().apply {
        timeInMillis = todayStart
        add(Calendar.DAY_OF_YEAR, -1)
    }
    return when (dayStartMs) {
        todayStart -> "Today"
        yesterdayCal.timeInMillis -> "Yesterday"
        else -> DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(dayStartMs))
    }
}

@Composable
fun TimelineDateSectionHeader(
    dateLabel: String,
    eventCount: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        Text(
            text = "$eventCount ${if (eventCount == 1) "entry" else "entries"}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SymptomTimelineNodeRow(
    event: TimelineEvent,
    isFirst: Boolean,
    isLast: Boolean,
    onDeleteBathroomLog: (BathroomLog) -> Unit = {},
    onDeleteCoughLog: (CoughLog) -> Unit = {},
    onDeleteGrowthPhoto: (GrowthPhotoLog) -> Unit = {},
    onEditMedicalRecord: ((MedicalRecord) -> Unit)? = null,
    onDeleteMedicalRecord: (MedicalRecord) -> Unit = {},
    onDeleteCustomTrackerEntry: (CustomTrackerEntry) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val timeFormatter = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    val nodeStyle = timelineVisualForEvent(event)
    val railColor = MaterialTheme.colorScheme.outlineVariant

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Vertical timeline rail + circular icon node
        Column(
            modifier = Modifier
                .width(34.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(14.dp)
                    .background(if (isFirst) Color.Transparent else railColor)
            )
            Surface(
                shape = CircleShape,
                color = nodeStyle.containerColor,
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = nodeStyle.icon,
                        contentDescription = null,
                        tint = nodeStyle.contentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .weight(1f)
                    .background(if (isLast) Color.Transparent else railColor)
            )
        }

        // Event detail card
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = timelineTitleForEvent(event),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = timeFormatter.format(Date(event.timestampEpochMs)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (event is TimelineEvent.Medical && onEditMedicalRecord != null) {
                            IconButton(
                                onClick = { onEditMedicalRecord(event.record) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit medical record",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                when (event) {
                                    is TimelineEvent.Bathroom -> onDeleteBathroomLog(event.log)
                                    is TimelineEvent.Cough -> onDeleteCoughLog(event.log)
                                    is TimelineEvent.GrowthPhoto -> onDeleteGrowthPhoto(event.log)
                                    is TimelineEvent.Medical -> onDeleteMedicalRecord(event.record)
                                    is TimelineEvent.CustomReading -> onDeleteCustomTrackerEntry(event.entry)
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete entry",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                TimelineEventBody(event = event)
            }
        }
    }
}

@Composable
private fun TimelineEventBody(event: TimelineEvent) {
    when (event) {
        is TimelineEvent.Bathroom -> {
            if (event.log.notes.isNotBlank()) {
                Text(
                    text = event.log.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        is TimelineEvent.Cough -> {
            val subtitle = buildString {
                append("Fatigue: ${formatFatigueLabel(event.log.fatigueLevel)}")
                if (event.log.episodeTag.isNotBlank()) {
                    append(" • ${event.log.episodeTag}")
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.Medium
            )
            if (event.log.notes.isNotBlank()) {
                Text(
                    text = event.log.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        is TimelineEvent.GrowthPhoto -> {
            val bitmap by rememberLocalImageBitmap(event.log.photoPath.ifBlank { null })
            if (bitmap != null) {
                Image(
                    bitmap = bitmap!!,
                    contentDescription = "Growth comparison photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(MaterialTheme.shapes.small)
                )
            } else if (event.log.photoPath.isNotBlank()) {
                Text(
                    text = "Photo: ${event.log.photoPath.substringAfterLast('/')}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (event.log.notes.isNotBlank()) {
                Text(
                    text = event.log.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        is TimelineEvent.Medical -> {
            val context = LocalContext.current
            val rec = event.record
            val xrayPaths = remember(rec.xrayImagePathsJson) { rec.xrayImagePaths() }
            val hasStoredFile = remember(rec.sourceUriOrPath) {
                rec.sourceUriOrPath.isNotBlank() && File(rec.sourceUriOrPath).exists()
            }
            val isPdf = remember(rec.sourceUriOrPath, rec.originalMimeType) {
                hasStoredFile && DogMediaStorage.isPdfPathOrMime(rec.sourceUriOrPath, rec.originalMimeType)
            }
            var showPdfDialog by remember { mutableStateOf(false) }
            var fullscreenXray by remember { mutableStateOf<String?>(null) }

            Text(
                text = formatMedicalSourceLabel(rec.sourceType),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            if (rec.diagnosesText.isNotBlank()) {
                Text(
                    text = "Diagnoses: ${rec.diagnosesText}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (rec.summary.isNotBlank()) {
                Text(
                    text = rec.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (rec.medicationsText.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Medications: ${rec.medicationsText}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            if (rec.vaccinesText.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Vaccines: ${rec.vaccinesText}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            if (event.labValues.isNotEmpty()) {
                MedicalLabBadgesRow(labValues = event.labValues)
            }
            if (xrayPaths.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(xrayPaths, key = { it }) { path ->
                        val xrayBmp by rememberLocalImageBitmap(path)
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(Color.Black)
                                .clickable { fullscreenXray = path }
                        ) {
                            if (xrayBmp != null) {
                                Image(
                                    bitmap = xrayBmp!!,
                                    contentDescription = "Attached X-ray",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
            if (hasStoredFile) {
                AssistChip(
                    onClick = {
                        if (isPdf) {
                            showPdfDialog = true
                        } else {
                            val intent = VetSummaryPdfGenerator.createViewFileIntent(
                                context = context,
                                localFilePath = rec.sourceUriOrPath,
                                mimeType = rec.originalMimeType
                            )
                            if (intent != null) {
                                runCatching { context.startActivity(intent) }
                            }
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isPdf) Icons.Default.PictureAsPdf else Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = rec.originalFileName.ifBlank { rec.sourceUriOrPath.substringAfterLast('/') },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            if (showPdfDialog && isPdf) {
                PdfPagePreviewDialog(
                    pdfFile = File(rec.sourceUriOrPath),
                    title = rec.originalFileName.ifBlank { rec.title },
                    onDismiss = { showPdfDialog = false }
                )
            }
            if (fullscreenXray != null) {
                XrayFullScreenDialog(
                    imagePath = fullscreenXray.orEmpty(),
                    caption = rec.title.ifBlank { "Radiograph" },
                    onDismiss = { fullscreenXray = null }
                )
            }
        }

        is TimelineEvent.CustomReading -> {
            val isImageMedia = event.trackerType == HealthTracker.TYPE_IMAGE_MEDIA
            if (isImageMedia) {
                val isVideo = DogMediaStorage.isVideoPath(event.entry.valueText)
                val bitmap by rememberLocalImageBitmap(
                    if (!isVideo && event.entry.valueText.isNotBlank()) event.entry.valueText else null
                )
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap!!,
                        contentDescription = event.trackerName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .clip(MaterialTheme.shapes.small)
                    )
                } else {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isVideo) Icons.Default.Videocam else Icons.Default.PermMedia,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${if (isVideo) "Video" else "Photo"}: ${event.entry.valueText.substringAfterLast('/')}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            } else {
                val valueDisplay = buildString {
                    if (event.trackerType == HealthTracker.TYPE_COUNTER) {
                        append("Count: ")
                    }
                    append(event.entry.valueText)
                    if (event.entry.unit.isNotBlank()) {
                        append(" ${event.entry.unit}")
                    }
                }
                Text(
                    text = valueDisplay,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (event.entry.notes.isNotBlank()) {
                Text(
                    text = event.entry.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private data class TimelineNodeVisual(
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color
)

@Composable
private fun timelineVisualForEvent(event: TimelineEvent): TimelineNodeVisual {
    return when (event) {
        is TimelineEvent.Bathroom -> TimelineNodeVisual(
            icon = Icons.Default.WaterDrop,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )

        is TimelineEvent.Cough -> TimelineNodeVisual(
            icon = Icons.Default.MonitorHeart,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
        )

        is TimelineEvent.GrowthPhoto -> TimelineNodeVisual(
            icon = Icons.Default.CameraAlt,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )

        is TimelineEvent.Medical -> TimelineNodeVisual(
            icon = Icons.Default.Description,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.primary
        )

        is TimelineEvent.CustomReading -> {
            val icon = when (event.trackerType) {
                HealthTracker.TYPE_COUNTER -> Icons.Default.ExposurePlus1
                HealthTracker.TYPE_NUMERICAL_INPUT -> Icons.Default.Pin
                HealthTracker.TYPE_IMAGE_MEDIA -> Icons.Default.PermMedia
                else -> Icons.Default.Science
            }
            TimelineNodeVisual(
                icon = icon,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

private fun timelineTitleForEvent(event: TimelineEvent): String = when (event) {
    is TimelineEvent.Bathroom -> formatBathroomTypeLabel(event.log.bathroomType)
    is TimelineEvent.Cough -> "Cough Episode"
    is TimelineEvent.GrowthPhoto -> "Facial Growth Photo"
    is TimelineEvent.Medical -> event.record.title.ifBlank { "Medical Record" }
    is TimelineEvent.CustomReading -> event.trackerName
}

fun formatBathroomTypeLabel(type: String): String = when (type) {
    BathroomLog.TYPE_NORMAL_URINATION -> "Normal Urination"
    BathroomLog.TYPE_FREQUENT_SMALL_VOLUME -> "Frequent / Small Volume"
    BathroomLog.TYPE_ACCIDENT -> "Urinary Accident"
    BathroomLog.TYPE_BOWEL_MOVEMENT -> "Bowel Movement"
    else -> type
}

fun formatFatigueLabel(level: String): String = when (level) {
    CoughLog.FATIGUE_NONE -> "None"
    CoughLog.FATIGUE_MILD -> "Mild"
    CoughLog.FATIGUE_MODERATE -> "Moderate"
    CoughLog.FATIGUE_SEVERE -> "Severe"
    else -> level
}

fun formatMedicalSourceLabel(source: String): String = when (MedicalRecord.normalizeSourceType(source)) {
    MedicalRecord.SOURCE_VET_CLINIC_PDF -> "Vet Clinic PDF"
    MedicalRecord.SOURCE_VET_CLINIC_TEXT -> "Vet Clinic Document"
    MedicalRecord.SOURCE_XRAY_IMAGE -> "X-Ray / Radiograph"
    MedicalRecord.SOURCE_VET_SUMMARY -> "Vet Summary"
    MedicalRecord.SOURCE_MANUAL -> "Manual Note"
    else -> source
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MedicalLabBadgesRow(
    labValues: List<com.tapocdev.packpulse.data.local.entity.MedicalLabValue>
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        labValues.take(8).forEach { lab ->
            val outOfRange = lab.isOutOfRange()
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (outOfRange) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                }
            ) {
                Text(
                    text = "${lab.metricName}: ${lab.formattedValue()}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = if (outOfRange) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
