package com.tapocdev.packpulse.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExposurePlus1
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.settings.MeasurementUnitConverter
import com.tapocdev.packpulse.data.settings.UnitSystem
import com.tapocdev.packpulse.ui.components.DogAvatar
import com.tapocdev.packpulse.ui.viewmodel.SymptomTrackerTemplate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    unitSystem: UnitSystem,
    allDogs: List<DogProfile>,
    selectedDog: DogProfile?,
    globalSymptomTemplates: List<SymptomTrackerTemplate>,
    measurementTypes: List<String>,
    onSelectUnitSystem: (UnitSystem) -> Unit,
    onCreateDog: (DogProfile) -> Unit,
    onSetDogArchived: (DogProfile, Boolean) -> Unit,
    onAddGlobalSymptomTracker: (name: String, trackerType: String, unit: String, notes: String, addToDogId: Long?) -> Unit,
    onRemoveGlobalSymptomTracker: (String) -> Unit,
    onAddMeasurementType: (label: String, logForDogId: Long?, initialValue: String, notes: String) -> Unit,
    onRemoveMeasurementType: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val activeDogs = remember(allDogs) { allDogs.filterNot { it.archived } }
    val archivedDogs = remember(allDogs) { allDogs.filter { it.archived } }

    var showAddDogForm by rememberSaveable { mutableStateOf(false) }
    var newDogName by rememberSaveable { mutableStateOf("") }
    var newDogBreed by rememberSaveable { mutableStateOf("") }
    var newDogHeightText by rememberSaveable { mutableStateOf("") }
    var newDogWeightText by rememberSaveable { mutableStateOf("") }
    var newDogNotes by rememberSaveable { mutableStateOf("") }
    var newDogPreset by rememberSaveable { mutableStateOf(DogProfile.AVATAR_PAW) }
    var pendingArchiveDog by remember { mutableStateOf<DogProfile?>(null) }

    var newTrackerName by rememberSaveable { mutableStateOf("") }
    var newTrackerType by rememberSaveable { mutableStateOf(HealthTracker.TYPE_COUNTER) }
    var newTrackerUnit by rememberSaveable { mutableStateOf("") }
    var newTrackerNotes by rememberSaveable { mutableStateOf("") }
    var addTrackerToSelectedDog by rememberSaveable { mutableStateOf(true) }

    var newMeasurementLabel by rememberSaveable { mutableStateOf("") }
    var newMeasurementInitialValue by rememberSaveable { mutableStateOf("") }
    var statusMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val weightUnit = MeasurementUnitConverter.weightUnitLabel(unitSystem)
    val lengthUnit = MeasurementUnitConverter.lengthUnitLabel(unitSystem)

    val parsedDogHeight = newDogHeightText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    val parsedDogWeight = newDogWeightText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    val dogHeightInvalid = newDogHeightText.trim().isNotEmpty() && parsedDogHeight == null
    val dogWeightInvalid = newDogWeightText.trim().isNotEmpty() && parsedDogWeight == null
    val canCreateDog = newDogName.trim().isNotEmpty() &&
        newDogBreed.trim().isNotEmpty() &&
        !dogHeightInvalid &&
        !dogWeightInvalid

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Units, dog profiles, global symptom trackers, and measurements",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Settings"
                    )
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { statusMessage = null },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss message",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // 1. Units Section
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Units",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Display and enter dog weight and height in Metric or Imperial units.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        UnitSystem.entries.forEachIndexed { index, option ->
                            val label = when (option) {
                                UnitSystem.METRIC -> "Metric (kg, cm)"
                                UnitSystem.IMPERIAL -> "Imperial (lb, in)"
                            }
                            SegmentedButton(
                                selected = unitSystem == option,
                                onClick = {
                                    onSelectUnitSystem(option)
                                    statusMessage = "Switched units to ${option.displayLabel}."
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = UnitSystem.entries.size
                                )
                            ) {
                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // 2. Dogs Section (Add New Dog + Archive/Restore)
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Pets,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Dog Profiles",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        FilledTonalButton(onClick = { showAddDogForm = !showAddDogForm }) {
                            Icon(
                                imageVector = if (showAddDogForm) Icons.Default.Close else Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (showAddDogForm) "Close Form" else "Add New Dog")
                        }
                    }

                    if (showAddDogForm) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "New Dog Profile",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                OutlinedTextField(
                                    value = newDogName,
                                    onValueChange = { newDogName = it },
                                    label = { Text("Dog Name *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = newDogBreed,
                                    onValueChange = { newDogBreed = it },
                                    label = { Text("Breed *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = newDogHeightText,
                                        onValueChange = { newDogHeightText = it },
                                        label = { Text("Height ($lengthUnit)") },
                                        singleLine = true,
                                        isError = dogHeightInvalid,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = newDogWeightText,
                                        onValueChange = { newDogWeightText = it },
                                        label = { Text("Weight ($weightUnit)") },
                                        singleLine = true,
                                        isError = dogWeightInvalid,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedTextField(
                                    value = newDogNotes,
                                    onValueChange = { newDogNotes = it },
                                    label = { Text("Notes") },
                                    minLines = 2,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DogProfile.defaultPresets.forEach { preset ->
                                        FilterChip(
                                            selected = newDogPreset == preset,
                                            onClick = { newDogPreset = preset },
                                            label = { Text(preset.lowercase().replaceFirstChar { it.uppercase() }) }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Button(
                                        enabled = canCreateDog,
                                        onClick = {
                                            val canonicalHeightCm = parsedDogHeight?.let {
                                                MeasurementUnitConverter.displayHeightToCm(it, unitSystem)
                                            }
                                            val canonicalWeightKg = parsedDogWeight?.let {
                                                MeasurementUnitConverter.displayWeightToKg(it, unitSystem)
                                            }
                                            val createdName = newDogName.trim()
                                            onCreateDog(
                                                DogProfile(
                                                    name = createdName,
                                                    breed = newDogBreed.trim(),
                                                    heightCm = canonicalHeightCm,
                                                    weightKg = canonicalWeightKg,
                                                    notes = newDogNotes.trim(),
                                                    avatarPreset = newDogPreset,
                                                    archived = false
                                                )
                                            )
                                            newDogName = ""
                                            newDogBreed = ""
                                            newDogHeightText = ""
                                            newDogWeightText = ""
                                            newDogNotes = ""
                                            newDogPreset = DogProfile.AVATAR_PAW
                                            showAddDogForm = false
                                            statusMessage = "Added dog profile for $createdName."
                                        }
                                    ) {
                                        Text("Create Dog")
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "Archiving hides a dog from the app and widget while preserving all history.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (activeDogs.isEmpty()) {
                        Text(
                            text = "No active dogs. Add a new dog or restore an archived dog below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        activeDogs.forEachIndexed { index, dog ->
                            if (index > 0) HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    DogAvatar(dog = dog, size = 36.dp)
                                    Column {
                                        Text(
                                            text = dog.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = dog.breed,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                TextButton(onClick = { pendingArchiveDog = dog }) {
                                    Icon(
                                        imageVector = Icons.Default.Archive,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Archive")
                                }
                            }
                        }
                    }

                    if (archivedDogs.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = "Archived Dogs (History Preserved)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        archivedDogs.forEachIndexed { index, dog ->
                            if (index > 0) HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    DogAvatar(dog = dog, size = 36.dp)
                                    Column {
                                        Text(
                                            text = dog.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${dog.breed} • Archived",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        onSetDogArchived(dog, false)
                                        statusMessage = "Restored ${dog.name} to active dogs."
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Unarchive,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Restore")
                                }
                            }
                        }
                    }
                }
            }

            // 3. Global Symptom Trackers Section
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            text = "Add New Tracker & Global List",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "Create reusable symptom trackers or remove trackers from the global catalog.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = newTrackerName,
                        onValueChange = { newTrackerName = it },
                        label = { Text("Tracker Name *") },
                        placeholder = { Text("e.g., Itching Episodes, Water Intake") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = newTrackerType == HealthTracker.TYPE_COUNTER,
                            onClick = { newTrackerType = HealthTracker.TYPE_COUNTER },
                            label = { Text("Counter") },
                            leadingIcon = {
                                Icon(Icons.Default.ExposurePlus1, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                        FilterChip(
                            selected = newTrackerType == HealthTracker.TYPE_NUMERICAL_INPUT,
                            onClick = { newTrackerType = HealthTracker.TYPE_NUMERICAL_INPUT },
                            label = { Text("Numerical") },
                            leadingIcon = {
                                Icon(Icons.Default.Pin, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                        FilterChip(
                            selected = newTrackerType == HealthTracker.TYPE_IMAGE_MEDIA,
                            onClick = { newTrackerType = HealthTracker.TYPE_IMAGE_MEDIA },
                            label = { Text("Photo / Video") },
                            leadingIcon = {
                                Icon(Icons.Default.PermMedia, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }

                    if (newTrackerType == HealthTracker.TYPE_NUMERICAL_INPUT) {
                        OutlinedTextField(
                            value = newTrackerUnit,
                            onValueChange = { newTrackerUnit = it },
                            label = { Text("Unit (optional)") },
                            placeholder = { Text("e.g., bpm, oz, mL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = newTrackerNotes,
                        onValueChange = { newTrackerNotes = it },
                        label = { Text("Description / Notes (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (selectedDog != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = addTrackerToSelectedDog,
                                onCheckedChange = { addTrackerToSelectedDog = it }
                            )
                            Text(
                                text = "Also add to ${selectedDog.name}'s profile",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            enabled = newTrackerName.trim().isNotEmpty(),
                            onClick = {
                                val created = newTrackerName.trim()
                                onAddGlobalSymptomTracker(
                                    created,
                                    newTrackerType,
                                    newTrackerUnit.trim(),
                                    newTrackerNotes.trim(),
                                    if (addTrackerToSelectedDog) selectedDog?.id else null
                                )
                                newTrackerName = ""
                                newTrackerUnit = ""
                                newTrackerNotes = ""
                                statusMessage = "Added \"$created\" to symptom trackers."
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Tracker")
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = "Global Symptom Trackers (${globalSymptomTemplates.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (globalSymptomTemplates.isEmpty()) {
                        Text(
                            text = "No global symptom trackers configured. Add one above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        globalSymptomTemplates.forEachIndexed { index, template ->
                            if (index > 0) HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = template.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    val typeLabel = when (HealthTracker.normalizeSymptomType(template.trackerType)) {
                                        HealthTracker.TYPE_NUMERICAL_INPUT -> {
                                            if (template.unit.isNotBlank()) "Numerical (${template.unit})" else "Numerical"
                                        }
                                        HealthTracker.TYPE_IMAGE_MEDIA -> "Photo / Video"
                                        else -> "Counter"
                                    }
                                    Text(
                                        text = typeLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onRemoveGlobalSymptomTracker(template.name)
                                        statusMessage = "Removed \"${template.name}\" from global symptom trackers."
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Remove ${template.name} from global list"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Measurements Section (Add New Measurement)
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            text = "Add New Measurement",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "Add custom measurement fields (such as Back or Chest) to use across dog profiles.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = newMeasurementLabel,
                        onValueChange = { newMeasurementLabel = it },
                        label = { Text("Measurement Name *") },
                        placeholder = { Text("e.g., Back, Chest, Neck") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (selectedDog != null) {
                        OutlinedTextField(
                            value = newMeasurementInitialValue,
                            onValueChange = { newMeasurementInitialValue = it },
                            label = { Text("Initial Value for ${selectedDog.name} (optional)") },
                            placeholder = {
                                Text(if (unitSystem == UnitSystem.IMPERIAL) "e.g., 18 in" else "e.g., 46 cm")
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            enabled = newMeasurementLabel.trim().isNotEmpty(),
                            onClick = {
                                val label = newMeasurementLabel.trim()
                                val initialValue = newMeasurementInitialValue.trim()
                                onAddMeasurementType(
                                    label,
                                    if (initialValue.isNotEmpty()) selectedDog?.id else null,
                                    initialValue,
                                    ""
                                )
                                newMeasurementLabel = ""
                                newMeasurementInitialValue = ""
                                statusMessage = if (initialValue.isNotEmpty() && selectedDog != null) {
                                    "Added \"$label\" and logged $initialValue for ${selectedDog.name}."
                                } else {
                                    "Added \"$label\" measurement type."
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Measurement")
                        }
                    }

                    if (measurementTypes.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = "Saved Measurement Fields",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            measurementTypes.forEach { label ->
                                InputChip(
                                    selected = false,
                                    onClick = {
                                        onRemoveMeasurementType(label)
                                        statusMessage = "Removed \"$label\" from measurement fields."
                                    },
                                    label = { Text(label) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove $label",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    pendingArchiveDog?.let { dogToArchive ->
        AlertDialog(
            onDismissRequest = { pendingArchiveDog = null },
            title = { Text("Archive ${dogToArchive.name}?") },
            text = {
                Text(
                    "${dogToArchive.name} will be hidden from Today, History, Profiles, and the home screen widget. " +
                        "All logs, measurements, photos, and medical records will be preserved and can be restored anytime in Settings."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetDogArchived(dogToArchive, true)
                        statusMessage = "Archived ${dogToArchive.name}. History preserved."
                        pendingArchiveDog = null
                    }
                ) {
                    Text("Archive")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingArchiveDog = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
