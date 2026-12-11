package com.tapocdev.packpulse.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.MeasurementLog
import com.tapocdev.packpulse.data.local.entity.TrackedMeasurementCategory
import com.tapocdev.packpulse.data.local.entity.TrackedMeasurementMetric
import com.tapocdev.packpulse.data.settings.UnitSystem
import com.tapocdev.packpulse.ui.components.MeasurementTrendLineChart
import com.tapocdev.packpulse.ui.components.buildMeasurementTrendSeries
import com.tapocdev.packpulse.ui.components.formatMeasurementDelta
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeasurementTrendsSheet(
    dog: DogProfile,
    measurements: List<MeasurementLog>,
    unitSystem: UnitSystem,
    initialCategory: TrackedMeasurementCategory? = null,
    onSelectUnitSystem: (UnitSystem) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allSeries = remember(measurements, dog, unitSystem) {
        buildMeasurementTrendSeries(
            measurements = measurements,
            dog = dog,
            unitSystem = unitSystem
        )
    }

    var selectedCategoryName by rememberSaveable(dog.id, initialCategory) {
        mutableStateOf(initialCategory?.name)
    }
    val selectedCategory = selectedCategoryName?.let { name ->
        TrackedMeasurementCategory.entries.find { it.name == name }
    }

    val visibleSeries = remember(allSeries, selectedCategory) {
        val filtered = if (selectedCategory == null) {
            allSeries
        } else {
            allSeries.filter { it.metric.category == selectedCategory }
        }
        filtered.sortedWith(
            compareByDescending<com.tapocdev.packpulse.ui.components.MeasurementTrendSeries> { it.points.size }
                .thenBy { it.metric.ordinal }
        )
    }

    var selectedMetricKey by rememberSaveable(dog.id, selectedCategoryName) {
        mutableStateOf(visibleSeries.firstOrNull()?.metric?.key ?: TrackedMeasurementMetric.WEIGHT.key)
    }
    val activeSeries = visibleSeries.find { it.metric.key == selectedMetricKey }
        ?: visibleSeries.firstOrNull()
        ?: allSeries.first()

    val dateTimeFmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    val unitChoices = listOf(
        UnitSystem.IMPERIAL to "Imperial (lb / in)",
        UnitSystem.METRIC to "Metric (kg / cm)"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ShowChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Measurement Trends",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${dog.name} • Weight, height & clothing/boot changes over time",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                unitChoices.forEachIndexed { index, (system, label) ->
                    SegmentedButton(
                        selected = unitSystem == system,
                        onClick = { onSelectUnitSystem(system) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = unitChoices.size
                        ),
                        label = { Text(label) }
                    )
                }
            }

            // Category filter row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                item(key = "all") {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategoryName = null },
                        label = { Text("All") }
                    )
                }
                items(TrackedMeasurementCategory.entries, key = { it.name }) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategoryName = category.name },
                        label = { Text(category.label) }
                    )
                }
            }

            // Metric selector row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(visibleSeries, key = { it.metric.key }) { series ->
                    val selected = series.metric == activeSeries.metric
                    val countSuffix = if (series.points.isNotEmpty()) " (${series.points.size})" else ""
                    FilterChip(
                        selected = selected,
                        onClick = { selectedMetricKey = series.metric.key },
                        label = { Text("${series.metric.label}$countSuffix") }
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val latest = activeSeries.latest
                    if (latest == null) {
                        Text(
                            text = "No ${activeSeries.metric.label.lowercase()} readings yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (activeSeries.metric.category == TrackedMeasurementCategory.CORE_VITALS) {
                                "Update ${dog.name}'s ${activeSeries.metric.label.lowercase()} in Edit Profile or Log Measurement to start charting changes over time."
                            } else {
                                "Save ${activeSeries.metric.label} in Clothing & Boot Sizes to start tracking changes over time."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "${activeSeries.metric.label} Latest",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = latest.formattedValue,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val deltaPrev = activeSeries.deltaFromPrevious
                                if (deltaPrev != null) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = "${formatMeasurementDelta(deltaPrev, activeSeries.metric, activeSeries.unitLabel)} vs prior",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                } else {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Text(
                                            text = if (latest.isCurrentProfileFallback) "Current baseline" else "1 reading",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                val net = activeSeries.netDelta
                                if (net != null && activeSeries.points.size >= 3) {
                                    Text(
                                        text = "Net: ${formatMeasurementDelta(net, activeSeries.metric, activeSeries.unitLabel)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        MeasurementTrendLineChart(series = activeSeries)

                        HorizontalDivider()

                        Text(
                            text = "Recorded Changes (${activeSeries.points.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val chronoPoints = activeSeries.points
                            chronoPoints.indices.reversed().forEach { idx ->
                                val point = chronoPoints[idx]
                                val prior = if (idx > 0) chronoPoints[idx - 1] else null
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (point.isCurrentProfileFallback) {
                                                "Current profile value"
                                            } else {
                                                dateTimeFmt.format(Date(point.timestampEpochMs))
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                        if (point.notes.isNotBlank() && !point.isCurrentProfileFallback) {
                                            Text(
                                                text = point.notes,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = point.formattedValue,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (prior != null) {
                                            val stepDelta = point.displayValue - prior.displayValue
                                            Text(
                                                text = formatMeasurementDelta(
                                                    stepDelta,
                                                    activeSeries.metric,
                                                    activeSeries.unitLabel
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Done")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
