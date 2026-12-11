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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tapocdev.packpulse.data.local.entity.ClothingAndBootMeasurements
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MeasurementLog
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import com.tapocdev.packpulse.data.local.entity.TrackedMeasurementCategory
import com.tapocdev.packpulse.data.settings.MeasurementUnitConverter
import com.tapocdev.packpulse.data.settings.UnitSystem
import com.tapocdev.packpulse.ui.components.CompactDogSelectorStrip
import com.tapocdev.packpulse.ui.components.DogAvatar
import com.tapocdev.packpulse.ui.components.ExpandedDogSelectorPane
import com.tapocdev.packpulse.ui.viewmodel.DogProfileUiState
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DogProfileScreen(
    uiState: DogProfileUiState,
    isWideScreen: Boolean,
    onSelectDog: (Long) -> Unit,
    onOpenSettingsClick: () -> Unit,
    onChangeAvatarClick: (DogProfile) -> Unit,
    onEditProfileClick: (DogProfile) -> Unit,
    onAddMeasurementClick: (DogProfile, String?) -> Unit,
    onDeleteMeasurement: (MeasurementLog) -> Unit,
    onAddMedicationClick: (DogProfile) -> Unit,
    onEditMedicationClick: (MedicationSchedule) -> Unit,
    onToggleMedication: (MedicationSchedule) -> Unit,
    onAddSymptomTrackerClick: (DogProfile) -> Unit,
    onEditSymptomTrackerClick: (HealthTracker) -> Unit,
    onRemoveSymptomTracker: (HealthTracker) -> Unit,
    onLogSymptomTrackerClick: (HealthTracker) -> Unit,
    onToggleTracker: (HealthTracker) -> Unit,
    onAddCustomTrackerClick: (DogProfile) -> Unit,
    onEditCustomTrackerClick: (HealthTracker) -> Unit,
    onLogCustomTrackerClick: (HealthTracker) -> Unit,
    onShareVetSummaryClick: (DogProfile) -> Unit = {},
    onOpenClothingAndBootSizesClick: (DogProfile) -> Unit = {},
    onOpenMeasurementGraphsClick: (DogProfile, TrackedMeasurementCategory?) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "PackPulse Profiles",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = uiState.selectedDog?.let {
                                "Managing ${it.name} • ${uiState.dogs.size} dogs in pack"
                            } ?: "Local-first multi-dog health hub",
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
                    Text("No active dog profiles visible.")
                    Button(onClick = onOpenSettingsClick) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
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
                ExpandedDogSelectorPane(
                    dogs = uiState.dogs,
                    selectedDogId = selectedDog.id,
                    activeMedicationCountByDog = uiState.activeMedicationCountByDog,
                    activeTrackerCountByDog = uiState.activeTrackerCountByDog,
                    onSelectDog = onSelectDog,
                    onEditDog = onEditProfileClick,
                    unitSystem = uiState.unitSystem,
                    modifier = Modifier.width(308.dp)
                )
                VerticalDivider()
                ProfileContentPane(
                    dog = selectedDog,
                    measurements = uiState.measurements,
                    measurementTypes = uiState.measurementTypes,
                    unitSystem = uiState.unitSystem,
                    medications = uiState.medications,
                    symptomTrackers = uiState.symptomTrackers,
                    customTrackers = uiState.customTrackers,
                    customTrackerEntries = uiState.customTrackerEntries,
                    isWideLayout = true,
                    onChangeAvatarClick = { onChangeAvatarClick(selectedDog) },
                    onEditProfileClick = { onEditProfileClick(selectedDog) },
                    onAddMeasurementClick = { presetLabel -> onAddMeasurementClick(selectedDog, presetLabel) },
                    onDeleteMeasurement = onDeleteMeasurement,
                    onAddMedicationClick = { onAddMedicationClick(selectedDog) },
                    onEditMedicationClick = onEditMedicationClick,
                    onToggleMedication = onToggleMedication,
                    onAddSymptomTrackerClick = { onAddSymptomTrackerClick(selectedDog) },
                    onEditSymptomTrackerClick = onEditSymptomTrackerClick,
                    onRemoveSymptomTracker = onRemoveSymptomTracker,
                    onLogSymptomTrackerClick = onLogSymptomTrackerClick,
                    onToggleTracker = onToggleTracker,
                    onAddCustomTrackerClick = { onAddCustomTrackerClick(selectedDog) },
                    onEditCustomTrackerClick = onEditCustomTrackerClick,
                    onLogCustomTrackerClick = onLogCustomTrackerClick,
                    onShareVetSummaryClick = { onShareVetSummaryClick(selectedDog) },
                    onOpenClothingAndBootSizesClick = { onOpenClothingAndBootSizesClick(selectedDog) },
                    onOpenMeasurementGraphsClick = { category ->
                        onOpenMeasurementGraphsClick(selectedDog, category)
                    },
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
                    unitSystem = uiState.unitSystem
                )
                HorizontalDivider()
                ProfileContentPane(
                    dog = selectedDog,
                    measurements = uiState.measurements,
                    measurementTypes = uiState.measurementTypes,
                    unitSystem = uiState.unitSystem,
                    medications = uiState.medications,
                    symptomTrackers = uiState.symptomTrackers,
                    customTrackers = uiState.customTrackers,
                    customTrackerEntries = uiState.customTrackerEntries,
                    isWideLayout = false,
                    onChangeAvatarClick = { onChangeAvatarClick(selectedDog) },
                    onEditProfileClick = { onEditProfileClick(selectedDog) },
                    onAddMeasurementClick = { presetLabel -> onAddMeasurementClick(selectedDog, presetLabel) },
                    onDeleteMeasurement = onDeleteMeasurement,
                    onAddMedicationClick = { onAddMedicationClick(selectedDog) },
                    onEditMedicationClick = onEditMedicationClick,
                    onToggleMedication = onToggleMedication,
                    onAddSymptomTrackerClick = { onAddSymptomTrackerClick(selectedDog) },
                    onEditSymptomTrackerClick = onEditSymptomTrackerClick,
                    onRemoveSymptomTracker = onRemoveSymptomTracker,
                    onLogSymptomTrackerClick = onLogSymptomTrackerClick,
                    onToggleTracker = onToggleTracker,
                    onAddCustomTrackerClick = { onAddCustomTrackerClick(selectedDog) },
                    onEditCustomTrackerClick = onEditCustomTrackerClick,
                    onLogCustomTrackerClick = onLogCustomTrackerClick,
                    onShareVetSummaryClick = { onShareVetSummaryClick(selectedDog) },
                    onOpenClothingAndBootSizesClick = { onOpenClothingAndBootSizesClick(selectedDog) },
                    onOpenMeasurementGraphsClick = { category ->
                        onOpenMeasurementGraphsClick(selectedDog, category)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ProfileContentPane(
    dog: DogProfile,
    measurements: List<MeasurementLog>,
    measurementTypes: List<String>,
    unitSystem: UnitSystem,
    medications: List<MedicationSchedule>,
    symptomTrackers: List<HealthTracker>,
    customTrackers: List<HealthTracker>,
    customTrackerEntries: List<CustomTrackerEntry>,
    isWideLayout: Boolean,
    onChangeAvatarClick: () -> Unit,
    onEditProfileClick: () -> Unit,
    onAddMeasurementClick: (String?) -> Unit,
    onDeleteMeasurement: (MeasurementLog) -> Unit,
    onAddMedicationClick: () -> Unit,
    onEditMedicationClick: (MedicationSchedule) -> Unit,
    onToggleMedication: (MedicationSchedule) -> Unit,
    onAddSymptomTrackerClick: () -> Unit,
    onEditSymptomTrackerClick: (HealthTracker) -> Unit,
    onRemoveSymptomTracker: (HealthTracker) -> Unit,
    onLogSymptomTrackerClick: (HealthTracker) -> Unit,
    onToggleTracker: (HealthTracker) -> Unit,
    onAddCustomTrackerClick: () -> Unit,
    onEditCustomTrackerClick: (HealthTracker) -> Unit,
    onLogCustomTrackerClick: (HealthTracker) -> Unit,
    onShareVetSummaryClick: () -> Unit,
    onOpenClothingAndBootSizesClick: () -> Unit,
    onOpenMeasurementGraphsClick: (TrackedMeasurementCategory?) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val latestByTrackerId = remember(customTrackerEntries) {
        customTrackerEntries.groupBy { it.trackerId }.mapValues { it.value.firstOrNull() }
    }
    val activeMedications = remember(medications) {
        medications.filter { it.active }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
    ) {
        item(key = "hero_${dog.id}") {
            DogHeroHeaderCard(
                dog = dog,
                unitSystem = unitSystem,
                activeMedications = activeMedications,
                onChangeAvatarClick = onChangeAvatarClick,
                onEditProfileClick = onEditProfileClick,
                onShareVetSummaryClick = onShareVetSummaryClick,
                onOpenClothingAndBootSizesClick = onOpenClothingAndBootSizesClick,
                onOpenMeasurementGraphsClick = { onOpenMeasurementGraphsClick(null) }
            )
        }

        if (isWideLayout) {
            item(key = "vitals_and_meds_wide") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    VitalsAndMeasurementsCard(
                        dog = dog,
                        measurements = measurements,
                        measurementTypes = measurementTypes,
                        unitSystem = unitSystem,
                        onAddMeasurementClick = onAddMeasurementClick,
                        onDeleteMeasurement = onDeleteMeasurement,
                        onOpenClothingAndBootSizesClick = onOpenClothingAndBootSizesClick,
                        onOpenMeasurementGraphsClick = { onOpenMeasurementGraphsClick(null) },
                        modifier = Modifier.weight(1f)
                    )
                    MedicationsCard(
                        medications = medications,
                        onAddMedicationClick = onAddMedicationClick,
                        onEditMedicationClick = onEditMedicationClick,
                        onToggleMedication = onToggleMedication,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "trackers_wide") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    SymptomTrackersCard(
                        dogName = dog.name,
                        trackers = symptomTrackers,
                        onAddSymptomClick = onAddSymptomTrackerClick,
                        onEditTrackerClick = onEditSymptomTrackerClick,
                        onRemoveTracker = onRemoveSymptomTracker,
                        onLogTrackerClick = onLogSymptomTrackerClick,
                        onToggleTracker = onToggleTracker,
                        modifier = Modifier.weight(1f)
                    )
                    CustomTrackersCard(
                        trackers = customTrackers,
                        latestEntryByTrackerId = latestByTrackerId,
                        onAddTrackerClick = onAddCustomTrackerClick,
                        onEditTrackerClick = onEditCustomTrackerClick,
                        onToggleTracker = onToggleTracker,
                        onLogEntryClick = onLogCustomTrackerClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            item(key = "meds_compact") {
                MedicationsCard(
                    medications = medications,
                    onAddMedicationClick = onAddMedicationClick,
                    onEditMedicationClick = onEditMedicationClick,
                    onToggleMedication = onToggleMedication
                )
            }
            item(key = "vitals_compact") {
                VitalsAndMeasurementsCard(
                    dog = dog,
                    measurements = measurements,
                    measurementTypes = measurementTypes,
                    unitSystem = unitSystem,
                    onAddMeasurementClick = onAddMeasurementClick,
                    onDeleteMeasurement = onDeleteMeasurement,
                    onOpenClothingAndBootSizesClick = onOpenClothingAndBootSizesClick,
                    onOpenMeasurementGraphsClick = { onOpenMeasurementGraphsClick(null) }
                )
            }
            item(key = "symptoms_compact") {
                SymptomTrackersCard(
                    dogName = dog.name,
                    trackers = symptomTrackers,
                    onAddSymptomClick = onAddSymptomTrackerClick,
                    onEditTrackerClick = onEditSymptomTrackerClick,
                    onRemoveTracker = onRemoveSymptomTracker,
                    onLogTrackerClick = onLogSymptomTrackerClick,
                    onToggleTracker = onToggleTracker
                )
            }
            item(key = "custom_trackers_compact") {
                CustomTrackersCard(
                    trackers = customTrackers,
                    latestEntryByTrackerId = latestByTrackerId,
                    onAddTrackerClick = onAddCustomTrackerClick,
                    onEditTrackerClick = onEditCustomTrackerClick,
                    onToggleTracker = onToggleTracker,
                    onLogEntryClick = onLogCustomTrackerClick
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DogHeroHeaderCard(
    dog: DogProfile,
    unitSystem: UnitSystem,
    activeMedications: List<MedicationSchedule>,
    onChangeAvatarClick: () -> Unit,
    onEditProfileClick: () -> Unit,
    onShareVetSummaryClick: () -> Unit,
    onOpenClothingAndBootSizesClick: () -> Unit,
    onOpenMeasurementGraphsClick: () -> Unit
) {
    val weightLabel = dog.weightKg?.let {
        MeasurementUnitConverter.formatWeight(it, unitSystem)
    } ?: "Not set"
    val heightLabel = dog.heightCm?.let {
        MeasurementUnitConverter.formatHeight(it, unitSystem)
    } ?: "Not set"
    val activeMedSummary = when {
        activeMedications.isEmpty() -> "None"
        activeMedications.size == 1 -> activeMedications.first().medicationName.substringBefore(" (")
        else -> "${activeMedications.size} active"
    }
    val fitCount = dog.clothingAndBootMeasurementCount()

    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                DogAvatar(
                    dog = dog,
                    size = 76.dp,
                    selected = true,
                    showEditBadge = true,
                    onClick = onChangeAvatarClick
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dog.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = dog.breed.ifBlank { "Breed not set" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = onChangeAvatarClick,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Photo", style = MaterialTheme.typography.labelLarge)
                        }
                        FilledTonalButton(
                            onClick = onEditProfileClick,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit Profile", style = MaterialTheme.typography.labelLarge)
                        }
                        FilledTonalButton(
                            onClick = onOpenClothingAndBootSizesClick,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Checkroom,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (fitCount > 0) {
                                    "Clothing & Boot Sizes ($fitCount)"
                                } else {
                                    "Clothing & Boot Sizes"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenMeasurementGraphsClick,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ShowChart,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Graph", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onShareVetSummaryClick,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Vet Summary", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Core Stats Front-and-Center: Weight, Height, Active Medications
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    icon = Icons.Default.Scale,
                    label = "Weight",
                    value = weightLabel,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    icon = Icons.Default.Straighten,
                    label = "Height",
                    value = heightLabel,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    icon = Icons.Default.Medication,
                    label = "Active Meds",
                    value = activeMedSummary,
                    modifier = Modifier.weight(1f)
                )
            }

            if (dog.notes.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = dog.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VitalsAndMeasurementsCard(
    dog: DogProfile,
    measurements: List<MeasurementLog>,
    measurementTypes: List<String>,
    unitSystem: UnitSystem,
    onAddMeasurementClick: (String?) -> Unit,
    onDeleteMeasurement: (MeasurementLog) -> Unit,
    onOpenClothingAndBootSizesClick: () -> Unit,
    onOpenMeasurementGraphsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFormatter = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    val fitCount = dog.clothingAndBootMeasurementCount()
    val fitPreview = remember(dog, unitSystem) {
        buildList {
            dog.backLengthCm?.let { add("Back ${MeasurementUnitConverter.formatFineLength(it, unitSystem)}") }
            dog.chestGirthCm?.let { add("Chest ${MeasurementUnitConverter.formatFineLength(it, unitSystem)}") }
            dog.neckCircumferenceCm?.let { add("Neck ${MeasurementUnitConverter.formatFineLength(it, unitSystem)}") }
            dog.frontPawWidthCm?.let { add("Front paw ${MeasurementUnitConverter.formatFineLength(it, unitSystem)}") }
        }.take(3).joinToString(" • ")
    }

    Card(modifier = modifier.fillMaxWidth()) {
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
                        imageVector = Icons.Default.Straighten,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Measurements",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TextButton(onClick = onOpenMeasurementGraphsClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ShowChart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Graph")
                    }
                    TextButton(onClick = { onAddMeasurementClick(null) }) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Log")
                    }
                }
            }

            // Secondary Measurements Entry Row: Clothing & Boot Sizes
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenClothingAndBootSizesClick)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Checkroom,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Clothing & Boot Sizes",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = if (fitCount > 0) {
                                "$fitCount/${ClothingAndBootMeasurements.TOTAL_FIELD_COUNT} saved" +
                                    if (fitPreview.isNotBlank()) " • $fitPreview" else ""
                            } else {
                                "Tap to record back, chest, neck, waist, leg, paw & ankle sizes"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Open Clothing & Boot Sizes",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            if (measurementTypes.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    measurementTypes.forEach { label ->
                        AssistChip(
                            onClick = { onAddMeasurementClick(label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }

            HorizontalDivider()

            Text(
                text = "Recent Measurements (${measurements.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (measurements.isEmpty()) {
                Text(
                    text = "No measurement entries yet. Tap Log to record weight, height, or custom body/growth measurements.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                measurements.take(5).forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val primarySummary = buildList {
                                if (entry.measurementLabel.isNotBlank()) {
                                    val formattedFit = entry.canonicalLengthCm?.let {
                                        MeasurementUnitConverter.formatFineLength(it, unitSystem)
                                    } ?: entry.measurementValue
                                    if (formattedFit.isNotBlank()) {
                                        add("${entry.measurementLabel}: $formattedFit")
                                    }
                                }
                                entry.weightKg?.let {
                                    add(MeasurementUnitConverter.formatWeight(it, unitSystem))
                                }
                                entry.heightCm?.let {
                                    add(MeasurementUnitConverter.formatHeight(it, unitSystem))
                                }
                            }.joinToString(" • ").ifBlank { "Measurement entry" }

                            Text(
                                text = primarySummary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = buildString {
                                    append(dateFormatter.format(Date(entry.timestampEpochMs)))
                                    if (entry.notes.isNotBlank()) {
                                        append(" — ")
                                        append(entry.notes)
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onDeleteMeasurement(entry) }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete measurement",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MedicationsCard(
    medications: List<MedicationSchedule>,
    onAddMedicationClick: () -> Unit,
    onEditMedicationClick: (MedicationSchedule) -> Unit,
    onToggleMedication: (MedicationSchedule) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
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
                    Text(
                        text = "Medications & Dosing",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                TextButton(onClick = onAddMedicationClick) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }

            if (medications.isEmpty()) {
                Text(
                    text = "No medications configured. Add prescriptions such as Proin dosing schedules here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                medications.forEachIndexed { index, med ->
                    if (index > 0) HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = med.medicationName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${med.dosage} • ${med.formattedScheduleSummary()} • ${if (med.active) "Active" else "Paused"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (med.active) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            med.formattedReminderSummary()?.let { reminderLabel ->
                                Text(
                                    text = reminderLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            if (med.scheduleNotes.isNotBlank()) {
                                Text(
                                    text = med.scheduleNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (med.prescriptionTranscript.isNotBlank() || !med.prescriptionPhotoPath.isNullOrBlank()) {
                                Text(
                                    text = "Rx photo & AI transcription saved",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                        IconButton(onClick = { onEditMedicationClick(med) }) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit ${med.medicationName}",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Switch(
                            checked = med.active,
                            onCheckedChange = { onToggleMedication(med) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SymptomTrackersCard(
    dogName: String,
    trackers: List<HealthTracker>,
    onAddSymptomClick: () -> Unit,
    onEditTrackerClick: (HealthTracker) -> Unit,
    onRemoveTracker: (HealthTracker) -> Unit,
    onLogTrackerClick: (HealthTracker) -> Unit,
    onToggleTracker: (HealthTracker) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingRemovalTracker by remember { mutableStateOf<HealthTracker?>(null) }

    Card(modifier = modifier.fillMaxWidth()) {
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
                        imageVector = Icons.Default.MonitorHeart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = "Symptom Trackers",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                TextButton(onClick = onAddSymptomClick) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }

            if (trackers.isEmpty()) {
                Text(
                    text = "Add or enable Urination Tracker, Cough Tracker, or custom symptom trackers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                trackers.forEachIndexed { index, tracker ->
                    if (index > 0) HorizontalDivider()
                    val normalizedType = HealthTracker.normalizeSymptomType(tracker.trackerType)
                    val typeSummary = buildString {
                        append(HealthTracker.displayTypeLabel(normalizedType))
                        if (normalizedType == HealthTracker.TYPE_NUMERICAL_INPUT && tracker.unit.isNotBlank()) {
                            append(" (${tracker.unit})")
                        }
                        append(" • ")
                        append(if (tracker.active) "Enabled" else "Off")
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = tracker.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = typeSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (tracker.active) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                if (tracker.notes.isNotBlank()) {
                                    Text(
                                        text = tracker.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = { onEditTrackerClick(tracker) }) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit ${tracker.name}",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = { pendingRemovalTracker = tracker }) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Remove ${tracker.name}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Switch(
                                checked = tracker.active,
                                onCheckedChange = { onToggleTracker(tracker) }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { pendingRemovalTracker = tracker },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Remove",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            if (tracker.active) {
                                AssistChip(
                                    onClick = { onLogTrackerClick(tracker) },
                                    label = {
                                        Text(
                                            when (normalizedType) {
                                                HealthTracker.TYPE_COUNTER -> "Log Count"
                                                HealthTracker.TYPE_NUMERICAL_INPUT -> "Log Value"
                                                else -> "Add Photo / Video"
                                            }
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingRemovalTracker?.let { toRemove ->
        AlertDialog(
            onDismissRequest = { pendingRemovalTracker = null },
            title = { Text("Remove Symptom Tracker") },
            text = {
                Text("Remove \"${toRemove.name}\" from $dogName's profile? Existing symptom timeline logs remain preserved.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveTracker(toRemove)
                        pendingRemovalTracker = null
                    }
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemovalTracker = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomTrackersCard(
    trackers: List<HealthTracker>,
    latestEntryByTrackerId: Map<Long, CustomTrackerEntry?>,
    onAddTrackerClick: () -> Unit,
    onEditTrackerClick: (HealthTracker) -> Unit,
    onToggleTracker: (HealthTracker) -> Unit,
    onLogEntryClick: (HealthTracker) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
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
                        imageVector = Icons.Default.Science,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "Future & Lab Trackers",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                TextButton(onClick = onAddTrackerClick) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Tracker")
                }
            }

            if (trackers.isEmpty()) {
                Text(
                    text = "Create custom trackers for future logging — for example, White Blood Cell Count (Lab Input), BUN/Creatinine, or custom vitals.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                trackers.forEachIndexed { index, tracker ->
                    if (index > 0) HorizontalDivider()
                    val latest = latestEntryByTrackerId[tracker.id]
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tracker.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    SuggestionChip(
                                        onClick = {},
                                        label = {
                                            Text(
                                                text = HealthTracker.displayTypeLabel(tracker.trackerType),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    )
                                    if (tracker.unit.isNotBlank()) {
                                        SuggestionChip(
                                            onClick = {},
                                            label = {
                                                Text(
                                                    text = "Unit: ${tracker.unit}",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = { onEditTrackerClick(tracker) }) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit ${tracker.name}",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Switch(
                                checked = tracker.active,
                                onCheckedChange = { onToggleTracker(tracker) }
                            )
                        }

                        if (tracker.referenceRange.isNotBlank()) {
                            Text(
                                text = "Reference range: ${tracker.referenceRange}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (tracker.notes.isNotBlank()) {
                            Text(
                                text = tracker.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = latest?.let {
                                    val unitSuffix = if (it.unit.isNotBlank()) " ${it.unit}" else ""
                                    "Latest: ${it.valueText}$unitSuffix"
                                } ?: "No readings logged yet",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            AssistChip(
                                onClick = { onLogEntryClick(tracker) },
                                enabled = tracker.active,
                                label = { Text("Log Reading") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
