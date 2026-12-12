package com.tapocdev.packpulse.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.UploadFile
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import com.tapocdev.packpulse.data.local.entity.TrackedMeasurementCategory
import com.tapocdev.packpulse.data.settings.MeasurementUnitConverter
import com.tapocdev.packpulse.data.settings.UnitSystem
import com.tapocdev.packpulse.ui.components.CompactDogSelectorStrip
import com.tapocdev.packpulse.ui.components.DogAvatar
import com.tapocdev.packpulse.ui.components.ExpandedDogSelectorPane
import com.tapocdev.packpulse.ui.components.rememberLocalImageBitmap
import com.tapocdev.packpulse.ui.viewmodel.DogProfileUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DogProfileScreen(
    uiState: DogProfileUiState,
    isWideScreen: Boolean,
    onSelectDog: (Long) -> Unit,
    onOpenSettingsClick: () -> Unit,
    onChangeAvatarClick: (DogProfile) -> Unit,
    onEditProfileClick: (DogProfile) -> Unit,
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
    onUploadVetRecordsClick: (DogProfile) -> Unit = {},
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
                    unitSystem = uiState.unitSystem,
                    medications = uiState.medications,
                    symptomTrackers = uiState.symptomTrackers,
                    customTrackers = uiState.customTrackers,
                    customTrackerEntries = uiState.customTrackerEntries,
                    isWideLayout = true,
                    onChangeAvatarClick = { onChangeAvatarClick(selectedDog) },
                    onEditProfileClick = { onEditProfileClick(selectedDog) },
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
                    onUploadVetRecordsClick = { onUploadVetRecordsClick(selectedDog) },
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
                    unitSystem = uiState.unitSystem,
                    medications = uiState.medications,
                    symptomTrackers = uiState.symptomTrackers,
                    customTrackers = uiState.customTrackers,
                    customTrackerEntries = uiState.customTrackerEntries,
                    isWideLayout = false,
                    onChangeAvatarClick = { onChangeAvatarClick(selectedDog) },
                    onEditProfileClick = { onEditProfileClick(selectedDog) },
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
                    onUploadVetRecordsClick = { onUploadVetRecordsClick(selectedDog) },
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
    unitSystem: UnitSystem,
    medications: List<MedicationSchedule>,
    symptomTrackers: List<HealthTracker>,
    customTrackers: List<HealthTracker>,
    customTrackerEntries: List<CustomTrackerEntry>,
    isWideLayout: Boolean,
    onChangeAvatarClick: () -> Unit,
    onEditProfileClick: () -> Unit,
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
    onUploadVetRecordsClick: () -> Unit,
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
    var viewingPrescription by remember(dog.id) { mutableStateOf<MedicationSchedule?>(null) }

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
                onUploadVetRecordsClick = onUploadVetRecordsClick,
                onOpenClothingAndBootSizesClick = onOpenClothingAndBootSizesClick,
                onOpenMeasurementGraphsClick = { onOpenMeasurementGraphsClick(null) }
            )
        }

        if (isWideLayout) {
            item(key = "meds_wide") {
                MedicationsCard(
                    medications = medications,
                    onAddMedicationClick = onAddMedicationClick,
                    onEditMedicationClick = onEditMedicationClick,
                    onToggleMedication = onToggleMedication,
                    onViewPrescriptionClick = { viewingPrescription = it }
                )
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
                    onToggleMedication = onToggleMedication,
                    onViewPrescriptionClick = { viewingPrescription = it }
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

    viewingPrescription?.let { selectedMedication ->
        PrescriptionPhotoViewerDialog(
            dogName = dog.name,
            medication = selectedMedication,
            onDismiss = { viewingPrescription = null },
            onEditPrescription = {
                viewingPrescription = null
                onEditMedicationClick(selectedMedication)
            }
        )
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
    onUploadVetRecordsClick: () -> Unit,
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
                        text = dog.formattedProfileSubtitle(),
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
                    Spacer(modifier = Modifier.height(6.dp))
                    FilledTonalButton(
                        onClick = onUploadVetRecordsClick,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Upload Vet Records", style = MaterialTheme.typography.labelLarge)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MedicationsCard(
    medications: List<MedicationSchedule>,
    onAddMedicationClick: () -> Unit,
    onEditMedicationClick: (MedicationSchedule) -> Unit,
    onToggleMedication: (MedicationSchedule) -> Unit,
    onViewPrescriptionClick: (MedicationSchedule) -> Unit,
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
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                itemVerticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = med.medicationName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (med.hasPrescriptionPhoto()) {
                                    FilledTonalButton(
                                        onClick = { onViewPrescriptionClick(med) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        modifier = Modifier.heightIn(min = 32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Description,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "View Prescription",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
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
                            val rxStatusLabel = when {
                                med.hasPrescriptionPhoto() && med.prescriptionTranscript.isNotBlank() ->
                                    "Prescription photo & AI transcription saved"
                                med.hasPrescriptionPhoto() ->
                                    "Prescription photo saved"
                                med.prescriptionTranscript.isNotBlank() ->
                                    "AI prescription transcription saved"
                                else -> null
                            }
                            if (rxStatusLabel != null) {
                                Text(
                                    text = rxStatusLabel,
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
private fun PrescriptionPhotoViewerDialog(
    dogName: String,
    medication: MedicationSchedule,
    onDismiss: () -> Unit,
    onEditPrescription: () -> Unit
) {
    val bitmap by rememberLocalImageBitmap(
        path = medication.prescriptionPhotoPath,
        maxDimensionPx = 2048
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .widthIn(max = 560.dp)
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = medication.medicationName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "$dogName • ${medication.dosage} • ${medication.formattedScheduleSummary()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close prescription viewer"
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap!!,
                                contentDescription = "Prescription photo for $dogName — ${medication.medicationName}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 220.dp, max = 420.dp)
                                    .clip(MaterialTheme.shapes.medium)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Prescription image file could not be loaded from local storage. Tap Edit Prescription to re-upload.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (medication.prescriptionTranscript.isNotBlank()) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Label Transcription",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = medication.prescriptionTranscript,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    OutlinedButton(onClick = onEditPrescription) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit Prescription")
                    }
                    Button(onClick = onDismiss) {
                        Text("Close")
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
