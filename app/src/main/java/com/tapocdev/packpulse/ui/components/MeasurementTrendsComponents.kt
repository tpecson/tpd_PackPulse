package com.tapocdev.packpulse.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.MeasurementLog
import com.tapocdev.packpulse.data.local.entity.TrackedMeasurementCategory
import com.tapocdev.packpulse.data.local.entity.TrackedMeasurementMetric
import com.tapocdev.packpulse.data.settings.MeasurementUnitConverter
import com.tapocdev.packpulse.data.settings.UnitSystem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class MeasurementTrendPoint(
    val logId: Long,
    val timestampEpochMs: Long,
    val canonicalValue: Double,
    val displayValue: Double,
    val formattedValue: String,
    val notes: String,
    val isCurrentProfileFallback: Boolean = false
)

data class MeasurementTrendSeries(
    val metric: TrackedMeasurementMetric,
    val unitLabel: String,
    val points: List<MeasurementTrendPoint>
) {
    val latest: MeasurementTrendPoint? get() = points.lastOrNull()
    val previous: MeasurementTrendPoint? get() = if (points.size >= 2) points[points.size - 2] else null
    val first: MeasurementTrendPoint? get() = points.firstOrNull()

    val deltaFromPrevious: Double?
        get() = if (latest != null && previous != null) {
            latest!!.displayValue - previous!!.displayValue
        } else {
            null
        }

    val netDelta: Double?
        get() = if (latest != null && first != null && points.size >= 2) {
            latest!!.displayValue - first!!.displayValue
        } else {
            null
        }
}

fun buildMeasurementTrendSeries(
    measurements: List<MeasurementLog>,
    dog: DogProfile?,
    unitSystem: UnitSystem,
    nowEpochMs: Long = System.currentTimeMillis()
): List<MeasurementTrendSeries> {
    val sortedLogs = measurements.sortedWith(
        compareBy<MeasurementLog> { it.timestampEpochMs }.thenBy { it.id }
    )

    return TrackedMeasurementMetric.entries.map { metric ->
        val unitLabel = if (metric.isWeight) {
            MeasurementUnitConverter.weightUnitLabel(unitSystem)
        } else {
            MeasurementUnitConverter.lengthUnitLabel(unitSystem)
        }

        val extractedPoints = sortedLogs.mapNotNull { log ->
            val canonical = extractCanonicalValue(log, metric) ?: return@mapNotNull null
            toTrendPoint(
                logId = log.id,
                timestampEpochMs = log.timestampEpochMs,
                canonicalValue = canonical,
                metric = metric,
                unitSystem = unitSystem,
                notes = log.notes
            )
        }.toMutableList()

        // If no log entries exist yet for this metric, show the current profile value as a baseline point
        if (extractedPoints.isEmpty() && dog != null) {
            val currentCanonical = metric.readCanonicalFrom(dog)
            if (currentCanonical != null) {
                extractedPoints.add(
                    toTrendPoint(
                        logId = 0L,
                        timestampEpochMs = nowEpochMs,
                        canonicalValue = currentCanonical,
                        metric = metric,
                        unitSystem = unitSystem,
                        notes = "Current profile value",
                        isCurrentProfileFallback = true
                    )
                )
            }
        }

        MeasurementTrendSeries(
            metric = metric,
            unitLabel = unitLabel,
            points = extractedPoints
        )
    }
}

fun formatMeasurementDelta(
    delta: Double,
    metric: TrackedMeasurementMetric,
    unitLabel: String
): String {
    val absDelta = abs(delta)
    if (absDelta < 0.005) return "No change"
    val sign = if (delta > 0) "+" else "-"
    val formatted = if (metric.category == TrackedMeasurementCategory.CORE_VITALS) {
        MeasurementUnitConverter.formatNumber(absDelta)
    } else {
        MeasurementUnitConverter.formatFineNumber(absDelta)
    }
    return "$sign$formatted $unitLabel"
}

private fun extractCanonicalValue(
    log: MeasurementLog,
    metric: TrackedMeasurementMetric
): Double? = when (metric) {
    TrackedMeasurementMetric.WEIGHT -> log.weightKg
    TrackedMeasurementMetric.HEIGHT -> log.heightCm
    else -> {
        val keyMatch = TrackedMeasurementMetric.fromKey(log.measurementKey) == metric
        val labelMatch = log.measurementKey.isNullOrBlank() &&
            TrackedMeasurementMetric.fromLabel(log.measurementLabel) == metric
        if (keyMatch || labelMatch) {
            log.canonicalLengthCm ?: MeasurementUnitConverter.parseLengthCmFromText(log.measurementValue)
        } else {
            null
        }
    }
}

