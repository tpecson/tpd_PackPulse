package com.tapocdev.packpulse.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.MedicalInformation
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tapocdev.packpulse.data.local.entity.MedicalLabValue
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.ui.sheets.XrayFullScreenDialog
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class LabMetricSeries(
    val metricName: String,
    val unit: String,
    val referenceMin: Double?,
    val referenceMax: Double?,
    val referenceRangeText: String,
    val points: List<MedicalLabValue>
) {
    val latest: MedicalLabValue? get() = points.lastOrNull()
    val previous: MedicalLabValue? get() = if (points.size >= 2) points[points.size - 2] else null
}

data class XrayTimelineItem(
    val imagePath: String,
    val recordId: Long,
    val recordTitle: String,
    val visitDateEpochMs: Long,
    val diagnosesSummary: String
)

fun buildLabMetricSeries(labValues: List<MedicalLabValue>): List<LabMetricSeries> {
    if (labValues.isEmpty()) return emptyList()
    val grouped = linkedMapOf<String, MutableList<MedicalLabValue>>()
    labValues.sortedBy { it.measuredAtEpochMs }.forEach { item ->
        val key = item.metricName.trim().lowercase(Locale.US)
        if (key.isNotEmpty()) {
            grouped.getOrPut(key) { mutableListOf() }.add(item)
        }
    }
    return grouped.values.map { list ->
        val ordered = list.sortedWith(compareBy<MedicalLabValue> { it.measuredAtEpochMs }.thenBy { it.id })
        val latestWithMeta = ordered.lastOrNull { it.referenceRangeText.isNotBlank() || it.referenceMin != null }
            ?: ordered.last()
        LabMetricSeries(
            metricName = ordered.last().metricName,
            unit = ordered.lastOrNull { it.unit.isNotBlank() }?.unit.orEmpty(),
            referenceMin = latestWithMeta.referenceMin,
            referenceMax = latestWithMeta.referenceMax,
            referenceRangeText = latestWithMeta.referenceRangeText,
            points = ordered
        )
    }.sortedWith(compareByDescending<LabMetricSeries> { it.points.size }.thenBy { it.metricName.lowercase(Locale.US) })
}

fun buildXrayTimelineItems(records: List<MedicalRecord>): List<XrayTimelineItem> {
    return records
        .sortedBy { it.visitDateEpochMs }
        .flatMap { record ->
            record.xrayImagePaths().map { path ->
                XrayTimelineItem(
                    imagePath = path,
                    recordId = record.id,
                    recordTitle = record.title.ifBlank { "Radiograph Study" },
                    visitDateEpochMs = record.visitDateEpochMs,
                    diagnosesSummary = record.diagnosesText.ifBlank { record.summary }
                )
            }
        }
}

