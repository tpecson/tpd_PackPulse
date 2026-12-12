package com.tapocdev.packpulse.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.settings.UnitSystem
import com.tapocdev.packpulse.reminders.GrowthReminderConfig
import com.tapocdev.packpulse.ui.components.CompactDogSelectorStrip
import com.tapocdev.packpulse.ui.components.DogAvatar
import com.tapocdev.packpulse.ui.components.GrowthPhotoComparisonGallery
import com.tapocdev.packpulse.ui.components.GrowthReminderScheduleCard
import com.tapocdev.packpulse.ui.components.LabValueTrendGraphCard
import com.tapocdev.packpulse.ui.components.SymptomTimelineNodeRow
import com.tapocdev.packpulse.ui.components.TimelineDateSectionHeader
import com.tapocdev.packpulse.ui.components.XrayTimelineComparisonCard
import com.tapocdev.packpulse.ui.components.formatTimelineDayLabel
import com.tapocdev.packpulse.ui.viewmodel.DogHistoryUiState
import com.tapocdev.packpulse.ui.viewmodel.HistoryCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DogHistoryScreen(
    uiState: DogHistoryUiState,
    isWideScreen: Boolean,
    onSelectDog: (Long) -> Unit,
    onSelectCategory: (HistoryCategory) -> Unit,
    onSelectSymptomTracker: (Long?) -> Unit,
    onAddBathroomLogClick: (DogProfile) -> Unit,
    onDeleteBathroomLog: (BathroomLog) -> Unit,
    onAddCoughLogClick: (DogProfile) -> Unit,
    onDeleteCoughLog: (CoughLog) -> Unit,
    onAddGrowthPhotoClick: (DogProfile) -> Unit,
    onUpdateGrowthPhotoNotes: (GrowthPhotoLog, String) -> Unit,
    onDeleteGrowthPhoto: (GrowthPhotoLog) -> Unit,
    onScheduleGrowthReminder: (dogId: Long, intervalDays: Int, hourOfDay: Int, minute: Int) -> Unit,
    onDisableGrowthReminder: (dogId: Long) -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onAddMedicalRecordClick: (DogProfile) -> Unit,
    onImportVetClinicDocumentClick: (DogProfile) -> Unit = onAddMedicalRecordClick,
    onShareVetSummaryClick: (DogProfile) -> Unit = {},
    onEditMedicalRecordClick: (MedicalRecord) -> Unit,
    onDeleteMedicalRecord: (MedicalRecord) -> Unit,
    onLogCustomTrackerClick: (HealthTracker) -> Unit,
    onAddCustomTrackerClick: (DogProfile) -> Unit,
    onDeleteCustomTrackerEntry: (CustomTrackerEntry) -> Unit,
    onOpenSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    unitSystem: UnitSystem = UnitSystem.METRIC
) {
    val activeFilterTitle = uiState.selectedSymptomTracker?.name ?: uiState.selectedCategory.label

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Symptom Timeline",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = uiState.selectedDog?.let {
                                "${it.name} • Full History ($activeFilterTitle)"
                            } ?: "Select a dog to inspect timeline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    uiState.selectedDog?.let { dog ->
                        IconButton(onClick = { onShareVetSummaryClick(dog) }) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share / Export Vet Summary"
                            )
                        }
                    }
                    IconButton(onClick = onOpenSettingsClick) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings"
                        )
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val selectedDog = uiState.selectedDog
        if (selectedDog == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("No active dog profiles found.")
                    Button(onClick = onOpenSettingsClick) {
                        Icon(Icons.Default.Settings, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Settings")
                    }
                }
            }
            return@Scaffold
        }

        if (isWideScreen) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                HistorySidePane(
                    uiState = uiState,
                    onSelectDog = onSelectDog,
                    onSelectCategory = onSelectCategory,
                    onSelectSymptomTracker = onSelectSymptomTracker,
                    modifier = Modifier.width(300.dp)
                )
                VerticalDivider()
                HistoryTimelinePane(
                    uiState = uiState,
                    selectedDog = selectedDog,
                    isWideScreen = true,
                    onAddBathroomLogClick = { onAddBathroomLogClick(selectedDog) },
                    onDeleteBathroomLog = onDeleteBathroomLog,
                    onAddCoughLogClick = { onAddCoughLogClick(selectedDog) },
                    onDeleteCoughLog = onDeleteCoughLog,
                    onAddGrowthPhotoClick = { onAddGrowthPhotoClick(selectedDog) },
                    onUpdateGrowthPhotoNotes = onUpdateGrowthPhotoNotes,
                    onDeleteGrowthPhoto = onDeleteGrowthPhoto,
                    onScheduleGrowthReminder = { days, hour, minute ->
                        onScheduleGrowthReminder(selectedDog.id, days, hour, minute)
                    },
                    onDisableGrowthReminder = { onDisableGrowthReminder(selectedDog.id) },
                    onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                    onAddMedicalRecordClick = { onAddMedicalRecordClick(selectedDog) },
                    onImportVetClinicDocumentClick = { onImportVetClinicDocumentClick(selectedDog) },
                    onShareVetSummaryClick = { onShareVetSummaryClick(selectedDog) },
                    onEditMedicalRecordClick = onEditMedicalRecordClick,
                    onDeleteMedicalRecord = onDeleteMedicalRecord,
                    onLogCustomTrackerClick = onLogCustomTrackerClick,
                    onAddCustomTrackerClick = { onAddCustomTrackerClick(selectedDog) },
                    onDeleteCustomTrackerEntry = onDeleteCustomTrackerEntry,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                CompactDogSelectorStrip(
                    dogs = uiState.dogs,
                    selectedDogId = selectedDog.id,
                    onSelectDog = onSelectDog,
                    unitSystem = unitSystem
                )
                CompactSymptomAndCategoryFilterRow(
                    uiState = uiState,
                    onSelectCategory = onSelectCategory,
                    onSelectSymptomTracker = onSelectSymptomTracker
                )
                HorizontalDivider()
                HistoryTimelinePane(
                    uiState = uiState,
                    selectedDog = selectedDog,
                    isWideScreen = false,
                    onAddBathroomLogClick = { onAddBathroomLogClick(selectedDog) },
                    onDeleteBathroomLog = onDeleteBathroomLog,
                    onAddCoughLogClick = { onAddCoughLogClick(selectedDog) },
                    onDeleteCoughLog = onDeleteCoughLog,
                    onAddGrowthPhotoClick = { onAddGrowthPhotoClick(selectedDog) },
                    onUpdateGrowthPhotoNotes = onUpdateGrowthPhotoNotes,
                    onDeleteGrowthPhoto = onDeleteGrowthPhoto,
                    onScheduleGrowthReminder = { days, hour, minute ->
                        onScheduleGrowthReminder(selectedDog.id, days, hour, minute)
                    },
                    onDisableGrowthReminder = { onDisableGrowthReminder(selectedDog.id) },
                    onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                    onAddMedicalRecordClick = { onAddMedicalRecordClick(selectedDog) },
                    onImportVetClinicDocumentClick = { onImportVetClinicDocumentClick(selectedDog) },
                    onShareVetSummaryClick = { onShareVetSummaryClick(selectedDog) },
                    onEditMedicalRecordClick = onEditMedicalRecordClick,
                    onDeleteMedicalRecord = onDeleteMedicalRecord,
                    onLogCustomTrackerClick = onLogCustomTrackerClick,
                    onAddCustomTrackerClick = { onAddCustomTrackerClick(selectedDog) },
                    onDeleteCustomTrackerEntry = onDeleteCustomTrackerEntry,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun HistorySidePane(
    uiState: DogHistoryUiState,
    onSelectDog: (Long) -> Unit,
    onSelectCategory: (HistoryCategory) -> Unit,
    onSelectSymptomTracker: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier.fillMaxHeight()
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                Text(
                    text = "Select Dog",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
            items(uiState.dogs, key = { "dog_${it.id}" }) { dog ->
                val selected = dog.id == uiState.selectedDog?.id
                ListItem(
                    headlineContent = {
                        Text(
                            text = dog.name,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    supportingContent = {
                        Text(
                            text = dog.breed.ifBlank { "Dog profile" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingContent = {
                        DogAvatar(dog = dog, size = 38.dp, selected = selected)
                    },
                    colors = ListItemDefaults.colors(
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        }
                    ),
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onSelectDog(dog.id) }
                )
            }

            if (uiState.symptomTrackers.isNotEmpty()) {
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text(
                        text = "Symptom Timelines",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
                items(uiState.symptomTrackers, key = { "symptom_${it.id}" }) { tracker ->
                    val selected = uiState.selectedSymptomTrackerId == tracker.id
                    val count = uiState.countForTracker(tracker)
                    ListItem(
                        headlineContent = {
                            Text(
                                text = tracker.name,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Default.MonitorHeart,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingContent = {
                            Badge { Text(count.toString()) }
                        },
                        colors = ListItemDefaults.colors(
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            }
                        ),
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onSelectSymptomTracker(tracker.id) }
                    )
                }
            }

            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Text(
                    text = "All Categories",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
            items(HistoryCategory.entries, key = { "cat_${it.name}" }) { category ->
                val selected = uiState.selectedSymptomTrackerId == null && category == uiState.selectedCategory
                val count = uiState.countFor(category)
                ListItem(
                    headlineContent = {
                        Text(
                            text = category.label,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    leadingContent = {
                        Icon(
                            imageVector = categoryIcon(category),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingContent = {
                        Badge { Text(count.toString()) }
                    },
                    colors = ListItemDefaults.colors(
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        }
                    ),
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onSelectCategory(category) }
                )
            }
        }
    }
}

@Composable
private fun CompactSymptomAndCategoryFilterRow(
    uiState: DogHistoryUiState,
    onSelectCategory: (HistoryCategory) -> Unit,
    onSelectSymptomTracker: (Long?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(HistoryCategory.entries, key = { it.name }) { category ->
                val selected = uiState.selectedSymptomTrackerId == null && category == uiState.selectedCategory
                val count = uiState.countFor(category)
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCategory(category) },
                    leadingIcon = {
                        Icon(
                            imageVector = categoryIcon(category),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("${category.label} ($count)") }
                )
            }
        }

        if (uiState.symptomTrackers.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(uiState.symptomTrackers, key = { "chip_${it.id}" }) { tracker ->
                    val selected = uiState.selectedSymptomTrackerId == tracker.id
                    val count = uiState.countForTracker(tracker)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            onSelectSymptomTracker(if (selected) null else tracker.id)
                        },
                        label = { Text("${tracker.name} ($count)") }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryTimelinePane(
    uiState: DogHistoryUiState,
    selectedDog: DogProfile,
    isWideScreen: Boolean,
    onAddBathroomLogClick: () -> Unit,
    onDeleteBathroomLog: (BathroomLog) -> Unit,
    onAddCoughLogClick: () -> Unit,
    onDeleteCoughLog: (CoughLog) -> Unit,
    onAddGrowthPhotoClick: () -> Unit,
    onUpdateGrowthPhotoNotes: (GrowthPhotoLog, String) -> Unit,
    onDeleteGrowthPhoto: (GrowthPhotoLog) -> Unit,
    onScheduleGrowthReminder: (intervalDays: Int, hourOfDay: Int, minute: Int) -> Unit,
    onDisableGrowthReminder: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onAddMedicalRecordClick: () -> Unit,
    onImportVetClinicDocumentClick: () -> Unit,
    onShareVetSummaryClick: () -> Unit,
    onEditMedicalRecordClick: (MedicalRecord) -> Unit,
    onDeleteMedicalRecord: (MedicalRecord) -> Unit,
    onLogCustomTrackerClick: (HealthTracker) -> Unit,
    onAddCustomTrackerClick: () -> Unit,
    onDeleteCustomTrackerEntry: (CustomTrackerEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val customSymptomTrackers = uiState.symptomTrackers.filter { it.active && it.builtInKey == null }
    val activeSymptomFilter = uiState.selectedSymptomTracker
    val isGrowthPhotoView = uiState.isGrowthPhotoView
    val showLabTrends = activeSymptomFilter == null &&
        uiState.labMetricSeries.isNotEmpty() &&
        (uiState.selectedCategory == HistoryCategory.ALL ||
            uiState.selectedCategory == HistoryCategory.MEDICAL_RECORDS ||
            uiState.selectedCategory == HistoryCategory.CUSTOM_TRACKERS)
    val showXrayTimeline = activeSymptomFilter == null &&
        uiState.xrayTimelineItems.isNotEmpty() &&
        (uiState.selectedCategory == HistoryCategory.ALL ||
            uiState.selectedCategory == HistoryCategory.MEDICAL_RECORDS)

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
    ) {
        if (isGrowthPhotoView) {
            item(key = "growth_reminder_card") {
                GrowthReminderScheduleCard(
                    dog = selectedDog,
                    reminderConfig = uiState.growthReminderConfig
                        ?: GrowthReminderConfig.defaultForDog(selectedDog.id),
                    canScheduleExactAlarms = uiState.canScheduleExactAlarms,
                    onTakeGrowthPhotoClick = onAddGrowthPhotoClick,
                    onScheduleReminder = onScheduleGrowthReminder,
                    onDisableReminder = onDisableGrowthReminder,
                    onOpenExactAlarmSettings = onOpenExactAlarmSettings
                )
            }

            item(key = "growth_comparison_gallery") {
                GrowthPhotoComparisonGallery(
                    dog = selectedDog,
                    photos = uiState.growthPhotos,
                    isWideScreen = isWideScreen,
                    onTakeGrowthPhotoClick = onAddGrowthPhotoClick,
                    onUpdatePhotoNotes = onUpdateGrowthPhotoNotes,
                    onDeletePhoto = onDeleteGrowthPhoto
                )
            }
        } else {
            item(key = "quick_actions") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (activeSymptomFilter != null) {
                                    "Log ${activeSymptomFilter.name} for ${selectedDog.name}"
                                } else {
                                    "Quick Actions for ${selectedDog.name}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AssistChip(
                                onClick = onShareVetSummaryClick,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("Vet Summary PDF") }
                            )
                        }

                        if (activeSymptomFilter == null && uiState.selectedCategory == HistoryCategory.MEDICAL_RECORDS) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onImportVetClinicDocumentClick,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DocumentScanner,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Import Vet Clinic PDF / Doc")
                                }
                                FilledTonalButton(
                                    onClick = onAddMedicalRecordClick
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Manual")
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (activeSymptomFilter != null) {
                                when (activeSymptomFilter.builtInKey) {
                                    HealthTracker.BUILTIN_URINATION -> QuickLogChip("Bathroom", onAddBathroomLogClick)
                                    HealthTracker.BUILTIN_COUGH -> QuickLogChip("Cough", onAddCoughLogClick)
                                    HealthTracker.BUILTIN_FACIAL_GROWTH -> QuickLogChip("Take Growth Photo", onAddGrowthPhotoClick)
                                    else -> QuickLogChip(activeSymptomFilter.name) {
                                        onLogCustomTrackerClick(activeSymptomFilter)
                                    }
                                }
                            } else {
                                if (uiState.selectedCategory == HistoryCategory.ALL ||
                                    uiState.selectedCategory == HistoryCategory.BATHROOM
                                ) {
                                    QuickLogChip("Bathroom", onAddBathroomLogClick)
                                }
                                if (uiState.selectedCategory == HistoryCategory.ALL ||
                                    uiState.selectedCategory == HistoryCategory.COUGH
                                ) {
                                    QuickLogChip("Cough", onAddCoughLogClick)
                                }
                                if (uiState.selectedCategory == HistoryCategory.ALL) {
                                    QuickLogChip("Take Growth Photo", onAddGrowthPhotoClick)
                                    QuickLogChip("Import Vet Clinic Doc", onImportVetClinicDocumentClick)
                                }
                                if (uiState.selectedCategory == HistoryCategory.ALL ||
                                    uiState.selectedCategory == HistoryCategory.CUSTOM_TRACKERS
                                ) {
                                    customSymptomTrackers.forEach { tracker ->
                                        QuickLogChip(tracker.name) { onLogCustomTrackerClick(tracker) }
                                    }
                                    if (uiState.customTrackers.isEmpty() && customSymptomTrackers.isEmpty()) {
                                        QuickLogChip("New Lab Tracker", onAddCustomTrackerClick)
                                    } else {
                                        uiState.customTrackers.filter { it.active }.forEach { tracker ->
                                            QuickLogChip(tracker.name) { onLogCustomTrackerClick(tracker) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showLabTrends) {
                item(key = "lab_value_trends_card") {
                    LabValueTrendGraphCard(
                        seriesList = uiState.labMetricSeries,
                        recordsById = uiState.recordsById
                    )
                }
            }

            if (showXrayTimeline) {
                item(key = "xray_timeline_card") {
                    XrayTimelineComparisonCard(
                        xrayItems = uiState.xrayTimelineItems,
                        isWideScreen = isWideScreen
                    )
                }
            }

            if (uiState.timelineByDay.isEmpty()) {
                item(key = "empty_timeline") {
                    EmptyHistoryTimelineCard(
                        message = if (activeSymptomFilter != null) {
                            "No timeline entries logged yet for ${activeSymptomFilter.name}."
                        } else {
                            "No entries logged yet for ${selectedDog.name} in ${uiState.selectedCategory.label}."
                        }
                    )
                }
            } else {
                uiState.timelineByDay.forEach { dayGroup ->
                    item(key = "day_${dayGroup.dayStartEpochMs}") {
                        TimelineDateSectionHeader(
                            dateLabel = formatTimelineDayLabel(dayGroup.dayStartEpochMs),
                            eventCount = dayGroup.events.size
                        )
                    }
                    itemsIndexed(
                        items = dayGroup.events,
                        key = { _, event -> "hist_${event.uniqueKey}" }
                    ) { index, event ->
                        SymptomTimelineNodeRow(
                            event = event,
                            isFirst = index == 0,
                            isLast = index == dayGroup.events.lastIndex,
                            onDeleteBathroomLog = onDeleteBathroomLog,
                            onDeleteCoughLog = onDeleteCoughLog,
                            onDeleteGrowthPhoto = onDeleteGrowthPhoto,
                            onEditMedicalRecord = onEditMedicalRecordClick,
                            onDeleteMedicalRecord = onDeleteMedicalRecord,
                            onDeleteCustomTrackerEntry = onDeleteCustomTrackerEntry
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun QuickLogChip(
    label: String,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        },
        label = { Text(label) }
    )
}

@Composable
private fun EmptyHistoryTimelineCard(message: String) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp)
        )
    }
}

private fun categoryIcon(category: HistoryCategory): ImageVector = when (category) {
    HistoryCategory.ALL -> Icons.AutoMirrored.Filled.EventNote
    HistoryCategory.BATHROOM -> Icons.Default.WaterDrop
    HistoryCategory.COUGH -> Icons.Default.MonitorHeart
    HistoryCategory.GROWTH_PHOTOS -> Icons.Default.CameraAlt
    HistoryCategory.MEDICAL_RECORDS -> Icons.Default.Description
    HistoryCategory.CUSTOM_TRACKERS -> Icons.Default.Science
}