private fun toTrendPoint(
    logId: Long,
    timestampEpochMs: Long,
    canonicalValue: Double,
    metric: TrackedMeasurementMetric,
    unitSystem: UnitSystem,
    notes: String,
    isCurrentProfileFallback: Boolean = false
): MeasurementTrendPoint {
    val displayValue = when (metric) {
        TrackedMeasurementMetric.WEIGHT ->
            MeasurementUnitConverter.weightKgToDisplay(canonicalValue, unitSystem)
        TrackedMeasurementMetric.HEIGHT ->
            MeasurementUnitConverter.heightCmToDisplay(canonicalValue, unitSystem)
        else ->
            MeasurementUnitConverter.lengthCmToDisplay(canonicalValue, unitSystem)
    }
    val formattedValue = when (metric) {
        TrackedMeasurementMetric.WEIGHT ->
            MeasurementUnitConverter.formatWeight(canonicalValue, unitSystem)
        TrackedMeasurementMetric.HEIGHT ->
            MeasurementUnitConverter.formatHeight(canonicalValue, unitSystem)
        else ->
            MeasurementUnitConverter.formatFineLength(canonicalValue, unitSystem)
    }
    return MeasurementTrendPoint(
        logId = logId,
        timestampEpochMs = timestampEpochMs,
        canonicalValue = canonicalValue,
        displayValue = displayValue,
        formattedValue = formattedValue,
        notes = notes,
        isCurrentProfileFallback = isCurrentProfileFallback
    )
}

@Composable
fun MeasurementTrendLineChart(
    series: MeasurementTrendSeries,
    modifier: Modifier = Modifier
) {
    val points = series.points
    if (points.isEmpty()) return

    val shortDateFmt = remember { SimpleDateFormat("MMM d", Locale.US) }
    val values = points.map { it.displayValue }
    val rawMin = values.minOrNull() ?: 0.0
    val rawMax = values.maxOrNull() ?: 1.0
    val span = (rawMax - rawMin).let {
        if (it <= 0.0001) (abs(rawMax) * 0.15).coerceAtLeast(0.5) else it
    }
    val minY = (rawMin - span * 0.2).coerceAtLeast(0.0)
    val maxY = rawMax + span * 0.2
    val yRange = (maxY - minY).coerceAtLeast(0.001)

    val lineColor = MaterialTheme.colorScheme.primary
    val fillTopColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    val fillBottomColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.02f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLowest
    val nodeInnerColor = MaterialTheme.colorScheme.surface

    val formatAxisValue: (Double) -> String = { v ->
        if (series.metric.category == TrackedMeasurementCategory.CORE_VITALS) {
            MeasurementUnitConverter.formatNumber(v)
        } else {
            MeasurementUnitConverter.formatFineNumber(v)
        }
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = surfaceBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .width(48.dp)
                        .height(164.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatAxisValue(maxY),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = formatAxisValue((maxY + minY) / 2.0),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = formatAxisValue(minY),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(164.dp)
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    val w = size.width
                    val h = size.height

                    fun mapY(value: Double): Float {
                        val normalized = ((value - minY) / yRange).toFloat().coerceIn(0f, 1f)
                        return h - normalized * h
                    }

                    // Horizontal reference gridlines
                    listOf(0f, 0.5f, 1f).forEach { frac ->
                        val y = h * frac
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val minTs = points.first().timestampEpochMs
                    val maxTs = points.last().timestampEpochMs
                    val tsSpan = (maxTs - minTs).coerceAtLeast(0L)

                    val coords = points.mapIndexed { index, point ->
                        val x = when {
                            points.size == 1 -> w / 2f
                            tsSpan > 0L -> ((point.timestampEpochMs - minTs).toFloat() / tsSpan.toFloat()) * w
                            else -> (index.toFloat() / (points.size - 1).toFloat()) * w
                        }
                        Offset(x, mapY(point.displayValue))
                    }

                    if (coords.size >= 2) {
                        val areaPath = Path().apply {
                            moveTo(coords.first().x, h)
                            coords.forEach { lineTo(it.x, it.y) }
                            lineTo(coords.last().x, h)
                            close()
                        }
                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(fillTopColor, fillBottomColor),
                                startY = 0f,
                                endY = h
                            )
                        )

                        val strokePath = Path().apply {
                            coords.forEachIndexed { idx, offset ->
                                if (idx == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
                            }
                        }
                        drawPath(
                            path = strokePath,
                            color = lineColor,
                            style = Stroke(
                                width = 3.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    coords.forEachIndexed { index, offset ->
                        val isLatest = index == coords.lastIndex
                        val outerRadius = if (isLatest) 6.dp.toPx() else 4.5.dp.toPx()
                        drawCircle(
                            color = lineColor,
                            radius = outerRadius,
                            center = offset
                        )
                        drawCircle(
                            color = nodeInnerColor,
                            radius = outerRadius * 0.45f,
                            center = offset
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // X-axis date labels
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 52.dp, end = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (points.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = shortDateFmt.format(Date(points.first().timestampEpochMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.weight(1f))
                } else {
                    Text(
                        text = shortDateFmt.format(Date(points.first().timestampEpochMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (points.size >= 3) {
                        Text(
                            text = shortDateFmt.format(Date(points[points.size / 2].timestampEpochMs)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = shortDateFmt.format(Date(points.last().timestampEpochMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
