package com.tapocdev.packpulse.ui.screens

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import com.tapocdev.packpulse.ui.components.DogAvatar
import com.tapocdev.packpulse.ui.components.SymptomTimelineNodeRow
import com.tapocdev.packpulse.ui.components.TodayFacialGrowthCard
import com.tapocdev.packpulse.ui.viewmodel.DailyMedicationStatus
import com.tapocdev.packpulse.ui.viewmodel.TodayUiState
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    uiState: TodayUiState,
    isWideScreen: Boolean,
    onSelectDog: (Long) -> Unit,
    onOpenQuickEntry: (DogProfile, Long?) -> Unit,
    onTakeGrowthPhotoClick: (DogProfile) -> Unit,
    onOpenGrowthGallery: () -> Unit,
    onGiveMedicationDose: (MedicationSchedule) -> Unit,
    onUndoMedicationDose: (MedicationSchedule) -> Unit,
    onAddMedicationClick: (DogProfile) -> Unit,
    onEditMedicationClick: (MedicationSchedule) -> Unit,
    onDeleteBathroomLog: (BathroomLog) -> Unit,
    onDeleteCoughLog: (CoughLog) -> Unit,
    onDeleteGrowthPhoto: (GrowthPhotoLog) -> Unit,
    onDeleteCustomTrackerEntry: (CustomTrackerEntry) -> Unit,
    onOpenFullHistory: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    onShareVetSummaryClick: (DogProfile) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val todayLabel = remember(uiState.dayStartEpochMs) {
        val ts = if (uiState.dayStartEpochMs > 0L) uiState.dayStartEpochMs else System.currentTimeMillis()
        DateFormat.getDateInstance(DateFormat.FULL).format(Date(ts))
    }

    val selectedDog = uiState.selectedDog

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Today",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = todayLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (selectedDog != null) {
                        IconButton(onClick = { onShareVetSummaryClick(selectedDog) }) {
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
        floatingActionButton = {
            if (selectedDog != null) {
                ExtendedFloatingActionButton(
                    onClick = { onOpenQuickEntry(selectedDog, null) },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Quick Entry") }
                )
            }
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
                    Text("No active dog profiles available.")
                    Button(onClick = onOpenSettingsClick) {
                        Icon(Icons.Default.Settings, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Settings")
                    }
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            DogTodayTabBar(
                dogs = uiState.dogs,
                selectedDogId = selectedDog.id,
                onSelectDog = onSelectDog
            )

            if (isWideScreen) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    LazyColumn(
                        state = rememberLazyListState(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                    ) {
                        item(key = "quick_actions_wide") {
                            TodayQuickSymptomCard(
                                dog = selectedDog,
                                activeSymptoms = uiState.activeSymptomTrackers,
                                onOpenQuickEntry = { trackerId ->
                                    onOpenQuickEntry(selectedDog, trackerId)
                                }
                            )
                        }
                        if (uiState.hasFacialGrowthFocus) {
                            item(key = "facial_growth_wide") {
                                TodayFacialGrowthCard(
                                    dog = selectedDog,
                                    latestPhoto = uiState.latestGrowthPhoto,
                                    totalPhotos = uiState.growthPhotoCount,
                                    reminderConfig = uiState.growthReminderConfig,
                                    onTakeGrowthPhotoClick = { onTakeGrowthPhotoClick(selectedDog) },
                                    onOpenGalleryClick = onOpenGrowthGallery
                                )
                            }
                        }
                        item(key = "meds_today_wide") {
                            MedicationsTodayCard(
                                dog = selectedDog,
                                dailyMedications = uiState.dailyMedications,
                                totalGiven = uiState.totalDosesGivenToday,
                                totalDue = uiState.totalDosesDueToday,
                                onGiveDose = onGiveMedicationDose,
                                onUndoDose = onUndoMedicationDose,
                                onAddMedicationClick = { onAddMedicationClick(selectedDog) },
                                onEditMedicationClick = onEditMedicationClick
                            )
                        }
                        item { Spacer(modifier = Modifier.height(72.dp)) }
                    }

                    VerticalDivider()

                    TodayTimelinePane(
                        dog = selectedDog,
                        events = uiState.todaySymptomTimeline,
                        onOpenQuickEntry = { onOpenQuickEntry(selectedDog, null) },
                        onOpenFullHistory = onOpenFullHistory,
                        onDeleteBathroomLog = onDeleteBathroomLog,
                        onDeleteCoughLog = onDeleteCoughLog,
                        onDeleteGrowthPhoto = onDeleteGrowthPhoto,
                        onDeleteCustomTrackerEntry = onDeleteCustomTrackerEntry,
                        modifier = Modifier
                            .weight(1.05f)
                            .fillMaxHeight()
                    )
                }
            } else {
                LazyColumn(
                    state = rememberLazyListState(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    item(key = "quick_actions_compact") {
                        TodayQuickSymptomCard(
                            dog = selectedDog,
                            activeSymptoms = uiState.activeSymptomTrackers,
                            onOpenQuickEntry = { trackerId ->
                                onOpenQuickEntry(selectedDog, trackerId)
                            }
                        )
                    }

                    if (uiState.hasFacialGrowthFocus) {
                        item(key = "facial_growth_compact") {
                            TodayFacialGrowthCard(
                                dog = selectedDog,
                                latestPhoto = uiState.latestGrowthPhoto,
                                totalPhotos = uiState.growthPhotoCount,
                                reminderConfig = uiState.growthReminderConfig,
                                onTakeGrowthPhotoClick = { onTakeGrowthPhotoClick(selectedDog) },
                                onOpenGalleryClick = onOpenGrowthGallery
                            )
                        }
                    }

                    item(key = "meds_today_compact") {
                        MedicationsTodayCard(
                            dog = selectedDog,
                            dailyMedications = uiState.dailyMedications,
                            totalGiven = uiState.totalDosesGivenToday,
                            totalDue = uiState.totalDosesDueToday,
                            onGiveDose = onGiveMedicationDose,
                            onUndoDose = onUndoMedicationDose,
                            onAddMedicationClick = { onAddMedicationClick(selectedDog) },
                            onEditMedicationClick = onEditMedicationClick
                        )
                    }

                    item(key = "timeline_header_compact") {
                        TodayTimelineSectionHeader(
                            count = uiState.todaySymptomTimeline.size,
                            onOpenFullHistory = onOpenFullHistory
                        )
                    }

                    if (uiState.todaySymptomTimeline.isEmpty()) {
                        item(key = "timeline_empty_compact") {
                            EmptyTodayTimelineCard(
                                dogName = selectedDog.name,
                                onOpenQuickEntry = { onOpenQuickEntry(selectedDog, null) }
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = uiState.todaySymptomTimeline,
                            key = { _, event -> event.uniqueKey }
                        ) { index, event ->
                            SymptomTimelineNodeRow(
                                event = event,
                                isFirst = index == 0,
                                isLast = index == uiState.todaySymptomTimeline.lastIndex,
                                onDeleteBathroomLog = onDeleteBathroomLog,
                                onDeleteCoughLog = onDeleteCoughLog,
                                onDeleteGrowthPhoto = onDeleteGrowthPhoto,
                                onDeleteCustomTrackerEntry = onDeleteCustomTrackerEntry
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(76.dp)) }
                }
            }
        }
    }
}

@Composable
private fun DogTodayTabBar(
    dogs: List<DogProfile>,
    selectedDogId: Long,
    onSelectDog: (Long) -> Unit
) {
    if (dogs.isEmpty()) return
    val selectedIndex = dogs.indexOfFirst { it.id == selectedDogId }.coerceAtLeast(0)

    if (dogs.size <= 3) {
        PrimaryTabRow(selectedTabIndex = selectedIndex) {
            dogs.forEach { dog ->
                Tab(
                    selected = dog.id == selectedDogId,
                    onClick = { onSelectDog(dog.id) },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DogAvatar(
                                dog = dog,
                                size = 26.dp,
                                selected = dog.id == selectedDogId
                            )
                            Text(
                                text = dog.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (dog.id == selectedDogId) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                )
            }
        }
    } else {
        PrimaryScrollableTabRow(selectedTabIndex = selectedIndex) {
            dogs.forEach { dog ->
                Tab(
                    selected = dog.id == selectedDogId,
                    onClick = { onSelectDog(dog.id) },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DogAvatar(
                                dog = dog,
                                size = 26.dp,
                                selected = dog.id == selectedDogId
                            )
                            Text(text = dog.name, maxLines = 1)
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodayQuickSymptomCard(
    dog: DogProfile,
    activeSymptoms: List<HealthTracker>,
    onOpenQuickEntry: (trackerId: Long?) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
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
                        imageVector = Icons.Default.MonitorHeart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Quick Symptom Entry",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                FilledTonalButton(
                    onClick = { onOpenQuickEntry(null) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Log")
                }
            }

            if (activeSymptoms.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeSymptoms.forEach { tracker ->
                        AssistChip(
                            onClick = { onOpenQuickEntry(tracker.id) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(tracker.name) }
                        )
                    }
                }
            } else {
                Text(
                    text = "Tap Log to record urination, coughing, facial growth photos, or custom symptoms for ${dog.name}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MedicationsTodayCard(
    dog: DogProfile,
    dailyMedications: List<DailyMedicationStatus>,
    totalGiven: Int,
    totalDue: Int,
    onGiveDose: (MedicationSchedule) -> Unit,
    onUndoDose: (MedicationSchedule) -> Unit,
    onAddMedicationClick: () -> Unit,
    onEditMedicationClick: (MedicationSchedule) -> Unit
) {
    val timeFormatter = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }

    Card(modifier = Modifier.fillMaxWidth()) {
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Medication,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Medications Today",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (totalDue > 0) {
                            Text(
                                text = "$totalGiven of $totalDue doses given today",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                TextButton(onClick = onAddMedicationClick) {
                    Icon(
                        imageVector = Icons.Default.DocumentScanner,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Scan / Add Rx")
                }
            }

            if (dailyMedications.isEmpty()) {
                Text(
                    text = "No active medications scheduled for ${dog.name} today. Tap Scan / Add Rx to add or scan a prescription bottle.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                dailyMedications.forEachIndexed { index, status ->
                    if (index > 0) HorizontalDivider()
                    val schedule = status.schedule
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = schedule.medicationName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (status.isComplete) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "All doses complete",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${schedule.dosage} • ${schedule.formattedScheduleSummary()} • ${status.givenCount}/${status.targetDoses} ${status.periodLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (status.isComplete) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                if (schedule.scheduleNotes.isNotBlank()) {
                                    Text(
                                        text = schedule.scheduleNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (schedule.prescriptionTranscript.isNotBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "AI prescription scanned",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                            }
                            TextButton(onClick = { onEditMedicationClick(schedule) }) {
                                Text("Details")
                            }
                        }

                        if (status.dosesGivenToday.isNotEmpty()) {
                            val givenTimes = status.dosesGivenToday
                                .sortedBy { it.timestampEpochMs }
                                .joinToString(" • ") {
                                    timeFormatter.format(Date(it.timestampEpochMs))
                                }
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Given today: $givenTimes",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (status.isComplete) {
                                FilledTonalButton(
                                    onClick = { onGiveDose(schedule) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Log Extra Dose")
                                }
                            } else {
                                Button(
                                    onClick = { onGiveDose(schedule) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Mark Dose ${status.givenCount + 1} of ${status.targetDoses} Given")
                                }
                            }

                            if (status.dosesGivenToday.isNotEmpty()) {
                                IconButton(onClick = { onUndoDose(schedule) }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = "Undo last dose today"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayTimelinePane(
    dog: DogProfile,
    events: List<com.tapocdev.packpulse.ui.viewmodel.TimelineEvent>,
    onOpenQuickEntry: () -> Unit,
    onOpenFullHistory: () -> Unit,
    onDeleteBathroomLog: (BathroomLog) -> Unit,
    onDeleteCoughLog: (CoughLog) -> Unit,
    onDeleteGrowthPhoto: (GrowthPhotoLog) -> Unit,
    onDeleteCustomTrackerEntry: (CustomTrackerEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        state = rememberLazyListState(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        item(key = "timeline_header_wide") {
            TodayTimelineSectionHeader(
                count = events.size,
                onOpenFullHistory = onOpenFullHistory
            )
        }
        if (events.isEmpty()) {
            item(key = "timeline_empty_wide") {
                EmptyTodayTimelineCard(
                    dogName = dog.name,
                    onOpenQuickEntry = onOpenQuickEntry
                )
            }
        } else {
            itemsIndexed(
                items = events,
                key = { _, event -> event.uniqueKey }
            ) { index, event ->
                SymptomTimelineNodeRow(
                    event = event,
                    isFirst = index == 0,
                    isLast = index == events.lastIndex,
                    onDeleteBathroomLog = onDeleteBathroomLog,
                    onDeleteCoughLog = onDeleteCoughLog,
                    onDeleteGrowthPhoto = onDeleteGrowthPhoto,
                    onDeleteCustomTrackerEntry = onDeleteCustomTrackerEntry
                )
            }
        }
        item { Spacer(modifier = Modifier.height(76.dp)) }
    }
}

@Composable
private fun TodayTimelineSectionHeader(
    count: Int,
    onOpenFullHistory: () -> Unit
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
                imageVector = Icons.Default.Timeline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary
            )
            Column {
                Text(
                    text = "Today's Symptom Timeline",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "$count ${if (count == 1) "entry" else "entries"} logged today",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        TextButton(onClick = onOpenFullHistory) {
            Text("Full History")
        }
    }
}

@Composable
private fun EmptyTodayTimelineCard(
    dogName: String,
    onOpenQuickEntry: () -> Unit
) {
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
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "No symptoms logged yet today for $dogName.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FilledTonalButton(onClick = onOpenQuickEntry) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Log First Symptom Today")
            }
        }
    }
}
