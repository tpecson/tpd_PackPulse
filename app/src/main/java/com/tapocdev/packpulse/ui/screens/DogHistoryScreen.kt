package com.tapocdev.packpulse.ui.screens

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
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
import com.tapocdev.packpulse.data.storage.DogMediaStorage
import com.tapocdev.packpulse.ui.components.CompactDogSelectorStrip
import com.tapocdev.packpulse.ui.components.DogAvatar
import com.tapocdev.packpulse.ui.components.rememberLocalImageBitmap
import com.tapocdev.packpulse.ui.viewmodel.DogHistoryUiState
import com.tapocdev.packpulse.ui.viewmodel.HistoryCategory
import com.tapocdev.packpulse.ui.viewmodel.TimelineEvent
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DogHistoryScreen(
    uiState: DogHistoryUiState,
    isWideScreen: Boolean,
    onSelectDog: (Long) -> Unit,
    onSelectCategory: (HistoryCategory) -> Unit,
    onAddBathroomLogClick: (DogProfile) -> Unit,
    onDeleteBathroomLog: (BathroomLog) -> Unit,
    onAddCoughLogClick: (DogProfile) -> Unit,
    onDeleteCoughLog: (CoughLog) -> Unit,
    onAddGrowthPhotoClick: (DogProfile) -> Unit,
    onDeleteGrowthPhoto: (GrowthPhotoLog) -> Unit,
    onAddMedicalRecordClick: (DogProfile) -> Unit,
    onEditMedicalRecordClick: (MedicalRecord) -> Unit,
    onDeleteMedicalRecord: (MedicalRecord) -> Unit,
    onLogCustomTrackerClick: (HealthTracker) -> Unit,
    onAddCustomTrackerClick: (DogProfile) -> Unit,
    onDeleteCustomTrackerEntry: (CustomTrackerEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Chronological History",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = uiState.selectedDog?.let {
                                "${it.name} • ${uiState.selectedCategory.label}"
                            } ?: "Select a dog to inspect logs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                Text("No dog profiles found.")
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
                    modifier = Modifier.width(300.dp)
                )
                VerticalDivider()
                HistoryTimelinePane(
                    uiState = uiState,
                    selectedDog = selectedDog,
                    isWideLayout = true,
                    onAddBathroomLogClick = { onAddBathroomLogClick(selectedDog) },
                    onDeleteBathroomLog = onDeleteBathroomLog,
                    onAddCoughLogClick = { onAddCoughLogClick(selectedDog) },
                    onDeleteCoughLog = onDeleteCoughLog,
                    onAddGrowthPhotoClick = { onAddGrowthPhotoClick(selectedDog) },
                    onDeleteGrowthPhoto = onDeleteGrowthPhoto,
                    onAddMedicalRecordClick = { onAddMedicalRecordClick(selectedDog) },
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
                    onSelectDog = onSelectDog
                )
                CompactCategoryFilterRow(
                    uiState = uiState,
                    onSelectCategory = onSelectCategory
                )
                HorizontalDivider()
                HistoryTimelinePane(
                    uiState = uiState,
                    selectedDog = selectedDog,
                    isWideLayout = false,
                    onAddBathroomLogClick = { onAddBathroomLogClick(selectedDog) },
                    onDeleteBathroomLog = onDeleteBathroomLog,
                    onAddCoughLogClick = { onAddCoughLogClick(selectedDog) },
                    onDeleteCoughLog = onDeleteCoughLog,
                    onAddGrowthPhotoClick = { onAddGrowthPhotoClick(selectedDog) },
                    onDeleteGrowthPhoto = onDeleteGrowthPhoto,
                    onAddMedicalRecordClick = { onAddMedicalRecordClick(selectedDog) },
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
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            items(uiState.dogs, key = { "hist_dog_${it.id}" }) { dog ->
                val isSelected = dog.id == uiState.selectedDog?.id
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectDog(dog.id) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        DogAvatar(dog = dog, size = 36.dp, selected = isSelected)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dog.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                            Text(
                                text = dog.breed.ifBlank { "Dog profile" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Text(
                    text = "History Streams",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            items(HistoryCategory.entries, key = { it.name }) { category ->
                val selected = uiState.selectedCategory == category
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
                            contentDescription = null
                        )
                    },
                    trailingContent = {
                        Badge(
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            contentColor = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        ) {
                            Text(count.toString())
                        }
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
private fun CompactCategoryFilterRow(
    uiState: DogHistoryUiState,
    onSelectCategory: (HistoryCategory) -> Unit
) {
    val rowState = rememberLazyListState()
    LazyRow(
        state = rowState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(HistoryCategory.entries, key = { it.name }) { category ->
            val count = uiState.countFor(category)
            FilterChip(
                selected = uiState.selectedCategory == category,
                onClick = { onSelectCategory(category) },
                label = { Text("${category.label} ($count)") }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryTimelinePane(
    uiState: DogHistoryUiState,
    selectedDog: DogProfile,
    isWideLayout: Boolean,
    onAddBathroomLogClick: () -> Unit,
    onDeleteBathroomLog: (BathroomLog) -> Unit,
    onAddCoughLogClick: () -> Unit,
    onDeleteCoughLog: (CoughLog) -> Unit,
    onAddGrowthPhotoClick: () -> Unit,
    onDeleteGrowthPhoto: (GrowthPhotoLog) -> Unit,
    onAddMedicalRecordClick: () -> Unit,
    onEditMedicalRecordClick: (MedicalRecord) -> Unit,
    onDeleteMedicalRecord: (MedicalRecord) -> Unit,
    onLogCustomTrackerClick: (HealthTracker) -> Unit,
    onAddCustomTrackerClick: () -> Unit,
    onDeleteCustomTrackerEntry: (CustomTrackerEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val dateTimeFormatter = remember {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    }
    val dateFormatter = remember {
        DateFormat.getDateInstance(DateFormat.MEDIUM)
    }
    val trackerById = remember(uiState.customTrackers, uiState.symptomTrackers) {
        (uiState.customTrackers + uiState.symptomTrackers).associateBy { it.id }
    }
    val customSymptomTrackers = remember(uiState.symptomTrackers) {
        uiState.symptomTrackers.filter { it.active && it.builtInKey == null }
    }

    Column(modifier = modifier) {
        // Quick action bar tailored to the selected stream
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                when (uiState.selectedCategory) {
                    HistoryCategory.ALL -> {
                        QuickLogChip("+ Bathroom", Icons.Default.WaterDrop, onAddBathroomLogClick)
                        QuickLogChip("+ Cough", Icons.Default.MonitorHeart, onAddCoughLogClick)
                        QuickLogChip("+ Growth Photo", Icons.Default.CameraAlt, onAddGrowthPhotoClick)
                        QuickLogChip("+ Banfield Record", Icons.Default.Description, onAddMedicalRecordClick)
                        customSymptomTrackers.forEach { tracker ->
                            QuickLogChip(
                                label = "+ ${tracker.name}",
                                icon = Icons.Default.MonitorHeart,
                                onClick = { onLogCustomTrackerClick(tracker) }
                            )
                        }
                    }
                    HistoryCategory.BATHROOM -> {
                        QuickLogChip("Log Bathroom Event", Icons.Default.WaterDrop, onAddBathroomLogClick)
                    }
                    HistoryCategory.COUGH -> {
                        QuickLogChip("Log Cough & Fatigue", Icons.Default.MonitorHeart, onAddCoughLogClick)
                    }
                    HistoryCategory.GROWTH_PHOTOS -> {
                        QuickLogChip("Add Growth Photo", Icons.Default.CameraAlt, onAddGrowthPhotoClick)
                    }
                    HistoryCategory.MEDICAL_RECORDS -> {
                        QuickLogChip("Add Banfield / Vet Record", Icons.Default.Description, onAddMedicalRecordClick)
                    }
                    HistoryCategory.CUSTOM_TRACKERS -> {
                        QuickLogChip("New Future Tracker", Icons.Default.Science, onAddCustomTrackerClick)
                        (uiState.customTrackers.filter { it.active } + customSymptomTrackers).forEach { tracker ->
                            QuickLogChip(
                                label = "Log ${tracker.name}",
                                icon = Icons.Default.Add,
                                onClick = { onLogCustomTrackerClick(tracker) }
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider()

        if (uiState.selectedCategory == HistoryCategory.GROWTH_PHOTOS && isWideLayout) {
            if (uiState.growthPhotos.isEmpty()) {
                EmptyHistoryState(
                    title = "No growth photos for ${selectedDog.name} yet",
                    subtitle = "Add chronological photos to compare facial growth size and framing over time."
                )
            } else {
                val gridState = rememberLazyGridState()
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(260.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(uiState.growthPhotos, key = { it.id }) { photo ->
                        GrowthPhotoHistoryCard(
                            photo = photo,
                            timestampText = dateTimeFormatter.format(Date(photo.timestampEpochMs)),
                            onDelete = { onDeleteGrowthPhoto(photo) }
                        )
                    }
                }
            }
            return
        }

        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            when (uiState.selectedCategory) {
                HistoryCategory.ALL -> {
                    if (uiState.allChronologicalEvents.isEmpty()) {
                        item {
                            EmptyHistoryState(
                                title = "No history logged for ${selectedDog.name}",
                                subtitle = "Use the quick actions above to log bathroom trips, cough episodes, growth photos, or Banfield medical records."
                            )
                        }
                    } else {
                        items(uiState.allChronologicalEvents, key = { it.uniqueKey }) { event ->
                            when (event) {
                                is TimelineEvent.Bathroom -> BathroomHistoryCard(
                                    log = event.log,
                                    timestampText = dateTimeFormatter.format(Date(event.log.timestampEpochMs)),
                                    onDelete = { onDeleteBathroomLog(event.log) }
                                )
                                is TimelineEvent.Cough -> CoughHistoryCard(
                                    log = event.log,
                                    timestampText = dateTimeFormatter.format(Date(event.log.timestampEpochMs)),
                                    onDelete = { onDeleteCoughLog(event.log) }
                                )
                                is TimelineEvent.GrowthPhoto -> GrowthPhotoHistoryCard(
                                    photo = event.log,
                                    timestampText = dateTimeFormatter.format(Date(event.log.timestampEpochMs)),
                                    onDelete = { onDeleteGrowthPhoto(event.log) }
                                )
                                is TimelineEvent.Medical -> MedicalRecordHistoryCard(
                                    record = event.record,
                                    visitDateText = dateFormatter.format(Date(event.record.visitDateEpochMs)),
                                    onEdit = { onEditMedicalRecordClick(event.record) },
                                    onDelete = { onDeleteMedicalRecord(event.record) }
                                )
                                is TimelineEvent.CustomReading -> CustomTrackerHistoryCard(
                                    entry = event.entry,
                                    trackerName = event.trackerName,
                                    trackerType = event.trackerType,
                                    timestampText = dateTimeFormatter.format(Date(event.entry.timestampEpochMs)),
                                    onDelete = { onDeleteCustomTrackerEntry(event.entry) }
                                )
                            }
                        }
                    }
                }

                HistoryCategory.BATHROOM -> {
                    if (uiState.bathroomLogs.isEmpty()) {
                        item {
                            EmptyHistoryState(
                                title = "No bathroom logs for ${selectedDog.name}",
                                subtitle = "Track normal urination, frequent/small volume episodes, accidents, and bowel movements."
                            )
                        }
                    } else {
                        items(uiState.bathroomLogs, key = { it.id }) { log ->
                            BathroomHistoryCard(
                                log = log,
                                timestampText = dateTimeFormatter.format(Date(log.timestampEpochMs)),
                                onDelete = { onDeleteBathroomLog(log) }
                            )
                        }
                    }
                }

                HistoryCategory.COUGH -> {
                    if (uiState.coughLogs.isEmpty()) {
                        item {
                            EmptyHistoryState(
                                title = "No cough logs for ${selectedDog.name}",
                                subtitle = "Record cough timestamps, episode triggers, and post-cough fatigue levels."
                            )
                        }
                    } else {
                        items(uiState.coughLogs, key = { it.id }) { log ->
                            CoughHistoryCard(
                                log = log,
                                timestampText = dateTimeFormatter.format(Date(log.timestampEpochMs)),
                                onDelete = { onDeleteCoughLog(log) }
                            )
                        }
                    }
                }

                HistoryCategory.GROWTH_PHOTOS -> {
                    if (uiState.growthPhotos.isEmpty()) {
                        item {
                            EmptyHistoryState(
                                title = "No growth photos for ${selectedDog.name}",
                                subtitle = "Store full-resolution chronological photos of facial growths for consistent comparison."
                            )
                        }
                    } else {
                        items(uiState.growthPhotos, key = { it.id }) { photo ->
                            GrowthPhotoHistoryCard(
                                photo = photo,
                                timestampText = dateTimeFormatter.format(Date(photo.timestampEpochMs)),
                                onDelete = { onDeleteGrowthPhoto(photo) }
                            )
                        }
                    }
                }

                HistoryCategory.MEDICAL_RECORDS -> {
                    if (uiState.medicalRecords.isEmpty()) {
                        item {
                            EmptyHistoryState(
                                title = "No Banfield medical records for ${selectedDog.name}",
                                subtitle = "Add Banfield PDF summaries, diagnoses, vaccines, and prescribed medications."
                            )
                        }
                    } else {
                        items(uiState.medicalRecords, key = { it.id }) { record ->
                            MedicalRecordHistoryCard(
                                record = record,
                                visitDateText = dateFormatter.format(Date(record.visitDateEpochMs)),
                                onEdit = { onEditMedicalRecordClick(record) },
                                onDelete = { onDeleteMedicalRecord(record) }
                            )
                        }
                    }
                }

                HistoryCategory.CUSTOM_TRACKERS -> {
                    if (uiState.customTrackerEntries.isEmpty()) {
                        item {
                            EmptyHistoryState(
                                title = "No custom / lab readings for ${selectedDog.name}",
                                subtitle = "Create a future tracker like White Blood Cell Count (Lab Input) and log readings here."
                            )
                        }
                    } else {
                        items(uiState.customTrackerEntries, key = { it.id }) { entry ->
                            val tracker = trackerById[entry.trackerId]
                            CustomTrackerHistoryCard(
                                entry = entry,
                                trackerName = tracker?.name ?: "Custom Tracker",
                                trackerType = tracker?.trackerType ?: HealthTracker.TYPE_LAB_INPUT,
                                timestampText = dateTimeFormatter.format(Date(entry.timestampEpochMs)),
                                onDelete = { onDeleteCustomTrackerEntry(entry) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickLogChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        }
    )
}

@Composable
private fun BathroomHistoryCard(
    log: BathroomLog,
    timestampText: String,
    onDelete: () -> Unit
) {
    val label = when (log.bathroomType) {
        BathroomLog.TYPE_NORMAL_URINATION -> "Normal Urination"
        BathroomLog.TYPE_FREQUENT_SMALL_VOLUME -> "Frequent / Small Volume"
        BathroomLog.TYPE_ACCIDENT -> "Accident"
        BathroomLog.TYPE_BOWEL_MOVEMENT -> "Bowel Movement"
        else -> log.bathroomType
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.WaterDrop,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    text = timestampText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (log.notes.isNotBlank()) {
                    Text(text = log.notes, style = MaterialTheme.typography.bodySmall)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete bathroom log",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CoughHistoryCard(
    log: CoughLog,
    timestampText: String,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.MonitorHeart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val heading = buildString {
                    append("Cough • Fatigue: ${log.fatigueLevel}")
                    if (log.episodeTag.isNotBlank()) append(" (${log.episodeTag})")
                }
                Text(text = heading, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    text = timestampText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (log.notes.isNotBlank()) {
                    Text(text = log.notes, style = MaterialTheme.typography.bodySmall)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete cough log",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun GrowthPhotoHistoryCard(
    photo: GrowthPhotoLog,
    timestampText: String,
    onDelete: () -> Unit
) {
    val bitmap = rememberLocalImageBitmap(photo.photoPath, maxDimensionPx = 768).value

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Growth photo taken $timestampText",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Facial Growth Photo",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = timestampText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (photo.notes.isNotBlank()) {
                        Text(text = photo.notes, style = MaterialTheme.typography.bodySmall)
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete growth photo",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MedicalRecordHistoryCard(
    record: MedicalRecord,
    visitDateText: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val sourceLabel = when (record.sourceType) {
        MedicalRecord.SOURCE_BANFIELD_PDF -> "Banfield PDF"
        MedicalRecord.SOURCE_VET_SUMMARY -> "Vet Summary"
        else -> "Manual Record"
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
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "$visitDateText • $sourceLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit medical record",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete medical record",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (record.summary.isNotBlank()) {
                Text(text = record.summary, style = MaterialTheme.typography.bodyMedium)
            }
            if (record.medicationsText.isNotBlank()) {
                Text(
                    text = "Medications: ${record.medicationsText}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (record.sourceUriOrPath.isNotBlank()) {
                Text(
                    text = "File: ${record.sourceUriOrPath}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CustomTrackerHistoryCard(
    entry: CustomTrackerEntry,
    trackerName: String,
    trackerType: String,
    timestampText: String,
    onDelete: () -> Unit
) {
    val isMedia = trackerType == HealthTracker.TYPE_IMAGE_MEDIA
    val isVideo = isMedia && DogMediaStorage.isVideoPath(entry.valueText)
    val bitmap = if (isMedia && !isVideo) {
        rememberLocalImageBitmap(entry.valueText, maxDimensionPx = 512).value
    } else {
        null
    }
    val unitSuffix = if (entry.unit.isNotBlank()) " ${entry.unit}" else ""

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "$trackerName photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = when {
                        isVideo -> Icons.Default.Videocam
                        isMedia -> Icons.Default.PermMedia
                        else -> Icons.Default.Science
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val headline = if (isMedia) {
                        val fileName = entry.valueText.substringAfterLast('/')
                        "$trackerName • ${if (isVideo) "Video" else "Photo"} ($fileName)"
                    } else {
                        "$trackerName: ${entry.valueText}$unitSuffix"
                    }
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "$timestampText • ${HealthTracker.displayTypeLabel(trackerType)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (entry.notes.isNotBlank()) {
                        Text(text = entry.notes, style = MaterialTheme.typography.bodySmall)
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete tracker entry",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyHistoryState(
    title: String,
    subtitle: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp, horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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