@Composable
fun LabValueTrendGraphCard(
    seriesList: List<LabMetricSeries>,
    recordsById: Map<Long, MedicalRecord>,
    modifier: Modifier = Modifier
) {
    if (seriesList.isEmpty()) return

    var selectedMetricKey by rememberSaveable { mutableStateOf(seriesList.first().metricName) }
    val activeSeries = seriesList.find { it.metricName.equals(selectedMetricKey, ignoreCase = true) }
        ?: seriesList.first()
    val shortDateFmt = remember { SimpleDateFormat("MMM d", Locale.US) }
    val mediumDateFmt = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ShowChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lab Trends Over Time",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "AI & locally parsed values from Vet Clinic records",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(seriesList, key = { it.metricName }) { series ->
                    val selected = series.metricName.equals(activeSeries.metricName, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { selectedMetricKey = series.metricName },
                        label = { Text("${series.metricName} (${series.points.size})") }
                    )
                }
            }

            val latest = activeSeries.latest
            val previous = activeSeries.previous
            if (latest != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "${activeSeries.metricName} Latest",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = latest.formattedValue(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (latest.isOutOfRange()) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        if (previous != null) {
                            val delta = latest.numericValue - previous.numericValue
                            val sign = if (delta > 0) "+" else if (delta < 0) "-" else ""
                            val deltaStr = "$sign${formatChartNumber(abs(delta))}${if (activeSeries.unit.isNotBlank()) " ${activeSeries.unit}" else ""}"
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "$deltaStr vs prior",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (activeSeries.referenceRangeText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Ref: ${activeSeries.referenceRangeText}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            LabLineChart(
                series = activeSeries,
                shortDateFmt = shortDateFmt
            )

            HorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                activeSeries.points.asReversed().take(5).forEach { point ->
                    val sourceTitle = point.medicalRecordId?.let { recordsById[it]?.title }.orEmpty()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mediumDateFmt.format(Date(point.measuredAtEpochMs)),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            if (sourceTitle.isNotBlank()) {
                                Text(
                                    text = sourceTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = point.formattedValue(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (point.isOutOfRange()) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LabLineChart(
    series: LabMetricSeries,
    shortDateFmt: SimpleDateFormat
) {
    val points = series.points
    if (points.isEmpty()) return

    val values = buildList {
        points.forEach { add(it.numericValue) }
        series.referenceMin?.let { add(it) }
        series.referenceMax?.let { add(it) }
    }
    val rawMin = values.minOrNull() ?: 0.0
    val rawMax = values.maxOrNull() ?: 1.0
    val span = (rawMax - rawMin).let { if (it <= 0.0001) (abs(rawMax) * 0.2).coerceAtLeast(1.0) else it }
    val minY = (rawMin - span * 0.15).coerceAtLeast(if (rawMin >= 0.0) 0.0 else Double.NEGATIVE_INFINITY)
    val maxY = rawMax + span * 0.15
    val yRange = (maxY - minY).coerceAtLeast(0.001)

    val lineColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val refBandColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLowest

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = surfaceBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Y-axis max / mid / min labels
                Column(
                    modifier = Modifier
                        .width(46.dp)
                        .height(150.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatChartNumber(maxY),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = formatChartNumber((maxY + minY) / 2.0),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = formatChartNumber(minY),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(150.dp)
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    val w = size.width
                    val h = size.height

                    fun mapY(value: Double): Float {
                        val normalized = ((value - minY) / yRange).toFloat().coerceIn(0f, 1f)
                        return h - normalized * h
                    }

                    // Reference range shaded band
                    if (series.referenceMin != null && series.referenceMax != null) {
                        val topY = mapY(series.referenceMax)
                        val bottomY = mapY(series.referenceMin)
                        drawRect(
                            color = refBandColor,
                            topLeft = Offset(0f, topY),
                            size = Size(w, (bottomY - topY).coerceAtLeast(2f))
                        )
                    }

                    // Horizontal grid lines
                    listOf(0f, 0.5f, 1f).forEach { frac ->
                        val y = h * frac
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val coords = points.mapIndexed { idx, point ->
                        val x = if (points.size == 1) {
                            w / 2f
                        } else {
                            (idx.toFloat() / (points.size - 1).toFloat()) * w
                        }
                        Offset(x, mapY(point.numericValue))
                    }

                    if (coords.size >= 2) {
                        val path = Path().apply {
                            moveTo(coords.first().x, coords.first().y)
                            for (i in 1 until coords.size) {
                                lineTo(coords[i].x, coords[i].y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = lineColor,
                            style = Stroke(
                                width = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    coords.forEachIndexed { idx, offset ->
                        val outOfRange = points[idx].isOutOfRange()
                        val dotColor = if (outOfRange) errorColor else lineColor
                        if (idx == coords.lastIndex) {
                            drawCircle(
                                color = dotColor.copy(alpha = 0.25f),
                                radius = 8.dp.toPx(),
                                center = offset
                            )
                        }
                        drawCircle(
                            color = dotColor,
                            radius = 4.5.dp.toPx(),
                            center = offset
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 52.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = shortDateFmt.format(Date(points.first().measuredAtEpochMs)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (points.size >= 3) {
                    Text(
                        text = shortDateFmt.format(Date(points[points.size / 2].measuredAtEpochMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (points.size >= 2) {
                    Text(
                        text = shortDateFmt.format(Date(points.last().measuredAtEpochMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun XrayTimelineComparisonCard(
    xrayItems: List<XrayTimelineItem>,
    isWideScreen: Boolean,
    modifier: Modifier = Modifier
) {
    if (xrayItems.isEmpty()) return

    val dateFmt = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    var compareMode by rememberSaveable { mutableStateOf(xrayItems.size >= 2) }
    var leftIndex by rememberSaveable(xrayItems.size) { mutableIntStateOf(0) }
    var rightIndex by rememberSaveable(xrayItems.size) { mutableIntStateOf((xrayItems.size - 1).coerceAtLeast(0)) }
    var fullscreenItem by remember { mutableStateOf<XrayTimelineItem?>(null) }

    val safeLeft = leftIndex.coerceIn(0, xrayItems.lastIndex)
    val safeRight = rightIndex.coerceIn(0, xrayItems.lastIndex)

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.MedicalInformation,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "X-Rays Over Time (${xrayItems.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Chronological radiographs attached to medical visits",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (xrayItems.size >= 2) {
                    FilterChip(
                        selected = compareMode,
                        onClick = { compareMode = !compareMode },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Compare,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Compare") }
                    )
                }
            }

            if (compareMode && xrayItems.size >= 2) {
                val leftItem = xrayItems[safeLeft]
                val rightItem = xrayItems[safeRight]
                if (isWideScreen) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        XrayComparisonPane(
                            label = "Earlier Study",
                            item = leftItem,
                            dateText = dateFmt.format(Date(leftItem.visitDateEpochMs)),
                            onClick = { fullscreenItem = leftItem },
                            modifier = Modifier.weight(1f)
                        )
                        XrayComparisonPane(
                            label = "Follow-Up Study",
                            item = rightItem,
                            dateText = dateFmt.format(Date(rightItem.visitDateEpochMs)),
                            onClick = { fullscreenItem = rightItem },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        XrayComparisonPane(
                            label = "Earlier",
                            item = leftItem,
                            dateText = dateFmt.format(Date(leftItem.visitDateEpochMs)),
                            onClick = { fullscreenItem = leftItem },
                            modifier = Modifier.weight(1f)
                        )
                        XrayComparisonPane(
                            label = "Later",
                            item = rightItem,
                            dateText = dateFmt.format(Date(rightItem.visitDateEpochMs)),
                            onClick = { fullscreenItem = rightItem },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Quick study selector strip
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    itemsIndexed(xrayItems) { idx, item ->
                        val isLeft = idx == safeLeft
                        val isRight = idx == safeRight
                        FilterChip(
                            selected = isLeft || isRight,
                            onClick = {
                                if (!isLeft && !isRight) {
                                    if (idx < safeRight) leftIndex = idx else rightIndex = idx
                                }
                            },
                            label = {
                                val badge = when {
                                    isLeft && isRight -> "Both"
                                    isLeft -> "L"
                                    isRight -> "R"
                                    else -> "#${idx + 1}"
                                }
                                Text("$badge • ${dateFmt.format(Date(item.visitDateEpochMs))}")
                            }
                        )
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(xrayItems, key = { "${it.recordId}_${it.imagePath}" }) { item ->
                        XrayComparisonPane(
                            label = dateFmt.format(Date(item.visitDateEpochMs)),
                            item = item,
                            dateText = item.recordTitle,
                            onClick = { fullscreenItem = item },
                            modifier = Modifier.width(190.dp)
                        )
                    }
                }
            }
        }
    }

    if (fullscreenItem != null) {
        val item = fullscreenItem!!
        XrayFullScreenDialog(
            imagePath = item.imagePath,
            caption = "${item.recordTitle} • ${dateFmt.format(Date(item.visitDateEpochMs))}",
            onDismiss = { fullscreenItem = null }
        )
    }
}

@Composable
private fun XrayComparisonPane(
    label: String,
    item: XrayTimelineItem,
    dateText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bitmap by rememberLocalImageBitmap(item.imagePath)
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap!!,
                        contentDescription = item.recordTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.MedicalInformation,
                        contentDescription = null,
                        tint = Color.White
                    )
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = label,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = dateText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.diagnosesSummary.isNotBlank()) {
                Text(
                    text = item.diagnosesSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun formatChartNumber(value: Double): String {
    return if (abs(value - value.toLong().toDouble()) < 0.05) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}
